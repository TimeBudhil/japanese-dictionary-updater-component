package badee.updaterComponent.spokes.furigana;

import badee.updaterComponent.hub.DataSourceModule;
import badee.updaterComponent.hub.Hashing;
import badee.updaterComponent.hub.RetirementGuard;
import badee.updaterComponent.hub.SourceVersionService;
import java.io.BufferedReader;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * JmdictFurigana spoke (CC BY-SA, D106): downloads the pinned release's
 * {@code JmdictFurigana.txt}, and if it changed, stores each entry whose writing + reading
 * matches a vocab entry as ordered segment rows (D156). Entries with no match are logged
 * and skipped. Pairs the new file no longer has are deleted
 * (behind the retire guard, R27.8). Postgres only; a full run does {@code jmdict} first.
 *
 * <p>The release is pinned by {@code updater.furigana.url} in {@code application.properties},
 * like the OpenJLPT pin (D111): a new release is a deliberate edit, never "latest".
 */
@Component
public class FuriganaModule implements DataSourceModule {

	private static final Logger log = LoggerFactory.getLogger(FuriganaModule.class);
	private static final String FEED_ID = "furigana";
	private static final int BATCH_SIZE = 1000;
	private static final int LOGGED_SKIPS = 20;

	private final String url;
	private final FuriganaStore store;
	private final SourceVersionService sourceVersionService;
	private final RetirementGuard retirementGuard;
	private final HttpClient httpClient = HttpClient.newBuilder()
			.followRedirects(HttpClient.Redirect.NORMAL).build();

	public FuriganaModule(@Value("${updater.furigana.url}") String url, FuriganaStore store,
			SourceVersionService sourceVersionService, RetirementGuard retirementGuard) {
		this.url = url;
		this.retirementGuard = retirementGuard;
		this.store = store;
		this.sourceVersionService = sourceVersionService;
	}

	@Override
	public String id() {
		return FEED_ID;
	}

	@Override
	public void run() {
		try {
			Path file = download();
			String hash = Hashing.sha256(file);
			if (!sourceVersionService.hasChanged(FEED_ID, hash)) {
				log.info("JmdictFurigana unchanged (hash {}), skipping reparse", hash);
				return;
			}
			Counts counts = new Counts();
			List<FuriganaEntry> batch = new ArrayList<>(BATCH_SIZE);
			Set<String> seen = new HashSet<>();
			try (BufferedReader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
				String line;
				boolean first = true;
				while ((line = reader.readLine()) != null) {
					if (first && line.startsWith("﻿")) {
						line = line.substring(1);
					}
					first = false;
					if (line.isBlank()) {
						continue;
					}
					FuriganaEntry entry = FuriganaEntry.parse(line);
					if (entry == null) {
						counts.skip("unparseable: " + line);
						continue;
					}
					seen.add(FuriganaStore.key(entry.writing(), entry.reading()));
					batch.add(entry);
					if (batch.size() >= BATCH_SIZE) {
						flush(batch, counts);
					}
				}
			}
			flush(batch, counts);
			// Only reached when the whole file parsed and stored. The rows are derived data keyed by
			// (writing, reading), so a pair the file dropped is deleted (R27.8), behind the retire guard.
			int retired = retirementGuard.retireMissing(FEED_ID, store.allKeys(), seen, store::delete);
			sourceVersionService.markUpdated(FEED_ID, hash);
			log.info("JmdictFurigana update complete: {} entries stored, {} skipped (no vocab match or unparseable); "
					+ "first skipped: {}; {} retired", counts.stored, counts.skipped, counts.examples, retired);
		} catch (IOException | InterruptedException e) {
			if (e instanceof InterruptedException) {
				Thread.currentThread().interrupt();
			}
			throw new IllegalStateException("JmdictFurigana update failed", e);
		}
	}

	private void flush(List<FuriganaEntry> batch, Counts counts) {
		if (batch.isEmpty()) {
			return;
		}
		Set<String> matched = store.matchingKeys(batch);
		List<FuriganaEntry> keep = new ArrayList<>();
		for (FuriganaEntry entry : batch) {
			if (matched.contains(FuriganaStore.key(entry.writing(), entry.reading()))) {
				keep.add(entry);
			} else {
				counts.skip(entry.writing() + "|" + entry.reading());
			}
		}
		store.save(keep);
		counts.stored += keep.size();
		batch.clear();
	}

	private Path download() throws IOException, InterruptedException {
		Path file = Files.createTempDirectory("furigana-").resolve("JmdictFurigana.txt");
		HttpResponse<Path> response = httpClient.send(HttpRequest.newBuilder(URI.create(url)).GET().build(),
				HttpResponse.BodyHandlers.ofFile(file));
		if (response.statusCode() != 200) {
			throw new IOException("Failed to download JmdictFurigana " + url + ", HTTP " + response.statusCode());
		}
		return file;
	}

	private static final class Counts {
		int stored;
		int skipped;
		final List<String> examples = new ArrayList<>();

		void skip(String what) {
			skipped++;
			if (examples.size() < LOGGED_SKIPS) {
				examples.add(what);
			}
		}
	}
}
