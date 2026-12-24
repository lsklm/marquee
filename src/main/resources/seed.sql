-- Marquee test catalogue. Run from the project root against a NEW database:
-- mkdir -p data
-- sqlite3 -bail data/marquee-test.db ".read src/main/resources/schema.sql" ".read src/main/resources/seed.sql"
-- To repeat, choose a fresh filename. Fixed IDs make filter tests reproducible.
-- 25 films, 10 genres, 30 screenings. With 20 per page, page 2 has 5 films and 10 screenings.
PRAGMA foreign_keys = ON;
BEGIN TRANSACTION;

INSERT INTO genres (genre_id, name) VALUES
    (1, 'Drama'), (2, 'Action'), (3, 'Science Fiction'), (4, 'Horror'),
    (5, 'Comedy'), (6, 'Animation'), (7, 'Thriller'), (8, 'Documentary'),
    (9, 'Romance'), (10, 'Fantasy');

INSERT INTO films (film_id, title, year, description) VALUES
    (1, 'The Invisible Fight', 2023, 'A metal fan discovers kung fu in an Estonian monastery.'),
    (2, '2001: A Space Odyssey', 1968, 'A voyage to Jupiter tests the crew and their computer.'),
    (3, 'Smoke Sauna Sisterhood', 2023, 'Women share stories in a smoke sauna in southern Estonia.'),
    (4, 'November', 2017, 'Love and folklore collide in an Estonian village.'),
    (5, 'Flow', 2024, 'A cat finds unlikely companions after a flood.'),
    (6, 'Spirited Away', 2001, 'Chihiro takes a job in a bathhouse for spirits.'),
    (7, 'Alien', 1979, 'A distress signal draws a spaceship crew into danger.'),
    (8, 'Aliens', 1986, NULL),
    (9, 'Blade Runner', 1982, 'A detective tracks escaped replicants in Los Angeles.'),
    (10, 'Blade Runner 2049', 2017, NULL),
    (11, 'The Thing', 1982, 'An Antarctic research team faces a shapeshifting visitor.'),
    (12, 'Get Out', 2017, 'A weekend visit to meet the parents turns sinister.'),
    (13, 'Parasite', 2019, 'Two families become entangled in Seoul.'),
    (14, 'Amélie', 2001, 'A Parisian waitress secretly helps her neighbours.'),
    (15, 'Singin'' in the Rain', 1952, 'Silent film stars adjust to talking pictures.'),
    (16, 'Before Sunrise', 1995, 'Two strangers spend a night walking through Vienna.'),
    (17, 'Before Sunset', 2004, NULL),
    (18, 'The General', 1926, 'A locomotive engineer sets off in pursuit of a stolen train.'),
    (19, 'Mad Max: Fury Road', 2015, 'Furiosa leads a desperate escape across the desert.'),
    (20, 'The Matrix', 1999, 'A programmer discovers the world he knows is a simulation.'),
    (21, 'The Truman Show', 1998, 'A man begins to question his idyllic hometown.'),
    (22, 'Perfect Days', 2023, 'Small encounters interrupt a quiet routine in Tokyo.'),
    (23, 'Kiki''s Delivery Service', 1989, 'A young witch starts a delivery business.'),
    (24, 'The Lighthouse', 2019, NULL),
    (25, 'Guest Curator Preview', 2026, NULL);

-- Film 25 deliberately has no genres or screenings.
INSERT INTO film_genres (film_id, genre_id) VALUES
    (1, 2), (1, 5), (2, 3), (3, 8), (4, 1), (4, 10),
    (5, 6), (5, 10), (6, 6), (6, 10), (7, 3), (7, 4),
    (8, 2), (8, 3), (8, 4), (9, 3), (9, 7), (10, 3), (10, 7),
    (11, 3), (11, 4), (12, 4), (12, 7), (13, 1), (13, 5), (13, 7),
    (14, 5), (14, 9), (15, 5), (15, 9), (16, 1), (16, 9),
    (17, 1), (17, 9), (18, 2), (18, 5), (19, 2), (19, 3),
    (20, 2), (20, 3), (21, 1), (21, 5), (22, 1), (23, 6),
    (23, 10), (24, 1), (24, 4);

-- UTC. Film 1 screens three times. October 3 has four screenings across three venues.
INSERT INTO screenings (screening_id, film_id, venue, screening_time) VALUES
    (1, 1, 'Main Hall', '2025-10-03T19:30:00Z'),
    (2, 2, 'Studio A', '2025-10-03T19:30:00Z'),
    (3, 3, 'Small Hall', '2025-10-03T16:00:00Z'),
    (4, 7, 'Main Hall', '2025-10-03T23:59:59Z'),
    (5, 11, 'Studio A', '2025-10-04T00:00:00Z'),
    (6, 1, 'Small Hall', '2025-10-04T14:00:00Z'),
    (7, 4, 'Main Hall', '2025-10-04T18:00:00Z'),
    (8, 5, 'Studio A', '2025-10-05T11:00:00Z'),
    (9, 6, 'Studio A', '2025-10-05T14:00:00Z'),
    (10, 8, 'Main Hall', '2025-10-05T20:00:00Z'),
    (11, 9, 'Main Hall', '2025-10-10T17:00:00Z'),
    (12, 10, 'Main Hall', '2025-10-10T20:00:00Z'),
    (13, 12, 'Small Hall', '2025-10-10T20:00:00Z'),
    (14, 13, 'Studio A', '2025-10-11T18:00:00Z'),
    (15, 14, 'Small Hall', '2025-10-11T20:00:00Z'),
    (16, 15, 'Main Hall', '2025-10-12T12:00:00Z'),
    (17, 16, 'Studio A', '2025-10-12T15:00:00Z'),
    (18, 17, 'Studio A', '2025-10-12T17:00:00Z'),
    (19, 18, 'Main Hall', '2025-10-17T17:00:00Z'),
    (20, 19, 'Main Hall', '2025-10-17T20:00:00Z'),
    (21, 20, 'Studio A', '2025-10-18T19:00:00Z'),
    (22, 21, 'Small Hall', '2025-10-18T19:00:00Z'),
    (23, 22, 'Small Hall', '2025-10-19T13:00:00Z'),
    (24, 23, 'Main Hall', '2025-10-19T14:00:00Z'),
    (25, 24, 'Studio A', '2025-10-19T21:00:00Z'),
    (26, 1, 'Main Hall', '2025-10-31T18:00:00Z'),
    (27, 7, 'Main Hall', '2025-10-31T21:00:00Z'),
    (28, 12, 'Small Hall', '2025-10-31T21:00:00Z'),
    (29, 2, 'Main Hall', '2025-11-01T15:00:00Z'),
    (30, 5, 'Small Hall', '2025-11-01T15:00:00Z');

COMMIT;
