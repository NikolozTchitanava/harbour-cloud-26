package space.harbour.cloud.bulkpayments;

/**
 * Processing status for a single payment inside a bulk request.
 */
public enum BulkPaymentItemStatus {
	PENDING,
	DONE,
	FAILED
}
