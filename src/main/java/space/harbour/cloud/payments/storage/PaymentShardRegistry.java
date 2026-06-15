package space.harbour.cloud.payments.storage;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Holds the statically configured shard connections and routes stores to shards.
 */
@Component
public class PaymentShardRegistry {

	private final List<PaymentShard> shards;

	public PaymentShardRegistry(PaymentShardProperties properties) {
		this.shards = createShards(properties.getInstances());
		if (shards.size() < 2) {
			throw new IllegalStateException("At least 2 payment shards must be configured");
		}
	}

	public PaymentShard shardForStoreId(String storeId) {
		int index = Math.floorMod(storeId.hashCode(), shards.size());
		return shards.get(index);
	}

	public PaymentShard controlShard() {
		return shards.getFirst();
	}

	public List<PaymentShard> allShards() {
		return shards;
	}

	public int shardCount() {
		return shards.size();
	}

	private static List<PaymentShard> createShards(List<PaymentShardProperties.Instance> instances) {
		List<PaymentShard> configured = new ArrayList<>();
		for (PaymentShardProperties.Instance instance : instances) {
			if (instance.getUrl() == null || instance.getUrl().isBlank()) {
				continue;
			}
			DriverManagerDataSource dataSource = new DriverManagerDataSource();
			dataSource.setUrl(instance.getUrl());
			dataSource.setUsername(instance.getUsername());
			dataSource.setPassword(instance.getPassword());

			String name = instance.getName();
			if (name == null || name.isBlank()) {
				name = "shard-" + configured.size();
			}
			configured.add(new PaymentShard(configured.size(), name, new JdbcTemplate(dataSource)));
		}
		return List.copyOf(configured);
	}
}
