package badee.updaterComponent.spokes.jlpt.parse;

import java.io.IOException;
import java.nio.file.Path;
import java.util.function.BiConsumer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Reads one OpenJLPT vocab file (a JSON array) and reports each entry's JMdict id and word. */
public class OpenJlptParser {

	private static final Logger log = LoggerFactory.getLogger(OpenJlptParser.class);
	private static final JsonMapper MAPPER = JsonMapper.builder().build();

	/** Calls {@code entry(jmdictId, word)} per entry; entries without a {@code jmdict_id} are logged and skipped. */
	public void parse(Path file, BiConsumer<Long, String> entry) throws IOException {
		JsonNode root = MAPPER.readTree(file.toFile());
		for (JsonNode node : root) {
			String word = node.path("word").asString("");
			JsonNode id = node.path("jmdict_id");
			if (!id.isIntegralNumber()) {
				log.warn("OpenJLPT entry '{}' has no jmdict_id, skipped", word);
				continue;
			}
			entry.accept(id.asLong(), word);
		}
	}
}
