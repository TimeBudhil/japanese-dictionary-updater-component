package badee.updaterComponent.spokes.jmdict.search;

import java.util.List;
import org.springframework.data.annotation.Id;
import org.springframework.data.elasticsearch.annotations.Document;
import org.springframework.data.elasticsearch.annotations.Field;
import org.springframework.data.elasticsearch.annotations.FieldType;
import org.springframework.data.elasticsearch.annotations.InnerField;
import org.springframework.data.elasticsearch.annotations.MultiField;
import org.springframework.data.elasticsearch.annotations.Setting;

/**
 * Write-only Elasticsearch mirror of a JMdict entry, denormalized for the
 * separate search application to query. This app never reads from it.
 */
@Document(indexName = "vocab")
@Setting(settingPath = "elasticsearch/analysis.json")
public class VocabDocument {

	@Id
	private String id;

	@MultiField(mainField = @Field(type = FieldType.Keyword), otherFields = {
			@InnerField(suffix = "tokenized", type = FieldType.Text, analyzer = "ja_tokenized"),
			@InnerField(suffix = "prefix", type = FieldType.Text, analyzer = "prefix_index", searchAnalyzer = "prefix_search")})
	private List<String> kanji;

	@MultiField(mainField = @Field(type = FieldType.Keyword), otherFields = {
			@InnerField(suffix = "tokenized", type = FieldType.Text, analyzer = "ja_tokenized"),
			@InnerField(suffix = "prefix", type = FieldType.Text, analyzer = "prefix_index", searchAnalyzer = "prefix_search"),
			// Whole reading with katakana folded to hiragana: the exact kana-variant match (D14).
			@InnerField(suffix = "kana", type = FieldType.Text, analyzer = "kana_keyword")})
	private List<String> readings;

	@MultiField(mainField = @Field(type = FieldType.Text), otherFields = {
			@InnerField(suffix = "keyword", type = FieldType.Keyword, ignoreAbove = 256),
			// The gloss without a leading "to " or a trailing parenthetical, lowercased: the exact-gloss tier (R1.4).
			@InnerField(suffix = "exact", type = FieldType.Keyword, normalizer = "gloss_exact")})
	private List<String> glosses;

	@Field(type = FieldType.Boolean)
	private boolean common;

	/** JMdict part-of-speech codes (such as {@code v1}) of all senses, distinct, for the service's tags filter. */
	@Field(type = FieldType.Keyword)
	private List<String> pos;

	/** JMdict misc codes (such as {@code sl}) of all senses, distinct. */
	@Field(type = FieldType.Keyword)
	private List<String> misc;

	public VocabDocument() {
	}

	public String getId() {
		return id;
	}

	public void setId(String id) {
		this.id = id;
	}

	public List<String> getKanji() {
		return kanji;
	}

	public void setKanji(List<String> kanji) {
		this.kanji = kanji;
	}

	public List<String> getReadings() {
		return readings;
	}

	public void setReadings(List<String> readings) {
		this.readings = readings;
	}

	public List<String> getGlosses() {
		return glosses;
	}

	public void setGlosses(List<String> glosses) {
		this.glosses = glosses;
	}

	public boolean isCommon() {
		return common;
	}

	public void setCommon(boolean common) {
		this.common = common;
	}

	public List<String> getPos() {
		return pos;
	}

	public void setPos(List<String> pos) {
		this.pos = pos;
	}

	public List<String> getMisc() {
		return misc;
	}

	public void setMisc(List<String> misc) {
		this.misc = misc;
	}
}
