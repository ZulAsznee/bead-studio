CREATE TABLE IF NOT EXISTS manufacturers (
    id INTEGER PRIMARY KEY,
    name TEXT NOT NULL,
    country TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS palettes (
    id INTEGER PRIMARY KEY,
    manufacturer_id INTEGER NOT NULL,
    name TEXT NOT NULL,
    bead_size TEXT NOT NULL,
    avg_bead_weight_grams REAL NOT NULL,
    FOREIGN KEY (manufacturer_id) REFERENCES manufacturers(id)
);

CREATE TABLE IF NOT EXISTS bead_articles (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    palette_id INTEGER NOT NULL,
    code TEXT NOT NULL,
    name TEXT NOT NULL,
    hex_color TEXT NOT NULL,
    lab_l REAL NOT NULL DEFAULT 0.0,
    lab_a REAL NOT NULL DEFAULT 0.0,
    lab_b REAL NOT NULL DEFAULT 0.0,
    text_dark INTEGER NOT NULL DEFAULT 1,
    UNIQUE(palette_id, code),
    FOREIGN KEY (palette_id) REFERENCES palettes(id)
);

CREATE INDEX IF NOT EXISTS idx_bead_articles_palette ON bead_articles(palette_id);

CREATE TABLE IF NOT EXISTS symbols (
    id INTEGER PRIMARY KEY,
    character TEXT NOT NULL UNIQUE,
    sort_order INTEGER NOT NULL
);
