package badee.updaterComponent.spokes.jlpt.fetch;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Downloads the five OpenJLPT vocab files (n1.json .. n5.json) from the pinned commit.
 * The default base URL names the commit, not a branch, so a run always reads the same data
 * until the pin is changed on purpose.
 */
@Component
public class JlptFetcher {

	/** OpenJLPT commit 0d1d3410bec90bd4098a7c72de820543cb4f707c (2026-10-02), see README. */
	public static final String PINNED_BASE_URL = "https://raw.githubusercontent.com/evanclan/OpenJLPT/"
			+ "0d1d3410bec90bd4098a7c72de820543cb4f707c/data/json/vocab";

	private final String baseUrl;
	private final HttpClient httpClient = HttpClient.newHttpClient();

	public JlptFetcher(@Value("${updater.jlpt.base-url:" + PINNED_BASE_URL + "}") String baseUrl) {
		this.baseUrl = baseUrl;
	}

	/** Files for levels N1..N5, in that order (index 0 is N1). */
	public List<Path> fetch() throws IOException, InterruptedException {
		Path stagingDir = Files.createTempDirectory("jlpt-");
		List<Path> files = new ArrayList<>();
		for (int level = 1; level <= 5; level++) {
			Path file = stagingDir.resolve("n" + level + ".json");
			HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl + "/n" + level + ".json")).GET().build();
			HttpResponse<Path> response = httpClient.send(request, HttpResponse.BodyHandlers.ofFile(file));
			if (response.statusCode() != 200) {
				throw new IOException("Failed to download OpenJLPT n" + level + ".json, HTTP " + response.statusCode());
			}
			files.add(file);
		}
		return files;
	}
}
