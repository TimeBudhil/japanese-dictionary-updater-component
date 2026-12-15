package badee.updaterComponent.spokes.tatoeba.search;

import java.util.List;
import org.springframework.data.annotation.Id;
import org.springframework.data.elasticsearch.annotations.Document;
import org.springframework.data.elasticsearch.annotations.Field;
import org.springframework.data.elasticsearch.annotations.FieldType;
import org.springframework.data.elasticsearch.annotations.InnerField;
import org.springframework.data.elasticsearch.annotations.MultiField;
import org.springframework.data.elasticsearch.annotations.Setting;

/**
 * Write-only Elasticsearch mirror of an example sentence, for the separate
 * search application to query. This app never reads from it.
 */
@Document(indexName = "example-sentence")
@Setting(settingPath = "elasticsearch/analysis.json")
public class ExampleSentenceDocument {

	@Id
	private String id;

	@MultiField(mainField = @Field(type = FieldType.Text), otherFields = {
			@InnerField(suffix = "keyword", type = FieldType.Keyword, ignoreAbove = 512),
			@InnerField(suffix = "tokenized", type = FieldType.Text, analyzer = "ja_tokenized"),
			@InnerField(suffix = "prefix", type = FieldType.Text, analyzer = "prefix_index", searchAnalyzer = "prefix_search")})
	private String japanese;

	@MultiField(mainField = @Field(type = FieldType.Text), otherFields = {
			@InnerField(suffix = "keyword", type = FieldType.Keyword, ignoreAbove = 512),
			@InnerField(suffix = "tokenized", type = FieldType.Text, analyzer = "english"),
			@InnerField(suffix = "prefix", type = FieldType.Text, analyzer = "prefix_index", searchAnalyzer = "prefix_search")})
	private String english;

	@Field(type = FieldType.Keyword)
	private String indexWords;

	/** Bare headword of each token, in sentence order, no duplicates (X12). */
	@Field(type = FieldType.Keyword)
	private List<String> headwords;

	/** Headwords of tokens the corpus marks with {@code ~} as good examples (X12). */
	@Field(type = FieldType.Keyword)
	private List<String> exampleFor;

	public ExampleSentenceDocument() {
	}

	public String getId() {
		return id;
	}

	public void setId(String id) {
		this.id = id;
	}

	public String getJapanese() {
		return japanese;
	}

	public void setJapanese(String japanese) {
		this.japanese = japanese;
	}

	public String getEnglish() {
		return english;
	}

	public void setEnglish(String english) {
		this.english = english;
	}

	public String getIndexWords() {
		return indexWords;
	}

	public void setIndexWords(String indexWords) {
		this.indexWords = indexWords;
	}

	public List<String> getHeadwords() {
		return headwords;
	}

	public void setHeadwords(List<String> headwords) {
		this.headwords = headwords;
	}

	public List<String> getExampleFor() {
		return exampleFor;
	}

	public void setExampleFor(List<String> exampleFor) {
		this.exampleFor = exampleFor;
	}
}
