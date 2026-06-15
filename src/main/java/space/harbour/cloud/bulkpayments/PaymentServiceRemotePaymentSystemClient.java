package space.harbour.cloud.bulkpayments;

import org.springframework.stereotype.Component;
import space.harbour.cloud.payments.PaymentRequest;
import space.harbour.cloud.payments.PaymentService;

/**
 * The default remote-system adapter delegates to the payment service. It keeps
 * the async pipeline behind a replaceable boundary, so an HTTP client can be
 * plugged in later without changing request tracking.
 */
@Component
public class PaymentServiceRemotePaymentSystemClient implements RemotePaymentSystemClient {

	private final PaymentService paymentService;

	public PaymentServiceRemotePaymentSystemClient(PaymentService paymentService) {
		this.paymentService = paymentService;
	}

	@Override
	public PaymentService.RegistrationResult createPayment(
			String storeId,
			String idempotencyKey,
			PaymentRequest payment) {
		return paymentService.register(storeId, idempotencyKey, payment);
	}
}
