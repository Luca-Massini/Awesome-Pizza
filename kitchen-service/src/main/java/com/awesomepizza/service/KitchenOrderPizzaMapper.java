package com.awesomepizza.service;

import com.awesomepizza.dto.PizzaResponse;
import com.awesomepizza.entity.KitchenOrder;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
public class KitchenOrderPizzaMapper {
    private final ObjectMapper objectMapper;

    public List<PizzaResponse> toPizzaResponses(KitchenOrder order) {
        return objectMapper.convertValue(order.getPizzas(), new TypeReference<>() {});
    }
}
