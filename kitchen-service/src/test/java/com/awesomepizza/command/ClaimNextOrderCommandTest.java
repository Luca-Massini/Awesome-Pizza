package com.awesomepizza.command;

import com.awesomepizza.dto.ClaimedOrderResponse;
import com.awesomepizza.dto.OrderStatus;
import com.awesomepizza.service.ClaimNextOrderService;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ClaimNextOrderCommandTest {
    @Test
    void delegatesClaimAndPreservesEmptyQueue() {
        var service = mock(ClaimNextOrderService.class);
        var command = new ClaimNextOrderCommand(service);
        assertNull(command.execute(null).data());
        var order = new ClaimedOrderResponse("id", OrderStatus.IN_PREPARATION, List.of());
        when(service.claimNext()).thenReturn(order);
        assertEquals(order, command.execute(null).data());
        verify(service, times(2)).claimNext();
    }
}
