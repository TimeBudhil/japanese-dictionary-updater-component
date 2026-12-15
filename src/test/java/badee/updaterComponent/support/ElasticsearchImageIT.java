package badee.updaterComponent.support;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import org.junit.jupiter.api.Test;

/**
 * Checks that the integration tests run on the custom Elasticsearch image with the kuromoji and
 * ICU analysis plugins, as the compose stack does (R14.2, R29.1, D158).
 */
class ElasticsearchImageIT extends IntegrationTest {

	@Test
	void serverListsTheKuromojiAndIcuPlugins() throws Exception {
		HttpResponse<String> response = HttpClient.newHttpClient().send(
				HttpRequest.newBuilder(URI.create("http://" + elasticsearch.getHttpHostAddress() + "/_cat/plugins")).build(),
				HttpResponse.BodyHandlers.ofString());

		assertThat(response.body()).contains("analysis-kuromoji").contains("analysis-icu");
	}
}
