package badee.updaterComponent.spokes.furigana;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import badee.updaterComponent.support.IntegrationTest;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

/**
 * Fixture: {@code furigana/JmdictFurigana-sample.txt}, lines copied from the real release
 * (2.3.1+2026-11-25), BOM included. Vocab rows are inserted for all but the 猫|ねこま entry.
 */
@ExtendWith(OutputCaptureExtension.class)
class FuriganaModuleIT extends IntegrationTest {

	@BeforeEach
	void vocabAndFile() throws IOException {
		vocab(1, "食べる", "たべる");
		vocab(2, "今日", "きょう");
		vocab(3, "日本語", "にほんご");
		vocab(4, "お母さん", "おかあさん");
		try (InputStream in = getClass().getResourceAsStream("/furigana/JmdictFurigana-sample.txt")) {
			fixtures.publish("/JmdictFurigana.txt", new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8));
		}
	}

	@Test
	void kanjiRunsGetTheirKanaAndOkuriganaStaysBare() {
		run("furigana");

		assertEquals(List.of(seg("食", "た"), seg("べる", null)), segments("食べる", "たべる"));
		assertEquals(List.of(seg("お", null), seg("母", "かあ"), seg("さん", null)),
				segments("お母さん", "おかあさん"));
	}

	@Test
	void jukujikunStaysOneSegmentAndCompoundsSplitPerRun() {
		run("furigana");

		assertEquals(List.of(seg("今日", "きょう")), segments("今日", "きょう"));
		assertEquals(List.of(seg("日本", "にほん"), seg("語", "ご")), segments("日本語", "にほんご"));
	}

	@Test
	void entryWithNoVocabMatchIsLoggedAndSkipped(CapturedOutput output) {
		run("furigana");

		assertTrue(segments("猫", "ねこま").isEmpty(), "no vocab row for 猫 + ねこま");
		assertTrue(segments("今日", "こんにち").isEmpty(), "reading not in vocab, so not matched");
		assertEquals(4, jdbc.queryForObject("SELECT count(*) FROM furigana", Integer.class));
		assertTrue(output.getAll().contains("3 skipped"), "the skip count is logged");
		assertTrue(output.getAll().contains("猫|ねこま"), "skipped entries are named in the log");
	}

	@Test
	void sameFileTwiceGivesTheSameRows() {
		run("furigana");
		run("furigana");
		jdbc.update("DELETE FROM source_version WHERE feed_id = 'furigana'");
		run("furigana");

		assertEquals(4, jdbc.queryForObject("SELECT count(*) FROM furigana", Integer.class));
		assertEquals(8, jdbc.queryForObject("SELECT count(*) FROM furigana_segment", Integer.class));
		assertFalse(sourceVersion("furigana").getContentHash().isBlank());
	}

	/** R27.8: a pair the new file no longer has is deleted, with its segments; the others stay. */
	@Test
	void pairDroppedUpstreamIsRetiredWhenTheFileChanges() throws IOException {
		run("furigana");
		assertEquals(4, jdbc.queryForObject("SELECT count(*) FROM furigana", Integer.class));

		String without = new String(getClass().getResourceAsStream("/furigana/JmdictFurigana-sample.txt")
				.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8).lines()
				.filter(l -> !l.startsWith("今日|きょう")).collect(java.util.stream.Collectors.joining("\n"));
		fixtures.publish("/JmdictFurigana.txt", without);
		run("furigana");

		assertTrue(segments("今日", "きょう").isEmpty(), "dropped upstream, so retired");
		assertEquals(3, jdbc.queryForObject("SELECT count(*) FROM furigana", Integer.class));
		assertEquals(7, jdbc.queryForObject("SELECT count(*) FROM furigana_segment", Integer.class));
		assertEquals(List.of(seg("食", "た"), seg("べる", null)), segments("食べる", "たべる"));
	}

	private void vocab(long entSeq, String writing, String reading) {
		jdbc.update("INSERT INTO vocab_entry (ent_seq, common) VALUES (?, true)", entSeq);
		jdbc.update("INSERT INTO reading (kanji, text, ent_seq) VALUES (true, ?, ?)", writing, entSeq);
		jdbc.update("INSERT INTO reading (kanji, text, ent_seq) VALUES (false, ?, ?)", reading, entSeq);
	}

	private record Seg(String text, String reading) {
	}

	private List<Seg> segments(String writing, String reading) {
		return jdbc.query("""
				SELECT text, segment_reading FROM furigana_segment
				WHERE writing = ? AND reading = ? ORDER BY position""",
				(rs, n) -> new Seg(rs.getString("text"), rs.getString("segment_reading")), writing, reading);
	}

	private static Seg seg(String text, String reading) {
		return new Seg(text, reading);
	}
}
