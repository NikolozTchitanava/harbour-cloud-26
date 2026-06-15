package space.harbour.cloud.payments;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;
import space.harbour.cloud.payments.storage.PaymentShard;
import space.harbour.cloud.payments.storage.PaymentShardRegistry;

import java.util.List;
import java.util.Optional;
import java.sql.Timestamp;

/**
 * Sharded relational store for payments.
 *
 * <p>Rows are routed by {@code storeId}. The idempotency index still lives
 * next to the payment row, so retries for the same store and idempotency key
 * are handled atomically by a database unique constraint.
 */
@Repository
public class PaymentRepository {

	private static final RowMapper<Payment> PAYMENT_ROW_MAPPER = (rs, rowNum) -> new Payment(
			rs.getString("payment_id"),
			rs.getString("store_id"),
			CoffeeType.valueOf(rs.getString("coffee_type")),
			rs.getBigDecimal("price"),
			rs.getString("currency"),
			rs.getString("loyalty_card_id"),
			rs.getString("idempotency_key"),
			rs.getTimestamp("registered_at").toInstant()
	);

	private final PaymentShardRegistry shards;

	public PaymentRepository(PaymentShardRegistry shards) {
		this.shards = shards;
	}

	/**
	 * Stores the payment only if no payment exists yet for this
	 * (storeId, idempotencyKey) pair, atomically.
	 *
	 * @return the stored payment, or the pre-existing one if this was a retry.
	 */
	public Payment saveIfAbsent(Payment payment) {
		PaymentShard shard = shards.shardForStoreId(payment.storeId());
		try {
			shard.jdbcTemplate().update("""
					INSERT INTO payments (
						payment_id,
						store_id,
						coffee_type,
						price,
						currency,
						loyalty_card_id,
						idempotency_key,
						registered_at
					)
					VALUES (?, ?, ?, ?, ?, ?, ?, ?)
					""",
					payment.paymentId(),
					payment.storeId(),
					payment.coffeeType().name(),
					payment.price(),
					payment.currency(),
					payment.loyaltyCardId(),
					payment.idempotencyKey(),
					Timestamp.from(payment.registeredAt()));
			return payment;
		}
		catch (DuplicateKeyException ex) {
			return findByStoreIdAndIdempotencyKey(
					payment.storeId(), payment.idempotencyKey()).orElseThrow();
		}
	}

	public Optional<Payment> findById(String paymentId) {
		return shards.allShards().stream()
				.map(shard -> findById(shard, paymentId))
				.flatMap(Optional::stream)
				.findFirst();
	}

	public List<Payment> findAll() {
		return shards.allShards().stream()
				.flatMap(shard -> shard.jdbcTemplate().query("""
						SELECT *
						FROM payments
						ORDER BY registered_at DESC
						""", PAYMENT_ROW_MAPPER).stream())
				.toList();
	}

	public List<Payment> findByStoreId(String storeId) {
		PaymentShard shard = shards.shardForStoreId(storeId);
		return shard.jdbcTemplate().query("""
				SELECT *
				FROM payments
				WHERE store_id = ?
				ORDER BY registered_at DESC
				""", PAYMENT_ROW_MAPPER, storeId);
	}

	private Optional<Payment> findByStoreIdAndIdempotencyKey(String storeId, String idempotencyKey) {
		PaymentShard shard = shards.shardForStoreId(storeId);
		try {
			return Optional.of(shard.jdbcTemplate().queryForObject("""
					SELECT *
					FROM payments
					WHERE store_id = ? AND idempotency_key = ?
					""", PAYMENT_ROW_MAPPER, storeId, idempotencyKey));
		}
		catch (EmptyResultDataAccessException ex) {
			return Optional.empty();
		}
	}

	private Optional<Payment> findById(PaymentShard shard, String paymentId) {
		try {
			return Optional.of(shard.jdbcTemplate().queryForObject("""
					SELECT *
					FROM payments
					WHERE payment_id = ?
					""", PAYMENT_ROW_MAPPER, paymentId));
		}
		catch (EmptyResultDataAccessException ex) {
			return Optional.empty();
		}
	}
}
