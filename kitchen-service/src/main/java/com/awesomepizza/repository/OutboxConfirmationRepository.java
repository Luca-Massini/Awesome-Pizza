package com.awesomepizza.repository;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Repository
@RequiredArgsConstructor
@Transactional(propagation = Propagation.MANDATORY)
public class OutboxConfirmationRepository {
    private final JdbcTemplate jdbc;

    public void confirm(UUID eventId, String orderId, String eventType) {
        var matches = jdbc.queryForList(
                "select id from outbox where id = ? and order_id = ? and event_type = ? for update",
                UUID.class, eventId, orderId, eventType);
        if (matches.isEmpty()) {
            throw new IllegalStateException("Outbox event not found or Kafka headers do not match: " + eventId);
        }
        jdbc.update("insert into outbox_publication_confirmations (event_id, observed_at) "
                + "values (?, current_timestamp) on conflict do nothing", eventId);
    }
}
