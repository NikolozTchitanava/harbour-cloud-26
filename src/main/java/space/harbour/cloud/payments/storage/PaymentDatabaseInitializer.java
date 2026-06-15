package space.harbour.cloud.payments.storage;

import jakarta.annotation.PostConstruct;
import org.springframework.stereotype.Component;

/**
 * Creates the relational tables used by the payment shards and async request
 * tracker. This keeps local homework setup small: starting the app plus the
 * Postgres containers is enough.
 */
@Component
public class PaymentDatabaseInitializer {

	private final PaymentShardRegistry shards;

	public PaymentDatabaseInitializer(PaymentShardRegistry shards) {
		this.shards = shards;
	}

	@PostConstruct
	public void initialize() {
		shards.allShards().forEach(shard -> shard.jdbcTemplate().execute("""
				CREATE TABLE IF NOT EXISTS payments (
					payment_id VARCHAR(64) PRIMARY KEY,
					store_id VARCHAR(128) NOT NULL,
					coffee_type VARCHAR(64) NOT NULL,
					price NUMERIC(12, 2) NOT NULL,
					currency VARCHAR(3) NOT NULL,
					loyalty_card_id VARCHAR(128) NOT NULL,
					idempotency_key VARCHAR(128) NOT NULL,
					registered_at TIMESTAMP NOT NULL,
					UNIQUE (store_id, idempotency_key)
				)
				"""));

		shards.controlShard().jdbcTemplate().execute("""
				CREATE TABLE IF NOT EXISTS bulk_payment_requests (
					request_id VARCHAR(64) PRIMARY KEY,
					store_id VARCHAR(128) NOT NULL,
					status VARCHAR(32) NOT NULL,
					total_count INTEGER NOT NULL,
					done_count INTEGER NOT NULL,
					failed_count INTEGER NOT NULL,
					created_at TIMESTAMP NOT NULL,
					updated_at TIMESTAMP NOT NULL
				)
				""");
		shards.controlShard().jdbcTemplate().execute("""
				CREATE TABLE IF NOT EXISTS bulk_payment_items (
					request_id VARCHAR(64) NOT NULL,
					item_index INTEGER NOT NULL,
					idempotency_key VARCHAR(128) NOT NULL,
					coffee_type VARCHAR(64) NOT NULL,
					price NUMERIC(12, 2) NOT NULL,
					currency VARCHAR(3) NOT NULL,
					loyalty_card_id VARCHAR(128) NOT NULL,
					status VARCHAR(32) NOT NULL,
					payment_id VARCHAR(64),
					error_message VARCHAR(1024),
					PRIMARY KEY (request_id, item_index)
				)
				""");
	}
}
