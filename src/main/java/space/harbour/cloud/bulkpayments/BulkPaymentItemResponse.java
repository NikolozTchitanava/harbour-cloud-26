package space.harbour.cloud.bulkpayments;

/**
 * Public status for a single payment inside a bulk request.
 */
public record BulkPaymentItemResponse(
		int itemIndex,
		BulkPaymentItemStatus status,
		String paymentId,
		String errorMessage
) {

	static BulkPaymentItemResponse from(BulkPaymentItemRecord item) {
		return new BulkPaymentItemResponse(
				item.itemIndex(),
				item.status(),
				item.paymentId(),
				item.errorMessage());
	}
}
