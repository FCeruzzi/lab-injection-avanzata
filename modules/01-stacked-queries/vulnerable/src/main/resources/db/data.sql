INSERT INTO customers (name, vat_number, contact_email, tier) VALUES
    ('Acme Logistica S.r.l.',     'IT01234560158', 'spedizioni@acme-logistica.example',  'GOLD'),
    ('Techno Sud S.p.A.',         'IT05678900721', 'logistica@technosud.example',        'SILVER'),
    ('Alimentari Verdi S.r.l.',   'IT09876540012', 'ordini@alimentariverdi.example',     'STANDARD');

INSERT INTO shipments (tracking_code, customer_id, origin_city, destination_city, status, service_level, weight_kg, created_at, eta, internal_notes) VALUES
    ('NC24-000101', 1, 'Milano',   'Roma',     'DELIVERED',        'EXPRESS',  120.50, DATEADD('DAY', -12, CURRENT_TIMESTAMP), DATEADD('DAY', -10, CURRENT_DATE), 'Cliente prioritario, consegna con sponda idraulica'),
    ('NC24-000102', 1, 'Milano',   'Napoli',   'IN_TRANSIT',       'STANDARD', 340.00, DATEADD('DAY', -3,  CURRENT_TIMESTAMP), DATEADD('DAY', 2,   CURRENT_DATE), 'Pallet fragili, non sovrapporre'),
    ('NC24-000103', 1, 'Torino',   'Bari',     'OUT_FOR_DELIVERY', 'EXPRESS',   58.25, DATEADD('DAY', -2,  CURRENT_TIMESTAMP), DATEADD('DAY', 0,   CURRENT_DATE), NULL),
    ('NC24-000104', 1, 'Verona',   'Palermo',  'CREATED',          'ECONOMY',  800.00, DATEADD('DAY', -1,  CURRENT_TIMESTAMP), DATEADD('DAY', 7,   CURRENT_DATE), 'In attesa di conferma ritiro dal cliente'),
    ('NC24-000105', 1, 'Genova',   'Milano',   'DELIVERED',        'STANDARD', 210.75, DATEADD('DAY', -9,  CURRENT_TIMESTAMP), DATEADD('DAY', -6,  CURRENT_DATE), NULL),
    ('NC24-000201', 2, 'Bologna',  'Firenze',  'DELIVERED',        'EXPRESS',   32.00, DATEADD('DAY', -8,  CURRENT_TIMESTAMP), DATEADD('DAY', -7,  CURRENT_DATE), 'Consegna presso portineria'),
    ('NC24-000202', 2, 'Bologna',  'Milano',   'IN_TRANSIT',       'STANDARD', 145.10, DATEADD('DAY', -2,  CURRENT_TIMESTAMP), DATEADD('DAY', 1,   CURRENT_DATE), NULL),
    ('NC24-000203', 2, 'Napoli',   'Torino',   'EXCEPTION',        'STANDARD', 410.00, DATEADD('DAY', -6,  CURRENT_TIMESTAMP), DATEADD('DAY', -1,  CURRENT_DATE), 'Destinatario irreperibile, secondo tentativo da pianificare'),
    ('NC24-000204', 2, 'Roma',     'Verona',   'OUT_FOR_DELIVERY', 'EXPRESS',   77.80, DATEADD('DAY', -1,  CURRENT_TIMESTAMP), DATEADD('DAY', 0,   CURRENT_DATE), NULL),
    ('NC24-000205', 2, 'Firenze',  'Genova',   'CREATED',          'ECONOMY',  520.00, DATEADD('DAY', 0,   CURRENT_TIMESTAMP), DATEADD('DAY', 6,   CURRENT_DATE), NULL),
    ('NC24-000301', 3, 'Bari',     'Milano',   'DELIVERED',        'EXPRESS',  240.00, DATEADD('DAY', -7,  CURRENT_TIMESTAMP), DATEADD('DAY', -5,  CURRENT_DATE), 'Merce deperibile, catena del freddo verificata'),
    ('NC24-000302', 3, 'Bari',     'Torino',   'IN_TRANSIT',       'EXPRESS',  198.40, DATEADD('DAY', -2,  CURRENT_TIMESTAMP), DATEADD('DAY', 1,   CURRENT_DATE), 'Merce deperibile, catena del freddo'),
    ('NC24-000303', 3, 'Palermo',  'Roma',     'EXCEPTION',        'STANDARD', 305.60, DATEADD('DAY', -5,  CURRENT_TIMESTAMP), DATEADD('DAY', -2,  CURRENT_DATE), 'Ritardo per sciopero autotrasportatori'),
    ('NC24-000304', 3, 'Palermo',  'Napoli',   'OUT_FOR_DELIVERY', 'STANDARD', 112.00, DATEADD('DAY', -2,  CURRENT_TIMESTAMP), DATEADD('DAY', 0,   CURRENT_DATE), NULL),
    ('NC24-000305', 3, 'Napoli',   'Bologna',  'CREATED',          'ECONOMY',  660.00, DATEADD('DAY', 0,   CURRENT_TIMESTAMP), DATEADD('DAY', 8,   CURRENT_DATE), NULL);

