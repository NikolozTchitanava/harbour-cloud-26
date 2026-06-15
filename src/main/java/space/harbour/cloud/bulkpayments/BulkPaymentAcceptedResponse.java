package space.harbour.cloud.bulkpayments;

/**
 * Response returned immediately after a bulk request is stored.
 */
public record BulkPaymentAcceptedResponse(
		String requestId,
		BulkPaymentRequestStatus status,
		int totalPayments
) {
}
