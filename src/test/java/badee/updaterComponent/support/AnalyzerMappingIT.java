package badee.updaterComponent.support;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import badee.updaterComponent.spokes.jmdict.search.VocabDocument;
import badee.updaterComponent.spokes.tatoeba.search.ExampleSentenceDocument;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.data.elasticsearch.core.query.StringQuery;

/**
 * The analyzer mapping (R14.2, R29.1, D158): multi-fields on {@code vocab} and {@code example-sentence},
 * a keyword subfield on {@code glosses}, and a full re-import on the custom kuromoji + ICU image.
 */
class AnalyzerMappingIT extends IntegrationTest {

	private static final String JMDICT = """
			<?xml version="1.0" encoding="UTF-8"?>
			<!DOCTYPE JMdict [
			<!ELEMENT JMdict (entry*)>
			<!ENTITY n "noun (common) (futsuumeishi)">
			<!ENTITY v1 "Ichidan verb">
			<!ENTITY sl "slang">
			]>
			<JMdict>
			<entry><ent_seq>1000001</ent_seq>
			<k_ele><keb>日本語</keb><ke_pri>news1</ke_pri></k_ele>
			<r_ele><reb>にほんご</reb></r_ele>
			<sense><pos>&n;</pos><gloss>Japanese (language)</gloss></sense></entry>
			<entry><ent_seq>1000002</ent_seq>
			<k_ele><keb>猫</keb></k_ele>
			<r_ele><reb>ねこ</reb></r_ele>
			<sense><pos>&n;</pos><misc>&sl;</misc><gloss>cat</gloss><gloss>feline</gloss></sense></entry>
			<entry><ent_seq>1000003</ent_seq>
			<r_ele><reb>ねこじた</reb></r_ele>
			<sense><pos>&n;</pos><gloss>cat tongue</gloss></sense></entry>
			<entry><ent_seq>1000004</ent_seq>
			<k_ele><keb>食べる</keb></k_ele>
			<r_ele><reb>たべる</reb></r_ele>
			<sense><pos>&v1;</pos><gloss>to eat (as food)</gloss></sense></entry>
			</JMdict>
			""";

	private static final String CORPUS = """
			A: 彼は忙しい。\tHe is busy.#ID=1234_5678
			B: 彼(かれ)[01] は 忙しい~
			A: ねこがいる。\tThere is a cat.#ID=2234_9999
			B: ねこ が いる
			""";

	@SuppressWarnings("unchecked")
	private static Map<String, Object> field(Map<String, Object> mapping, String name) {
		return (Map<String, Object>) ((Map<String, Object>) mapping.get("properties")).get(name);
	}

	@SuppressWarnings("unchecked")
	private static Map<String, Object> sub(Map<String, Object> field, String name) {
		return (Map<String, Object>) ((Map<String, Object>) field.get("fields")).get(name);
	}

	private long count(String json, Class<?> document) {
		return elasticsearchOperations.count(new StringQuery(json), document);
	}

	@Test
	void vocabHasKeywordTokenizedAndPrefixMultiFieldsAfterAReimport() {
		fixtures.publishGzipped("/JMdict_e.gz", JMDICT);
		run("jmdict");
		refresh(VocabDocument.class);

		Map<String, Object> mapping = elasticsearchOperations.indexOps(VocabDocument.class).getMapping();
		for (String name : List.of("kanji", "readings")) {
			Map<String, Object> f = field(mapping, name);
			assertEquals("keyword", f.get("type"), name + " stays the exact field");
			assertEquals("text", sub(f, "tokenized").get("type"), name);
			assertEquals("text", sub(f, "prefix").get("type"), name);
		}
		assertEquals("keyword", sub(field(mapping, "glosses"), "keyword").get("type"));

		// tokenized: kuromoji-analyzed text
		assertEquals(1, count("{\"match\":{\"kanji.tokenized\":\"日本語\"}}", VocabDocument.class));
		// kana variants fold: the katakana query finds the hiragana reading, and the reverse (D14)
		assertEquals(1, count("{\"match\":{\"readings.kana\":\"ニホンゴ\"}}", VocabDocument.class));
		assertEquals(1, count("{\"match\":{\"readings.kana\":\"ねこじた\"}}", VocabDocument.class));
		assertEquals(1, count("{\"match\":{\"readings.kana\":\"ネコジタ\"}}", VocabDocument.class));
		// prefix: an edge-ngram of the reading
		assertEquals(1, count("{\"match\":{\"readings.prefix\":\"にほ\"}}", VocabDocument.class));
		// exact gloss: matches "cat" only, not "cat tongue"
		assertEquals(1, count("{\"term\":{\"glosses.keyword\":\"cat\"}}", VocabDocument.class));
		// normalized gloss: no leading "to ", no trailing parenthetical, lowercase (R1.4)
		assertEquals("keyword", sub(field(mapping, "glosses"), "exact").get("type"));
		assertEquals(1, count("{\"term\":{\"glosses.exact\":\"eat\"}}", VocabDocument.class));
		assertEquals(1, count("{\"term\":{\"glosses.exact\":\"to Eat (anything)\"}}", VocabDocument.class));
		assertEquals(1, count("{\"term\":{\"glosses.exact\":\"Japanese\"}}", VocabDocument.class));
		assertEquals(1, count("{\"term\":{\"glosses.exact\":\"cat\"}}", VocabDocument.class));
	}

	@Test
	void reimportKeepsPosAndMiscCodesOnTheVocabDocument() {
		fixtures.publishGzipped("/JMdict_e.gz", JMDICT);
		run("jmdict");

		VocabDocument doc = elasticsearchOperations.get("1000002", VocabDocument.class);
		assertTrue(doc.getPos().contains("n"));
		assertTrue(doc.getMisc().contains("sl"));
	}

	@Test
	void exampleSentenceHasTheSameMultiFields() {
		fixtures.publishGzipped("/examples.utf.gz", CORPUS);
		run("tatoeba");
		refresh(ExampleSentenceDocument.class);

		Map<String, Object> mapping = elasticsearchOperations.indexOps(ExampleSentenceDocument.class).getMapping();
		for (String name : List.of("japanese", "english")) {
			Map<String, Object> f = field(mapping, name);
			assertEquals("keyword", sub(f, "keyword").get("type"), name);
			assertEquals("text", sub(f, "tokenized").get("type"), name);
			assertEquals("text", sub(f, "prefix").get("type"), name);
		}
		assertEquals(1, count("{\"match\":{\"japanese.tokenized\":\"忙しい\"}}", ExampleSentenceDocument.class));
		// kana variants fold: katakana ネコ finds the hiragana sentence
		assertEquals(1, count("{\"match\":{\"japanese.tokenized\":\"ネコ\"}}", ExampleSentenceDocument.class));
		assertEquals(1, count("{\"match\":{\"english.prefix\":\"bu\"}}", ExampleSentenceDocument.class));
		assertEquals(1, count("{\"term\":{\"english.keyword\":\"He is busy.\"}}", ExampleSentenceDocument.class));
	}
}
