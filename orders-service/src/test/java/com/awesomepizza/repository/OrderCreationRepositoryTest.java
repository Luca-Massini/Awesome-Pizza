package com.awesomepizza.repository;

import com.awesomepizza.entity.ActiveOrder;
import com.awesomepizza.entity.OutboxEvent;
import com.awesomepizza.entity.Pizzas;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Query;
import jakarta.persistence.TypedQuery;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.jdbc.Sql;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@DataJpaTest(properties = "spring.jpa.hibernate.ddl-auto=none")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@Import(OrderCreationRepository.class)
@Sql("/order-test-data.sql")
class OrderCreationRepositoryTest {
    @Autowired OrderCreationRepository repository;
    @Autowired TestEntityManager entityManager;

    @Test
    void savesOrderItemsAndOutboxInH2() {
        var order = new ActiveOrder(UUID.randomUUID().toString(), Instant.now());
        order.addItem(entityManager.find(Pizzas.class, "Margherita"), 2);
        var event = new OutboxEvent(UUID.randomUUID(), order, "ORDER_CREATED",
                new ObjectMapper().createObjectNode().put("orderId", order.getId()), order.getCreatedAt());
        repository.save(order, event);
        entityManager.clear();
        assertNotNull(entityManager.find(ActiveOrder.class, order.getId()));
        assertEquals(1, entityManager.find(ActiveOrder.class, order.getId()).getItems().size());
        assertNotNull(entityManager.find(OutboxEvent.class, event.getId()));
    }

    @Test
    @SuppressWarnings("unchecked")
    void locksCatalogAndIngredientsBeforeLoadingWithPostgresQueries() {
        var em = mock(EntityManager.class);
        var catalogLock = mock(Query.class);
        var ingredientsLock = mock(Query.class);
        TypedQuery<Pizzas> query = mock(TypedQuery.class);
        var names = List.of("Margherita");
        var pizzas = List.of(mock(Pizzas.class));
        when(em.createNativeQuery("select name from pizzas where name in (:names) order by name for share"))
                .thenReturn(catalogLock);
        when(em.createNativeQuery("select pizza_name from pizza_ingredients where pizza_name in (:names) "
                + "order by pizza_name for share")).thenReturn(ingredientsLock);
        when(catalogLock.setParameter("names", names)).thenReturn(catalogLock);
        when(ingredientsLock.setParameter("names", names)).thenReturn(ingredientsLock);
        when(em.createQuery("select p from Pizzas p where p.name in :names order by p.name", Pizzas.class))
                .thenReturn(query);
        when(query.setParameter("names", names)).thenReturn(query);
        when(query.getResultList()).thenReturn(pizzas);

        assertEquals(pizzas, new OrderCreationRepository(em).findPizzasForCreation(names));
        var ordered = inOrder(catalogLock, ingredientsLock, query);
        ordered.verify(catalogLock).setParameter("names", names);
        ordered.verify(catalogLock).getResultList();
        ordered.verify(ingredientsLock).setParameter("names", names);
        ordered.verify(ingredientsLock).getResultList();
        ordered.verify(query).setParameter("names", names);
        ordered.verify(query).getResultList();
    }

    @Test
    void lockFailureIsNotSwallowed() {
        var em = mock(EntityManager.class);
        when(em.createNativeQuery(anyString())).thenThrow(new IllegalStateException("Lock failed"));
        assertThrows(IllegalStateException.class,
                () -> new OrderCreationRepository(em).findPizzasForCreation(List.of("Margherita")));
        verify(em, never()).createQuery(anyString(), eq(Pizzas.class));
    }
}
