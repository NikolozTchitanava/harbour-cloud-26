package space.harbour.cloud.bulkpayments;

import java.time.Instant;

/**
 * Durable request status stored in the relational control shard.
 */
public record BulkPaymentRequestRecord(
		String requestId,
		String storeId,
		BulkPaymentRequestStatus status,
		int totalCount,
		int doneCount,
		int failedCount,
		Instant createdAt,
		Instant updatedAt
) {
}
