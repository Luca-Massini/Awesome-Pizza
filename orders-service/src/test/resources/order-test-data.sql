DELETE FROM outbox_publication_confirmations;
DELETE FROM outbox;
DELETE FROM processed_kitchen_events;
DELETE FROM order_idempotency_keys;
DELETE FROM active_order_items;
DELETE FROM active_orders;
DELETE FROM pizza_ingredients;
DELETE FROM pizzas;
INSERT INTO pizzas(name, active) VALUES ('Margherita', TRUE), ('Marinara', TRUE), ('Carbonara', FALSE);
INSERT INTO pizza_ingredients(pizza_name, ingredients) VALUES
    ('Margherita', ARRAY['Pomodoro', 'Mozzarella', 'Basilico']),
    ('Marinara', ARRAY['Pomodoro', 'Aglio']),
    ('Carbonara', ARRAY['Guanciale', 'Uovo']);
