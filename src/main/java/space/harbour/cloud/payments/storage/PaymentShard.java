package space.harbour.cloud.payments.storage;

import org.springframework.jdbc.core.JdbcTemplate;

/**
 * One relational database shard that stores a subset of payment rows.
 */
public record PaymentShard(int index, String name, JdbcTemplate jdbcTemplate) {
}
