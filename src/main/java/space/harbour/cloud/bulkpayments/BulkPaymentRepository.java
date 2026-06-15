package space.harbour.cloud.bulkpayments;

import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.BatchPreparedStatementSetter;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;
import space.harbour.cloud.payments.CoffeeType;
import space.harbour.cloud.payments.storage.PaymentShardRegistry;

import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Stores async bulk request metadata and item-level progress in the relational
 * control shard.
 */
@Repository
public class BulkPaymentRepository {

	private static final RowMapper<BulkPaymentRequestRecord> REQUEST_ROW_MAPPER = (rs, rowNum) ->
			new BulkPaymentRequestRecord(
					rs.getString("request_id"),
					rs.getString("store_id"),
					BulkPaymentRequestStatus.valueOf(rs.getString("status")),
					rs.getInt("total_count"),
					rs.getInt("done_count"),
					rs.getInt("failed_count"),
					rs.getTimestamp("created_at").toInstant(),
					rs.getTimestamp("updated_at").toInstant());

	private static final RowMapper<BulkPaymentItemRecord> ITEM_ROW_MAPPER = (rs, rowNum) ->
			new BulkPaymentItemRecord(
					rs.getString("request_id"),
					rs.getInt("item_index"),
					rs.getString("idempotency_key"),
					CoffeeType.valueOf(rs.getString("coffee_type")),
					rs.getBigDecimal("price"),
					rs.getString("currency"),
					rs.getString("loyalty_card_id"),
					BulkPaymentItemStatus.valueOf(rs.getString("status")),
					rs.getString("payment_id"),
					rs.getString("error_message"));

	private final JdbcTemplate jdbcTemplate;

	public BulkPaymentRepository(PaymentShardRegistry shards) {
		this.jdbcTemplate = shards.controlShard().jdbcTemplate();
	}

	public void save(BulkPaymentRequestRecord request, List<BulkPaymentItemRecord> items) {
		jdbcTemplate.update("""
				INSERT INTO bulk_payment_requests (
					request_id,
					store_id,
					status,
					total_count,
					done_count,
					failed_count,
					created_at,
					updated_at
				)
				VALUES (?, ?, ?, ?, ?, ?, ?, ?)
				""",
				request.requestId(),
				request.storeId(),
				request.status().name(),
				request.totalCount(),
				request.doneCount(),
				request.failedCount(),
				Timestamp.from(request.createdAt()),
				Timestamp.from(request.updatedAt()));

		jdbcTemplate.batchUpdate("""
				INSERT INTO bulk_payment_items (
					request_id,
					item_index,
					idempotency_key,
					coffee_type,
					price,
					currency,
					loyalty_card_id,
					status,
					payment_id,
					error_message
				)
				VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
				""", new BatchPreparedStatementSetter() {
			@Override
			public void setValues(PreparedStatement ps, int i) throws SQLException {
				BulkPaymentItemRecord item = items.get(i);
				ps.setString(1, item.requestId());
				ps.setInt(2, item.itemIndex());
				ps.setString(3, item.idempotencyKey());
				ps.setString(4, item.coffeeType().name());
				ps.setBigDecimal(5, item.price());
				ps.setString(6, item.currency());
				ps.setString(7, item.loyaltyCardId());
				ps.setString(8, item.status().name());
				ps.setString(9, item.paymentId());
				ps.setString(10, item.errorMessage());
			}

			@Override
			public int getBatchSize() {
				return items.size();
			}
		});
	}

	public Optional<BulkPaymentRequestRecord> findRequest(String requestId) {
		try {
			return Optional.of(jdbcTemplate.queryForObject("""
					SELECT *
					FROM bulk_payment_requests
					WHERE request_id = ?
					""", REQUEST_ROW_MAPPER, requestId));
		}
		catch (EmptyResultDataAccessException ex) {
			return Optional.empty();
		}
	}

	public List<BulkPaymentItemRecord> findItems(String requestId) {
		return jdbcTemplate.query("""
				SELECT *
				FROM bulk_payment_items
				WHERE request_id = ?
				ORDER BY item_index
				""", ITEM_ROW_MAPPER, requestId);
	}

	public void markProcessing(String requestId, Instant now) {
		jdbcTemplate.update("""
				UPDATE bulk_payment_requests
				SET status = ?, updated_at = ?
				WHERE request_id = ? AND status = ?
				""",
				BulkPaymentRequestStatus.PROCESSING.name(),
				Timestamp.from(now),
				requestId,
				BulkPaymentRequestStatus.PENDING.name());
	}

	public void markItemDone(String requestId, int itemIndex, String paymentId) {
		jdbcTemplate.update("""
				UPDATE bulk_payment_items
				SET status = ?, payment_id = ?, error_message = NULL
				WHERE request_id = ? AND item_index = ?
				""",
				BulkPaymentItemStatus.DONE.name(),
				paymentId,
				requestId,
				itemIndex);
	}

	public void markItemFailed(String requestId, int itemIndex, String errorMessage) {
		jdbcTemplate.update("""
				UPDATE bulk_payment_items
				SET status = ?, error_message = ?
				WHERE request_id = ? AND item_index = ?
				""",
				BulkPaymentItemStatus.FAILED.name(),
				truncate(errorMessage, 1024),
				requestId,
				itemIndex);
	}

	public void refreshRequestStatus(String requestId, Instant now) {
		int done = countItems(requestId, BulkPaymentItemStatus.DONE);
		int failed = countItems(requestId, BulkPaymentItemStatus.FAILED);
		BulkPaymentRequestRecord request = findRequest(requestId).orElseThrow();
		BulkPaymentRequestStatus finalStatus =
				failed == 0 ? BulkPaymentRequestStatus.DONE : BulkPaymentRequestStatus.FAILED;
		if (done + failed < request.totalCount()) {
			finalStatus = BulkPaymentRequestStatus.PROCESSING;
		}

		jdbcTemplate.update("""
				UPDATE bulk_payment_requests
				SET status = ?, done_count = ?, failed_count = ?, updated_at = ?
				WHERE request_id = ?
				""",
				finalStatus.name(),
				done,
				failed,
				Timestamp.from(now),
				requestId);
	}

	private int countItems(String requestId, BulkPaymentItemStatus status) {
		Integer count = jdbcTemplate.queryForObject("""
				SELECT COUNT(*)
				FROM bulk_payment_items
				WHERE request_id = ? AND status = ?
				""", Integer.class, requestId, status.name());
		return count == null ? 0 : count;
	}

	private static String truncate(String value, int maxLength) {
		if (value == null || value.length() <= maxLength) {
			return value;
		}
		return value.substring(0, maxLength);
	}
}
