package badee.updaterComponent.hub;

import static org.junit.jupiter.api.Assertions.assertEquals;

import badee.updaterComponent.spokes.tatoeba.search.ExampleSentenceDocument;
import badee.updaterComponent.support.IntegrationTest;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** R28.4: re-running is safe; the same file gives the same rows (Tatoeba as the feed). */
class RerunSameRowsIT extends IntegrationTest {

	private static final String FILE = """
			A: 彼は忙しい。\tHe is busy.#ID=1234_5678
			B: 彼(かれ)[01] は 忙しい~
			A: 長い文です。\tA long sentence.#ID=2000_2001
			B: 長い 文 です
			""";

	@Test
	void theSameFileRunTwiceGivesTheSameRows() {
		fixtures.publishGzipped("/examples.utf.gz", FILE);
		run("tatoeba");
		List<Map<String, Object>> first = rows();
		refresh(ExampleSentenceDocument.class);
		long indexedFirst = elasticsearchOperations.count(
				org.springframework.data.elasticsearch.core.query.Query.findAll(), ExampleSentenceDocument.class);

		// Forget that the file was processed, so the second run parses and upserts it again
		// instead of hash-skipping.
		jdbc.update("DELETE FROM source_version WHERE feed_id = 'tatoeba'");
		run("tatoeba");

		assertEquals(2, first.size());
		assertEquals(first, rows());
		refresh(ExampleSentenceDocument.class);
		assertEquals(indexedFirst, elasticsearchOperations.count(
				org.springframework.data.elasticsearch.core.query.Query.findAll(), ExampleSentenceDocument.class));
	}

	private List<Map<String, Object>> rows() {
		return jdbc.queryForList(
				"SELECT id, japanese, english, source, retired_at FROM example_sentence ORDER BY id");
	}
}
