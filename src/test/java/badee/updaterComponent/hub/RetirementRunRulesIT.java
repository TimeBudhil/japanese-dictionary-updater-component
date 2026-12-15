package badee.updaterComponent.hub;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;

import badee.updaterComponent.spokes.tatoeba.domain.ExampleSentenceRepository;
import badee.updaterComponent.spokes.tatoeba.search.ExampleSentenceDocument;
import badee.updaterComponent.spokes.tatoeba.search.ExampleSentenceIndexWriter;
import badee.updaterComponent.support.IntegrationTest;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

/**
 * When a run may retire (R27.3), what it logs (R27.5) and in which order it
 * deletes (R27.6), checked through the Tatoeba spoke as the feed.
 */
@ExtendWith(OutputCaptureExtension.class)
class RetirementRunRulesIT extends IntegrationTest {

	private static final String BUSY = """
			A: 彼は忙しい。\tHe is busy.#ID=1234_5678
			B: 彼(かれ)[01] は 忙しい~
			""";

	private static final String LONG = """
			A: 長い文です。\tA long sentence.#ID=2000_2001
			B: 長い 文 です
			""";

	@MockitoSpyBean
	private ExampleSentenceRepository repository;

	@MockitoSpyBean
	private ExampleSentenceIndexWriter indexWriter;

	@Test
	void failedRunRetiresNothing() {
		fixtures.publishGzipped("/examples.utf.gz", BUSY + LONG);
		run("tatoeba");
		String hashBefore = sourceVersion("tatoeba").getContentHash();

		doThrow(new IllegalStateException("database down")).when(repository).saveAll(any());
		fixtures.publishGzipped("/examples.utf.gz", BUSY.replace("He is busy.", "He is very busy."));
		assertThrows(IllegalStateException.class, () -> run("tatoeba"));

		assertFalse(isRetired(2001), "the sentence missing from the file stays active after a failed run");
		assertNotNull(elasticsearchOperations.get("2001", ExampleSentenceDocument.class));
		assertEquals(hashBefore, sourceVersion("tatoeba").getContentHash(), "the failed file is not marked processed");
	}

	@Test
	void hashSkipRetiresNothing() {
		fixtures.publishGzipped("/examples.utf.gz", BUSY + LONG);
		run("tatoeba");
		jdbc.update("""
				INSERT INTO example_sentence (id, japanese, english, source)
				VALUES (7777, '余分な文。', 'An extra sentence.', 'tanaka-corpus')""");

		run("tatoeba");

		assertFalse(isRetired(7777), "an unchanged file is skipped, so no retirement pass runs");
	}

	@Test
	void changedFileRunLogsTheWouldRetireCount(CapturedOutput output) {
		fixtures.publishGzipped("/examples.utf.gz", BUSY + LONG);
		run("tatoeba");

		fixtures.publishGzipped("/examples.utf.gz", BUSY.replace("He is busy.", "He is very busy.") + LONG);
		run("tatoeba");
		assertTrue(output.getOut().contains("Retirement [tatoeba]: 0 of 2 active entries missing"));

		fixtures.publishGzipped("/examples.utf.gz", BUSY.replace("He is very busy.", "He is quite busy."));
		run("tatoeba");
		assertTrue(output.getOut().contains("Retirement [tatoeba]: 1 of 2 active entries missing"));
	}

	@Test
	void searchDeleteHappensBeforeThePostgresUpdateSoAFailedUpdateIsRedoneNextRun() {
		fixtures.publishGzipped("/examples.utf.gz", BUSY + LONG);
		run("tatoeba");

		doThrow(new IllegalStateException("update failed")).when(repository).retire(anyCollection(), any(Instant.class));
		fixtures.publishGzipped("/examples.utf.gz", BUSY);
		assertThrows(IllegalStateException.class, () -> run("tatoeba"));

		InOrder order = inOrder(indexWriter, repository);
		order.verify(indexWriter).deleteAll(List.of("2001"));
		order.verify(repository).retire(anyCollection(), any(Instant.class));
		assertNull(elasticsearchOperations.get("2001", ExampleSentenceDocument.class), "search delete already done");
		assertFalse(isRetired(2001), "Postgres update failed, so the row is not yet retired");

		org.mockito.Mockito.reset(repository);
		fixtures.publishGzipped("/examples.utf.gz", BUSY);
		run("tatoeba");

		assertTrue(isRetired(2001), "the next run redoes the failed update");
	}

	private boolean isRetired(long id) {
		return jdbc.queryForObject(
				"SELECT retired_at IS NOT NULL FROM example_sentence WHERE id = ?", Boolean.class, id);
	}
}
