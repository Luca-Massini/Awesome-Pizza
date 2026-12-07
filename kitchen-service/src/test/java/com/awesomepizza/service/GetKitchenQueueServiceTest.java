package com.awesomepizza.service;

import com.awesomepizza.dto.OrderStatus;
import com.awesomepizza.dto.PizzaResponse;
import com.awesomepizza.entity.KitchenOrder;
import com.awesomepizza.repository.KitchenQueueRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class GetKitchenQueueServiceTest {
    private final KitchenQueueRepository repository = mock(KitchenQueueRepository.class);
    private final ObjectMapper mapper = new ObjectMapper();
    private final GetKitchenQueueService service =
            new GetKitchenQueueService(repository, new KitchenOrderPizzaMapper(mapper));

    @Test
    void mapsMultipleOrdersAndPizzasWithoutChangingTheirOrder() {
        var now = Instant.now();
        var firstPizzas = List.of(
                new PizzaResponse("Margherita", 2, List.of("Pomodoro", "Mozzarella")),
                new PizzaResponse("Marinara", 1, List.of("Aglio")));
        var secondPizzas = List.of(new PizzaResponse("Bianca", 3, List.of()));
        var first = new KitchenOrder("first", mapper.valueToTree(firstPizzas), now, now);
        var second = new KitchenOrder("second", mapper.valueToTree(secondPizzas), now, now);
        when(repository.findWaitingOrders()).thenReturn(List.of(first, second));

        var result = service.getOrders();

        assertEquals(2, result.size());
        assertEquals("first", result.get(0).orderId());
        assertEquals(OrderStatus.CONFIRMED, result.get(0).status());
        assertEquals(firstPizzas, result.get(0).pizzas());
        assertEquals("second", result.get(1).orderId());
        assertEquals(OrderStatus.CONFIRMED, result.get(1).status());
        assertEquals(secondPizzas, result.get(1).pizzas());
        verify(repository).findWaitingOrders();
        verifyNoMoreInteractions(repository);
    }

    @Test
    void returnsEmptyListForEmptyQueue() {
        when(repository.findWaitingOrders()).thenReturn(List.of());
        assertEquals(List.of(), service.getOrders());
    }

    @Test
    void returnsEmptyPizzaListWhenStoredListIsEmpty() {
        var now = Instant.now();
        var order = new KitchenOrder("empty", mapper.createArrayNode(), now, now);
        when(repository.findWaitingOrders()).thenReturn(List.of(order));
        assertEquals(List.of(), service.getOrders().get(0).pizzas());
    }

    @Test
    void rejectsMalformedStoredPizzaData() {
        var now = Instant.now();
        var order = new KitchenOrder("invalid", mapper.createObjectNode(), now, now);
        when(repository.findWaitingOrders()).thenReturn(List.of(order));
        assertThrows(IllegalArgumentException.class, service::getOrders);
    }
}
