package badee.updaterComponent.spokes.jlpt;

import badee.updaterComponent.hub.DataSourceModule;
import badee.updaterComponent.hub.Hashing;
import badee.updaterComponent.hub.SourceVersionService;
import badee.updaterComponent.spokes.jlpt.fetch.JlptFetcher;
import badee.updaterComponent.spokes.jlpt.parse.OpenJlptParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * OpenJLPT spoke: downloads the five level files of a pinned OpenJLPT commit and, when they
 * changed, sets {@code vocab_entry.jlpt} (1..5) on the rows whose {@code ent_seq} equals an
 * entry's {@code jmdict_id}. An id with no vocab row is logged and skipped; the run continues.
 * A word listed at several levels gets the easiest one (highest N number).
 */
@Component
public class JlptModule implements DataSourceModule {

	private static final Logger log = LoggerFactory.getLogger(JlptModule.class);
	private static final String FEED_ID = "jlpt";

	private final JlptFetcher fetcher;
	private final OpenJlptParser parser = new OpenJlptParser();
	private final JdbcTemplate jdbc;
	private final SourceVersionService sourceVersionService;

	public JlptModule(JlptFetcher fetcher, JdbcTemplate jdbc, SourceVersionService sourceVersionService) {
		this.fetcher = fetcher;
		this.jdbc = jdbc;
		this.sourceVersionService = sourceVersionService;
	}

	@Override
	public String id() {
		return FEED_ID;
	}

	@Override
	public void run() {
		try {
			List<Path> files = fetcher.fetch();
			String hash = combinedHash(files);
			if (!sourceVersionService.hasChanged(FEED_ID, hash)) {
				log.info("OpenJLPT unchanged (hash {}), skipping", hash);
				return;
			}

			Map<Long, Integer> levelById = new HashMap<>();
			for (int level = 1; level <= files.size(); level++) {
				int n = level;
				parser.parse(files.get(level - 1), (id, word) -> levelById.merge(id, n, Math::max));
			}

			int applied = 0;
			int skipped = 0;
			for (Map.Entry<Long, Integer> e : levelById.entrySet()) {
				int rows = jdbc.update("UPDATE vocab_entry SET jlpt = ? WHERE ent_seq = ?", e.getValue(), e.getKey());
				if (rows == 0) {
					log.warn("OpenJLPT jmdict_id {} has no vocab row, skipped", e.getKey());
					skipped++;
				} else {
					applied++;
				}
			}
			sourceVersionService.markUpdated(FEED_ID, hash);
			log.info("OpenJLPT update complete: {} vocab rows set, {} ids without a vocab row skipped", applied, skipped);
		} catch (IOException | InterruptedException e) {
			if (e instanceof InterruptedException) {
				Thread.currentThread().interrupt();
			}
			throw new IllegalStateException("OpenJLPT update failed", e);
		}
	}

	private static String combinedHash(List<Path> files) throws IOException {
		StringBuilder hashes = new StringBuilder();
		for (Path file : files) {
			hashes.append(Hashing.sha256(file));
		}
		try {
			return HexFormat.of().formatHex(
					MessageDigest.getInstance("SHA-256").digest(hashes.toString().getBytes(StandardCharsets.UTF_8)));
		} catch (java.security.NoSuchAlgorithmException e) {
			throw new IllegalStateException("SHA-256 not available", e);
		}
	}
}
