package com.awesomepizza.service;

import com.awesomepizza.repository.OutboxConfirmationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
public class OutboxConfirmationService {
    private final OutboxConfirmationRepository repository;

    @Transactional
    public void confirm(String eventId, String orderId, String eventType) {
        if (eventId == null || orderId == null || eventType == null) {
            throw new IllegalArgumentException("Outbox event ID, key and type are required");
        }
        UUID id = UUID.fromString(eventId);
        if (!id.toString().equalsIgnoreCase(eventId)) {
            throw new IllegalArgumentException("Event ID must be a canonical UUID");
        }
        repository.confirm(id, orderId, eventType);
    }
}
