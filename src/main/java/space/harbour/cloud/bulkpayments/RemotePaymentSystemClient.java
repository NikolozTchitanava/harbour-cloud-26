package space.harbour.cloud.bulkpayments;

import space.harbour.cloud.payments.PaymentRequest;
import space.harbour.cloud.payments.PaymentService;

/**
 * Boundary for creating one payment entry in the remote payments system.
 */
public interface RemotePaymentSystemClient {

	PaymentService.RegistrationResult createPayment(
			String storeId,
			String idempotencyKey,
			PaymentRequest payment);
}
