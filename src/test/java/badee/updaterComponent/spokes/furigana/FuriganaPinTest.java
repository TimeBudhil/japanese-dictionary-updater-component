package badee.updaterComponent.spokes.furigana;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStream;
import java.util.Properties;
import org.junit.jupiter.api.Test;

class FuriganaPinTest {

	@Test
	void furiganaUrlIsPinnedToOneJmdictFuriganaRelease() throws Exception {
		Properties properties = new Properties();
		try (InputStream in = getClass().getResourceAsStream("/application.properties")) {
			properties.load(in);
		}
		String url = properties.getProperty("updater.furigana.url");

		assertTrue(url.matches("https://github\\.com/Doublevil/JmdictFurigana/releases/download/"
				+ "\\d+\\.\\d+\\.\\d+%2B\\d{4}-\\d{2}-\\d{2}/JmdictFurigana\\.txt"), url);
		assertFalse(url.contains("latest"));
	}
}
