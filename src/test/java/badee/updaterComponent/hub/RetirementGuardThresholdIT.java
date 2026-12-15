package badee.updaterComponent.hub;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import badee.updaterComponent.support.IntegrationTest;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.test.context.TestPropertySource;

/** R27.4 at the production guard of 0.98, through the Tatoeba spoke. */
@ExtendWith(OutputCaptureExtension.class)
@TestPropertySource(properties = "updater.tatoeba.retire-guard=0.98")
class RetirementGuardThresholdIT extends IntegrationTest {

	@Test
	void fileLeavingUnder98PercentActiveRetiresNothingLogsAWarnAndStillUpserts(CapturedOutput output) {
		fixtures.publishGzipped("/examples.utf.gz", corpus(1, 100, "text"));
		run("tatoeba");

		fixtures.publishGzipped("/examples.utf.gz", corpus(4, 100, "changed"));
		run("tatoeba");

		assertEquals(0, retiredCount(), "3 of 100 missing leaves 97% active, below 98%");
		assertTrue(output.getOut().contains("Retirement [tatoeba] blocked"), "a WARN is logged");
		assertEquals("changed 50", jdbc.queryForObject(
				"SELECT english FROM example_sentence WHERE id = 50", String.class), "upserts still apply");
	}

	@Test
	void fileLeavingExactly98PercentActiveRetiresTheMissing() {
		fixtures.publishGzipped("/examples.utf.gz", corpus(1, 100, "text"));
		run("tatoeba");

		fixtures.publishGzipped("/examples.utf.gz", corpus(3, 100, "changed"));
		run("tatoeba");

		assertEquals(2, retiredCount());
	}

	private int retiredCount() {
		return jdbc.queryForObject("SELECT count(*) FROM example_sentence WHERE retired_at IS NOT NULL", Integer.class);
	}

	private static String corpus(int from, int to, String prefix) {
		return IntStream.rangeClosed(from, to)
				.mapToObj(i -> "A: 文%d。\t%s %d#ID=%d_%d\nB: 文\n".formatted(i, prefix, i, i, i))
				.collect(Collectors.joining());
	}
}
