CREATE TABLE IF NOT EXISTS screenings (
    screening_id INTEGER PRIMARY KEY,
    film_id INTEGER NOT NULL REFERENCES films (film_id) ON DELETE CASCADE,
    venue TEXT NOT NULL CHECK (length(trim(venue)) > 0),
    screening_time TEXT NOT NULL CHECK (length(trim(screening_time)) > 0));