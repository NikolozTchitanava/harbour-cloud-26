package space.harbour.cloud.bulkpayments;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import space.harbour.cloud.payments.PaymentController;

/**
 * REST API for asynchronous bulk payment submission.
 */
@RestController
@RequestMapping("/api/v1/payment-batches")
@Validated
public class BulkPaymentController {

	private final BulkPaymentService service;

	public BulkPaymentController(BulkPaymentService service) {
		this.service = service;
	}

	/**
	 * Stores the bulk request and schedules background processing.
	 */
	@PostMapping
	public ResponseEntity<BulkPaymentAcceptedResponse> submit(
			@RequestHeader(PaymentController.STORE_ID_HEADER)
			@NotBlank(message = "Store-Id header is required") String storeId,
			@Valid @RequestBody BulkPaymentRequest request) {
		return ResponseEntity.status(HttpStatus.ACCEPTED).body(service.submit(storeId, request));
	}

	/**
	 * Fetches the current status of an accepted bulk request.
	 */
	@GetMapping("/{requestId}")
	public BulkPaymentStatusResponse status(@PathVariable String requestId) {
		return service.status(requestId)
				.orElseThrow(() -> new ResponseStatusException(
						HttpStatus.NOT_FOUND, "No bulk payment request with id " + requestId));
	}
}
