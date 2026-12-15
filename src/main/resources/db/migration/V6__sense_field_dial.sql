-- Store JMdict <field> (subject, e.g. med) and <dial> (dialect, e.g. ksb) tags on a
-- sense, like sense_misc, each with a 0-based order column that keeps the JMdict order.
-- With sense_id the order column is the table's primary key (which also indexes the
-- foreign key, as V3's guard requires). Codes are stored, not expanded text. The
-- dictionary service reads these exact names (field_order, dial_order). New tables only:
-- no applied migration is edited.
--
-- Existing senses have no field or dial rows, so the jmdict feed's version row is
-- removed: the next run sees the file as changed and re-imports every entry.

CREATE TABLE sense_field (
    sense_id    bigint NOT NULL,
    field       text   NOT NULL,
    field_order integer NOT NULL CHECK (field_order >= 0),
    CONSTRAINT sense_field_pkey PRIMARY KEY (sense_id, field_order),
    CONSTRAINT sense_field_sense_fkey FOREIGN KEY (sense_id) REFERENCES sense (id)
);

CREATE TABLE sense_dial (
    sense_id   bigint NOT NULL,
    dial       text   NOT NULL,
    dial_order integer NOT NULL CHECK (dial_order >= 0),
    CONSTRAINT sense_dial_pkey PRIMARY KEY (sense_id, dial_order),
    CONSTRAINT sense_dial_sense_fkey FOREIGN KEY (sense_id) REFERENCES sense (id)
);

DELETE FROM source_version WHERE feed_id = 'jmdict';
