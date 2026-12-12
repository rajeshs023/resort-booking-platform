INSERT INTO rooms (id, room_number, type, description, capacity, price_per_night) VALUES
    (gen_random_uuid(), '101', 'STANDARD', 'Garden-view standard room with queen bed',          2, 3500.00),
    (gen_random_uuid(), '102', 'STANDARD', 'Standard twin room near the pool',                  2, 3200.00),
    (gen_random_uuid(), '201', 'DELUXE',   'Deluxe room with balcony and sea view',             3, 5500.00),
    (gen_random_uuid(), '202', 'DELUXE',   'Deluxe king room with bathtub',                     2, 6000.00),
    (gen_random_uuid(), '301', 'SUITE',    'Two-room suite with living area and lounge access', 4, 9500.00),
    (gen_random_uuid(), 'V01', 'VILLA',    'Private beachfront villa with plunge pool',         6, 18000.00);
