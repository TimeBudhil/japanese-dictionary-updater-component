package badee.updaterComponent.spokes.jlpt;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import badee.updaterComponent.support.IntegrationTest;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Fixtures in {@code src/test/resources/openjlpt} are small copies of real entries of
 * OpenJLPT commit 0d1d341 (data/json/vocab/n1..n5.json), D77.
 */
class JlptModuleIT extends IntegrationTest {

	/** 会う, 青, 青い (N5); あいさつする (N4) and 挨拶 (N3) share 1151120; あいかわらず (N2). */
	private static final long[] SEEDED = {1198180L, 1381380L, 1381390L, 1151120L, 1401310L, 9999999L};

	@BeforeEach
	void seedVocab() {
		for (long entSeq : SEEDED) {
			jdbc.update("INSERT INTO vocab_entry (ent_seq, common) VALUES (?, true)", entSeq);
		}
	}

	private void publishFixtures() {
		for (int level = 1; level <= 5; level++) {
			fixtures.publish("/openjlpt/n" + level + ".json", resource("openjlpt/n" + level + ".json"));
		}
	}

	@Test
	void vocabRowsCarryTheirJlptLevelAndUnknownIdsAreSkippedWithoutStoppingTheRun() {
		publishFixtures();

		run("jlpt");

		assertEquals(5, level(1198180L), "会う is N5");
		assertEquals(5, level(1381380L));
		assertEquals(5, level(1381390L));
		assertEquals(2, level(1401310L), "あいかわらず is N2");
		assertEquals(4, level(1151120L), "listed at N4 and N3: the easier level wins");
		assertNull(level(9999999L), "a vocab row OpenJLPT does not list stays empty");
		assertEquals(5, jdbc.queryForObject("SELECT count(*) FROM vocab_entry WHERE jlpt IS NOT NULL", Integer.class),
				"1014210 and 1565440 have no vocab row and an entry has no jmdict_id: skipped, not fatal");
		assertEquals(1L, jdbc.queryForObject("SELECT count(*) FROM source_version WHERE feed_id = 'jlpt'", Long.class));
	}

	@Test
	void unchangedFilesAreSkippedOnTheNextRun() {
		publishFixtures();
		run("jlpt");
		jdbc.update("UPDATE vocab_entry SET jlpt = NULL");

		run("jlpt");

		assertNull(level(1198180L), "hash unchanged, so nothing re-applied");
	}

	private Integer level(long entSeq) {
		return jdbc.queryForObject("SELECT jlpt FROM vocab_entry WHERE ent_seq = ?", Integer.class, entSeq);
	}

	private static String resource(String name) {
		try {
			return Files.readString(Path.of("src/test/resources", name), StandardCharsets.UTF_8);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}
}
