INSERT INTO pizzas (name, active) VALUES
    ('Margherita', TRUE),
    ('Marinara', TRUE),
    ('Diavola', TRUE),
    ('Quattro Formaggi', TRUE),
    ('Capricciosa', TRUE),
    ('Bufalina', TRUE),
    ('Carbonara', FALSE),
    ('Tartufata Stagionale', FALSE);

INSERT INTO pizza_ingredients (pizza_name, ingredients) VALUES
    ('Margherita', ARRAY['Pomodoro San Marzano', 'Fior di latte',
                         'Basilico fresco', 'Olio extravergine d''oliva']),
    ('Marinara', ARRAY['Pomodoro San Marzano', 'Aglio', 'Origano',
                       'Olio extravergine d''oliva']),
    ('Diavola', ARRAY['Pomodoro San Marzano', 'Fior di latte', 'Salame piccante',
                      'Olio extravergine d''oliva']),
    ('Quattro Formaggi', ARRAY['Fior di latte', 'Gorgonzola DOP', 'Fontina',
                               'Parmigiano Reggiano DOP']),
    ('Capricciosa', ARRAY['Pomodoro San Marzano', 'Fior di latte', 'Prosciutto cotto',
                          'Funghi champignon', 'Carciofini', 'Olive nere']),
    ('Bufalina', ARRAY['Pomodoro San Marzano', 'Mozzarella di bufala campana DOP',
                       'Basilico fresco', 'Olio extravergine d''oliva']),
    ('Carbonara', ARRAY['Guanciale', 'Tuorlo d''uovo', 'Pecorino Romano DOP',
                        'Pepe nero']),
    ('Tartufata Stagionale', ARRAY['Fior di latte', 'Crema al tartufo nero',
                                   'Funghi misti']);
