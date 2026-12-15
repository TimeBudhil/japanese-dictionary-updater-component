package badee.updaterComponent.spokes.furigana;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Reads and writes the {@code furigana} tables (see {@code V8__furigana.sql}). */
@Component
class FuriganaStore {

	private final JdbcTemplate jdbc;

	FuriganaStore(JdbcTemplate jdbc) {
		this.jdbc = jdbc;
	}

	/** The entries whose (writing, reading) is a kanji writing and a kana reading of one vocab entry. */
	Set<String> matchingKeys(List<FuriganaEntry> entries) {
		String[] writings = entries.stream().map(FuriganaEntry::writing).toArray(String[]::new);
		String[] readings = entries.stream().map(FuriganaEntry::reading).toArray(String[]::new);
		return jdbc.query("""
				SELECT DISTINCT k.text AS writing, r.text AS reading
				FROM unnest(?::text[], ?::text[]) AS f(writing, reading)
				JOIN reading k ON k.text = f.writing AND k.kanji
				JOIN reading r ON r.ent_seq = k.ent_seq AND r.text = f.reading AND NOT r.kanji""",
				(rs, n) -> key(rs.getString("writing"), rs.getString("reading")), (Object) writings, (Object) readings)
				.stream().collect(Collectors.toSet());
	}

	/** Replaces the segments of each entry, so a re-run gives the same rows. */
	@Transactional
	void save(List<FuriganaEntry> entries) {
		List<Object[]> pairs = new ArrayList<>();
		List<Object[]> segments = new ArrayList<>();
		for (FuriganaEntry entry : entries) {
			pairs.add(new Object[] {entry.writing(), entry.reading()});
			int position = 0;
			for (FuriganaEntry.Segment segment : entry.segments()) {
				segments.add(new Object[] {entry.writing(), entry.reading(), position++, segment.text(), segment.reading()});
			}
		}
		jdbc.batchUpdate("DELETE FROM furigana WHERE writing = ? AND reading = ?", pairs);
		jdbc.batchUpdate("INSERT INTO furigana (writing, reading) VALUES (?, ?)", pairs);
		jdbc.batchUpdate("""
				INSERT INTO furigana_segment (writing, reading, position, text, segment_reading)
				VALUES (?, ?, ?, ?, ?)""", segments);
	}

	/** The keys of every stored pair. */
	List<String> allKeys() {
		return jdbc.query("SELECT writing, reading FROM furigana",
				(rs, n) -> key(rs.getString("writing"), rs.getString("reading")));
	}

	/** Deletes the pairs by key; their segments go with them (cascade). */
	@Transactional
	void delete(List<String> keys) {
		List<Object[]> pairs = keys.stream().map(k -> k.split("\\|", 2)).map(p -> new Object[] {p[0], p[1]}).toList();
		jdbc.batchUpdate("DELETE FROM furigana WHERE writing = ? AND reading = ?", pairs);
	}

	static String key(String writing, String reading) {
		return writing + "|" + reading;
	}
}
