package com.awesomepizza.repository;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Repository
@RequiredArgsConstructor
@Transactional(propagation = Propagation.MANDATORY)
public class OrderIdempotencyRepository {
    private final JdbcTemplate jdbc;

    public Entry lock(UUID key) {
        jdbc.update("insert into order_idempotency_keys (id) values (?) on conflict do nothing", key);
        return jdbc.queryForObject(
                "select request_payload, order_id, expires_at from order_idempotency_keys where id = ? for update",
                (row, number) -> {
                    Timestamp expiresAt = row.getTimestamp("expires_at");
                    return new Entry(row.getString("request_payload"), row.getString("order_id"),
                            expiresAt == null ? null : expiresAt.toInstant());
                }, key);
    }

    public Instant currentTime() {
        // PostgreSQL CURRENT_TIMESTAMP is fixed at transaction start, including time spent waiting for the lock.
        return Objects.requireNonNull(jdbc.queryForObject("select clock_timestamp()", Timestamp.class)).toInstant();
    }

    public void save(UUID key, String payload, String orderId, Instant expiresAt) {
        jdbc.update("update order_idempotency_keys set request_payload = ?, order_id = ?, expires_at = ? where id = ?",
                payload, orderId, Timestamp.from(expiresAt), key);
    }

    public record Entry(String payload, String orderId, Instant expiresAt) {
    }
}
