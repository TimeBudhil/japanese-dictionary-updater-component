-- Word-level JLPT level (1 = N1 ... 5 = N5) from OpenJLPT, filled by the `jlpt` spoke (D111, D157).
-- Null while OpenJLPT does not list the word. JMdict runs never touch this column.
ALTER TABLE vocab_entry ADD COLUMN jlpt smallint;
ALTER TABLE vocab_entry ADD CONSTRAINT vocab_entry_jlpt_range CHECK (jlpt BETWEEN 1 AND 5);
