package com.awesomepizza.command;

import com.awesomepizza.dto.OrderStatus;
import com.awesomepizza.dto.KitchenQueueOrderResponse;
import com.awesomepizza.dto.PizzaResponse;
import com.awesomepizza.service.GetKitchenQueueService;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class GetPizzaioloOrdersCommandTest {
    @Test
    void delegatesQueueReadToService() {
        var service = mock(GetKitchenQueueService.class);
        var orders = List.of(new KitchenQueueOrderResponse("id", OrderStatus.CONFIRMED,
                List.of(new PizzaResponse("Margherita", 2, List.of("Mozzarella")))));
        when(service.getOrders()).thenReturn(orders);
        var result = new GetPizzaioloOrdersCommand(service).execute(null);
        assertTrue(result.isSuccess());
        assertEquals(orders, result.data());
        verify(service).getOrders();
    }
}
