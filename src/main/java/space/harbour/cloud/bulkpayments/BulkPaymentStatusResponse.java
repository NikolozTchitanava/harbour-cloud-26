package space.harbour.cloud.bulkpayments;

import java.time.Instant;
import java.util.List;

/**
 * Public status for a previously submitted bulk payment request.
 */
public record BulkPaymentStatusResponse(
		String requestId,
		String storeId,
		BulkPaymentRequestStatus status,
		int totalPayments,
		int donePayments,
		int failedPayments,
		Instant createdAt,
		Instant updatedAt,
		List<BulkPaymentItemResponse> items
) {

	static BulkPaymentStatusResponse from(
			BulkPaymentRequestRecord request,
			List<BulkPaymentItemRecord> items) {
		return new BulkPaymentStatusResponse(
				request.requestId(),
				request.storeId(),
				request.status(),
				request.totalCount(),
				request.doneCount(),
				request.failedCount(),
				request.createdAt(),
				request.updatedAt(),
				items.stream()
						.map(BulkPaymentItemResponse::from)
						.toList());
	}
}
