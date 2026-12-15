-- JmdictFurigana (D106, D156): one row per (writing, reading) pair that matched a vocab
-- entry, with its ordered segments. A segment is a run of the writing; segment_reading is
-- NULL for a run with no reading to show (okurigana, kana).
CREATE TABLE furigana (
    writing text NOT NULL,
    reading text NOT NULL,
    CONSTRAINT furigana_pkey PRIMARY KEY (writing, reading)
);

CREATE TABLE furigana_segment (
    writing         text NOT NULL,
    reading         text NOT NULL,
    position        integer NOT NULL,
    text            text NOT NULL,
    segment_reading text,
    CONSTRAINT furigana_segment_pkey PRIMARY KEY (writing, reading, position),
    CONSTRAINT furigana_segment_furigana_fk FOREIGN KEY (writing, reading)
        REFERENCES furigana (writing, reading) ON DELETE CASCADE
);
