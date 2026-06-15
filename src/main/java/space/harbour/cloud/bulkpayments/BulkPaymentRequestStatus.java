package space.harbour.cloud.bulkpayments;

/**
 * Lifecycle status for an asynchronous bulk payment request.
 */
public enum BulkPaymentRequestStatus {
	PENDING,
	PROCESSING,
	DONE,
	FAILED
}
