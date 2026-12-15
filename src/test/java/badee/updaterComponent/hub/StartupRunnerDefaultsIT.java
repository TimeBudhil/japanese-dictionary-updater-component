package badee.updaterComponent.hub;

import static org.junit.jupiter.api.Assertions.assertTrue;

import badee.updaterComponent.support.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;

/** R28.1: outside the docker profile (run-on-startup off) nothing runs at start-up. */
class StartupRunnerDefaultsIT extends IntegrationTest {

	@Autowired
	private ApplicationContext context;

	@Test
	void noStartupRunnerWithoutTheDockerSetting() {
		assertTrue(context.getBeansOfType(StartupUpdateRunner.class).isEmpty());
	}
}
