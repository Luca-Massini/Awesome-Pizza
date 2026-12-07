package com.awesomepizza.service;

import com.awesomepizza.repository.OutboxConfirmationRepository;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class OutboxConfirmationServiceUnitTest {
    private final OutboxConfirmationRepository repository = mock(OutboxConfirmationRepository.class);
    private final OutboxConfirmationService service = new OutboxConfirmationService(repository);

    @Test
    void confirmsCanonicalUuidIncludingUppercase() {
        var id = UUID.fromString("abcdef12-3456-4789-abcd-ef1234567890");
        service.confirm(id.toString().toUpperCase(java.util.Locale.ROOT), "order", "ORDER_CONFIRMED");
        verify(repository).confirm(id, "order", "ORDER_CONFIRMED");
    }

    @Test
    void rejectsMissingOrInvalidHeadersWithoutAccessingRepository() {
        var id = UUID.randomUUID().toString();
        assertThrows(IllegalArgumentException.class, () -> service.confirm(null, "order", "type"));
        assertThrows(IllegalArgumentException.class, () -> service.confirm(id, null, "type"));
        assertThrows(IllegalArgumentException.class, () -> service.confirm(id, "order", null));
        assertThrows(IllegalArgumentException.class, () -> service.confirm("invalid", "order", "type"));
        assertThrows(IllegalArgumentException.class, () -> service.confirm("1-1-1-1-1", "order", "type"));
        verifyNoInteractions(repository);
    }

    @Test
    void repositoryFailurePropagates() {
        var id = UUID.randomUUID();
        var failure = new IllegalStateException("database failure");
        doThrow(failure).when(repository).confirm(id, "order", "type");
        assertSame(failure, assertThrows(IllegalStateException.class,
                () -> service.confirm(id.toString(), "order", "type")));
    }
}
