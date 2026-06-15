package space.harbour.cloud.bulkpayments;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;
import space.harbour.cloud.payments.Payment;
import space.harbour.cloud.payments.PaymentController;
import space.harbour.cloud.payments.PaymentRequest;
import space.harbour.cloud.payments.PaymentService;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Instant;

/**
 * HTTP implementation for sending each async item to an external payments
 * service instance.
 */
@Component
@Primary
@ConditionalOnProperty(prefix = "bulk-payments", name = "remote-base-url")
public class HttpRemotePaymentSystemClient implements RemotePaymentSystemClient {

	private final BulkPaymentProperties properties;
	private final ObjectMapper objectMapper;
	private final HttpClient httpClient;

	public HttpRemotePaymentSystemClient(
			BulkPaymentProperties properties,
			ObjectMapper objectMapper) {
		this.properties = properties;
		this.objectMapper = objectMapper;
		this.httpClient = HttpClient.newBuilder()
				.connectTimeout(properties.getRemoteTimeout())
				.build();
	}

	@Override
	public PaymentService.RegistrationResult createPayment(
			String storeId,
			String idempotencyKey,
			PaymentRequest payment) {
		HttpRequest request = HttpRequest.newBuilder(paymentsUri())
				.timeout(properties.getRemoteTimeout())
				.header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
				.header(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE)
				.header(PaymentController.STORE_ID_HEADER, storeId)
				.header(PaymentController.IDEMPOTENCY_KEY_HEADER, idempotencyKey)
				.POST(HttpRequest.BodyPublishers.ofByteArray(jsonBody(payment)))
				.build();

		try {
			HttpResponse<String> response =
					httpClient.send(request, HttpResponse.BodyHandlers.ofString());
			if (response.statusCode() != HttpStatus.CREATED.value()
					&& response.statusCode() != HttpStatus.OK.value()) {
				throw new IllegalStateException("Remote payment system returned HTTP "
						+ response.statusCode() + ": " + response.body());
			}

			JsonNode body = objectMapper.readTree(response.body());
			Payment stored = new Payment(
					body.get("paymentId").asText(),
					body.get("storeId").asText(),
					payment.coffeeType(),
					payment.price(),
					payment.currency(),
					payment.loyaltyCardId(),
					idempotencyKey,
					Instant.parse(body.get("registeredAt").asText()));
			return new PaymentService.RegistrationResult(
					stored, response.statusCode() == HttpStatus.CREATED.value());
		}
		catch (IOException | InterruptedException ex) {
			if (ex instanceof InterruptedException) {
				Thread.currentThread().interrupt();
			}
			throw new IllegalStateException("Could not create payment in remote system", ex);
		}
	}

	private URI paymentsUri() {
		String base = properties.getRemoteBaseUrl();
		if (base.endsWith("/")) {
			base = base.substring(0, base.length() - 1);
		}
		return URI.create(base + "/api/v1/payments");
	}

	private byte[] jsonBody(PaymentRequest payment) {
		try {
			return objectMapper.writeValueAsBytes(payment);
		}
		catch (JsonProcessingException ex) {
			throw new IllegalArgumentException("Could not serialize payment request", ex);
		}
	}
}