INSERT INTO shipment_events (shipment_id, event_time, location, description)
    SELECT id, created_at, origin_city, 'Spedizione registrata, ritiro pianificato' FROM shipments;

INSERT INTO shipment_events (shipment_id, event_time, location, description)
    SELECT id, DATEADD('HOUR', 6, created_at), origin_city, 'Ritiro effettuato presso il mittente'
    FROM shipments WHERE status <> 'CREATED';

INSERT INTO shipment_events (shipment_id, event_time, location, description)
    SELECT id, DATEADD('HOUR', 20, created_at), 'Hub di smistamento', 'Arrivo e smistamento presso hub'
    FROM shipments WHERE status IN ('IN_TRANSIT', 'OUT_FOR_DELIVERY', 'DELIVERED', 'EXCEPTION');

INSERT INTO shipment_events (shipment_id, event_time, location, description)
    SELECT id, DATEADD('HOUR', 40, created_at), destination_city, 'Presa in carico dal vettore di consegna'
    FROM shipments WHERE status IN ('OUT_FOR_DELIVERY', 'DELIVERED');

INSERT INTO shipment_events (shipment_id, event_time, location, description)
    SELECT id, DATEADD('HOUR', 48, created_at), destination_city, 'Consegna effettuata, firma acquisita'
    FROM shipments WHERE status = 'DELIVERED';

INSERT INTO shipment_events (shipment_id, event_time, location, description)
    SELECT id, DATEADD('HOUR', 44, created_at), destination_city, 'Mancata consegna: destinatario assente'
    FROM shipments WHERE status = 'EXCEPTION';

INSERT INTO partner_api_keys (partner_name, api_key, scope, active) VALUES
    ('Corriere Express Adriatico', 'nck_live_7f3a9c21d8e44b6a9f10c5d2e7b8a413', 'TRACKING_WRITE', TRUE),
    ('Marketplace Mercato24',      'nck_live_b21e5d0c94a74f3e8c6d1a9b0f2e7c58', 'TRACKING_READ',  TRUE),
    ('Gateway Doganale',           'nck_live_0d94c8a1e6f24b7d93a5c2e1b8f6d047', 'CUSTOMS_SYNC',   FALSE);

INSERT INTO audit_log (user_id, action, detail, created_at) VALUES
    (2, 'LOGIN',           'l.bianchi',                    DATEADD('HOUR', -30, CURRENT_TIMESTAMP)),
    (2, 'SHIPMENT_SEARCH', 'status=EXCEPTION',             DATEADD('HOUR', -29, CURRENT_TIMESTAMP)),
    (3, 'LOGIN',           'acme.logistica',               DATEADD('HOUR', -5,  CURRENT_TIMESTAMP));
