package space.harbour.cloud.payments.storage;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import space.harbour.cloud.payments.CoffeeType;
import space.harbour.cloud.payments.Payment;
import space.harbour.cloud.payments.PaymentRepository;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest
class PaymentRepositoryShardingTest {

	@Autowired
	private PaymentRepository repository;

	@Autowired
	private PaymentShardRegistry shards;

	@Test
	void storesPaymentsOnShardSelectedByStoreId() {
		String storeOnFirstShard = storeIdForShard(0);
		String storeOnSecondShard = storeIdForShard(1);

		repository.saveIfAbsent(payment(storeOnFirstShard, "key-a"));
		repository.saveIfAbsent(payment(storeOnSecondShard, "key-b"));

		assertEquals(1, countPaymentsOnShard(0, storeOnFirstShard));
		assertEquals(0, countPaymentsOnShard(1, storeOnFirstShard));
		assertEquals(0, countPaymentsOnShard(0, storeOnSecondShard));
		assertEquals(1, countPaymentsOnShard(1, storeOnSecondShard));
	}

	private String storeIdForShard(int shardIndex) {
		String prefix = "store-" + UUID.randomUUID();
		for (int i = 0; i < 1000; i++) {
			String candidate = prefix + "-" + i;
			if (shards.shardForStoreId(candidate).index() == shardIndex) {
				return candidate;
			}
		}
		throw new AssertionError("Could not find store id for shard " + shardIndex);
	}

	private Payment payment(String storeId, String idempotencyKey) {
		return new Payment(
				UUID.randomUUID().toString(),
				storeId,
				CoffeeType.LATTE,
				new BigDecimal("3.50"),
				"EUR",
				"card-" + UUID.randomUUID(),
				idempotencyKey,
				Instant.parse("2026-06-15T00:00:00Z"));
	}

	private int countPaymentsOnShard(int shardIndex, String storeId) {
		Integer count = shards.allShards().get(shardIndex).jdbcTemplate().queryForObject("""
				SELECT COUNT(*)
				FROM payments
				WHERE store_id = ?
				""", Integer.class, storeId);
		return count == null ? 0 : count;
	}
}
