package badee.updaterComponent.spokes;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import badee.updaterComponent.spokes.jmdict.search.VocabDocument;
import badee.updaterComponent.support.IntegrationTest;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.data.elasticsearch.core.IndexOperations;

/** R28.3: a feed whose hash is unchanged is skipped; a changed one is parsed, upserted and indexed. */
class HashSkipIT extends IntegrationTest {

	private static final String HEADER = """
			<?xml version="1.0" encoding="UTF-8"?>
			<!DOCTYPE JMdict [
			<!ELEMENT JMdict (entry*)>
			]>
			<JMdict>
			""";

	private static final String NIHONGO = """
			<entry>
			<ent_seq>1000001</ent_seq>
			<k_ele><keb>日本語</keb><ke_pri>news1</ke_pri></k_ele>
			<r_ele><reb>にほんご</reb></r_ele>
			<sense><gloss>Japanese (language)</gloss></sense>
			</entry>
			""";

	private static final String ANO_V1 = entry("that");
	private static final String ANO_V2 = entry("that over there");

	private static String entry(String gloss) {
		return """
				<entry>
				<ent_seq>1000002</ent_seq>
				<r_ele><reb>あの</reb></r_ele>
				<sense><gloss>%s</gloss></sense>
				</entry>
				""".formatted(gloss);
	}

	@Test
	void unchangedHashSkipsTheFeedAndChangedHashParsesUpsertsAndIndexes() {
		publish(NIHONGO + ANO_V1);
		run("jmdict");
		String firstHash = sourceVersion("jmdict").getContentHash();

		// Tamper with what the run wrote; only a re-parse would undo it.
		jdbc.update("UPDATE sense_gloss SET gloss = 'tampered' WHERE gloss = 'that'");
		IndexOperations index = elasticsearchOperations.indexOps(VocabDocument.class);
		index.delete();
		index.createWithMapping();

		run("jmdict");

		assertEquals(firstHash, sourceVersion("jmdict").getContentHash());
		assertEquals(List.of("tampered"), glosses(1000002), "unchanged feed was not parsed or upserted");
		refresh(VocabDocument.class);
		assertEquals(0, elasticsearchOperations.count(
				elasticsearchOperations.matchAllQuery(), VocabDocument.class), "and nothing was indexed");

		publish(NIHONGO + ANO_V2);
		run("jmdict");

		assertNotEquals(firstHash, sourceVersion("jmdict").getContentHash());
		assertEquals(List.of("that over there"), glosses(1000002), "changed feed upserts under the same key");
		refresh(VocabDocument.class);
		assertEquals(2, elasticsearchOperations.count(
				elasticsearchOperations.matchAllQuery(), VocabDocument.class), "and indexes");
		assertEquals(List.of("that over there"),
				elasticsearchOperations.get("1000002", VocabDocument.class).getGlosses());
	}

	private List<String> glosses(long entSeq) {
		return jdbc.queryForList("""
				SELECT g.gloss FROM sense_gloss g JOIN sense s ON s.id = g.sense_id
				WHERE s.ent_seq = ?""", String.class, entSeq);
	}

	private void publish(String entries) {
		fixtures.publishGzipped("/JMdict_e.gz", HEADER + entries + "</JMdict>");
	}
}
