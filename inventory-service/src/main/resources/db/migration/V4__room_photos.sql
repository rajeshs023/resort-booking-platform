-- Photography for the seeded rooms. The files are served by the web app from /images/rooms.
-- Rooms that already have photos set by an administrator are left alone.
UPDATE rooms SET image_url = CASE room_number
    WHEN '102' THEN '/images/rooms/standard-3.jpg,/images/rooms/standard-1.jpg,/images/rooms/standard-2.jpg,/images/rooms/standard-4.jpg,/images/rooms/standard-5.jpg'
    ELSE '/images/rooms/standard-1.jpg,/images/rooms/standard-2.jpg,/images/rooms/standard-3.jpg,/images/rooms/standard-4.jpg,/images/rooms/standard-5.jpg'
  END
WHERE type = 'STANDARD' AND image_url IS NULL;

UPDATE rooms SET image_url = CASE room_number
    WHEN '202' THEN '/images/rooms/deluxe-3.jpg,/images/rooms/deluxe-1.jpg,/images/rooms/deluxe-2.jpg,/images/rooms/deluxe-4.jpg'
    ELSE '/images/rooms/deluxe-1.jpg,/images/rooms/deluxe-2.jpg,/images/rooms/deluxe-3.jpg,/images/rooms/deluxe-4.jpg'
  END
WHERE type = 'DELUXE' AND image_url IS NULL;

UPDATE rooms SET image_url = '/images/rooms/suite-1.jpg,/images/rooms/suite-2.jpg,/images/rooms/suite-3.jpg,/images/rooms/suite-4.jpg,/images/rooms/suite-5.jpg'
WHERE type = 'SUITE' AND image_url IS NULL;

UPDATE rooms SET image_url = '/images/rooms/villa-1.jpg,/images/rooms/villa-2.jpg,/images/rooms/villa-3.jpg,/images/rooms/villa-4.jpg,/images/rooms/villa-5.jpg'
WHERE type = 'VILLA' AND image_url IS NULL;
