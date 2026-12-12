-- Photo and amenities shown on the website. Both are optional.
-- image_url is an absolute https URL or a path on the website; amenities is a comma-separated list.
ALTER TABLE rooms ADD COLUMN image_url VARCHAR(500);
ALTER TABLE rooms ADD COLUMN amenities VARCHAR(500);

UPDATE rooms SET amenities = 'Wi-Fi,Air conditioning,Garden view,Breakfast included' WHERE type = 'STANDARD' AND amenities IS NULL;
UPDATE rooms SET amenities = 'Wi-Fi,Air conditioning,Sea view,Balcony,Breakfast included,Minibar' WHERE type = 'DELUXE' AND amenities IS NULL;
UPDATE rooms SET amenities = 'Wi-Fi,Air conditioning,Sea view,Living area,Lounge access,Breakfast included,Minibar,Bathtub' WHERE type = 'SUITE' AND amenities IS NULL;
UPDATE rooms SET amenities = 'Wi-Fi,Air conditioning,Beachfront,Private pool,Butler service,Breakfast included,Minibar,Bathtub' WHERE type = 'VILLA' AND amenities IS NULL;
