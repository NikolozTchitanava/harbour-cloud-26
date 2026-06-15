package space.harbour.cloud.bulkpayments;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;

import java.util.List;

/**
 * Request body for submitting a batch of coffee payments.
 */
public record BulkPaymentRequest(

		@NotEmpty(message = "payments must contain at least one payment")
		List<@Valid BulkPaymentItemRequest> payments
) {
}
