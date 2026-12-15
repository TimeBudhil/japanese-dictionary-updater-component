package badee.updaterComponent.hub;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import badee.updaterComponent.support.IntegrationTest;
import java.io.IOException;
import java.io.InputStream;
import java.time.Duration;
import java.util.List;
import java.util.Properties;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ClassPathResource;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

/**
 * R28.1 and R28.2: how a run starts (cron, admin API, start-up in the docker
 * profile) and that admin and start-up runs queue on one background thread.
 * The context turns {@code updater.run-on-startup} on, as the docker profile
 * does, and adds a slow {@code probe} module that records the threads and the
 * overlap of its runs.
 */
@TestPropertySource(properties = "updater.run-on-startup=true")
@Import(RunStartsIT.ProbeConfig.class)
class RunStartsIT extends IntegrationTest {

	private static final String HEADER = """
			<?xml version="1.0" encoding="UTF-8"?>
			<!DOCTYPE JMnedict [
			<!ELEMENT JMnedict (entry*)>
			<!ENTITY surname "family or surname">
			]>
			<JMnedict>
			""";

	private static final String TANAKA = """
			<entry>
			<ent_seq>5000002</ent_seq>
			<k_ele><keb>田中</keb></k_ele>
			<r_ele><reb>たなか</reb></r_ele>
			<trans><name_type>&surname;</name_type><trans_det>Tanaka</trans_det></trans>
			</entry>
			</JMnedict>
			""";

	static final Probe probe = new Probe();

	private long since;

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private UpdateScheduler scheduler;

	@Autowired
	private ConfigurableApplicationContext context;

	@BeforeEach
	void markStart() {
		since = System.nanoTime();
		fixtures.publishGzipped("/JMnedict.xml.gz", HEADER + TANAKA);
	}

	@Test
	void theCronIsAtThreeUtcAndRunsEverySourceOnTheCallingThread() throws IOException, NoSuchMethodException {
		Properties defaults = new Properties();
		try (InputStream in = new ClassPathResource("application.properties").getInputStream()) {
			defaults.load(in);
		}
		assertEquals("0 0 3 * * *", defaults.getProperty("updater.schedule.cron"));
		assertEquals("${updater.schedule.cron}",
				UpdateScheduler.class.getMethod("runAll").getAnnotation(Scheduled.class).cron());

		scheduler.runAll();

		assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM name_entry", Integer.class));
		assertEquals(List.of(Thread.currentThread().getName()),
				probe.runsSince(since).stream().map(ProbeRun::thread).toList(),
				"cron run is not moved onto the background thread");
	}

	@Test
	void theAdminApiStartsARunInTheBackground() throws Exception {
		mockMvc.perform(post("/admin/updates/jmnedict").header("Authorization", "Bearer dev-token"))
				.andExpect(status().isAccepted());

		awaitNames(1);
	}

	@Test
	void startupStartsARunOfEveryModule() throws Exception {
		context.publishEvent(new ApplicationReadyEvent(
				new SpringApplication(), new String[0], context, Duration.ZERO));

		awaitNames(1);
		await(() -> probe.runsSince(since).size() == 1);
	}

	@Test
	void adminAndStartupRunsQueueOnOneBackgroundThread() throws Exception {
		mockMvc.perform(post("/admin/updates/probe").header("Authorization", "Bearer dev-token"))
				.andExpect(status().isAccepted());
		context.publishEvent(new ApplicationReadyEvent(
				new SpringApplication(), new String[0], context, Duration.ZERO));

		await(() -> probe.runsSince(since).size() == 2);

		List<ProbeRun> runs = probe.runsSince(since);
		assertEquals(runs.get(0).thread(), runs.get(1).thread(), "one thread ran both");
		assertNotEquals(Thread.currentThread().getName(), runs.get(0).thread());
		assertTrue(runs.get(1).start() >= runs.get(0).end(), "the second run waited for the first");
	}

	private void awaitNames(int expected) throws InterruptedException {
		await(() -> jdbc.queryForObject("SELECT count(*) FROM name_entry", Integer.class) == expected);
	}

	private static void await(java.util.function.BooleanSupplier condition) throws InterruptedException {
		long deadline = System.currentTimeMillis() + 60_000;
		while (!condition.getAsBoolean()) {
			assertTrue(System.currentTimeMillis() < deadline, "timed out waiting");
			Thread.sleep(100);
		}
	}

	record ProbeRun(String thread, long start, long end) {}

	static final class Probe implements DataSourceModule {
		final List<ProbeRun> runs = new CopyOnWriteArrayList<>();

		/** Runs that started at or after {@code since}; earlier ones belong to context start-up. */
		List<ProbeRun> runsSince(long since) {
			return runs.stream().filter(r -> r.start() >= since).toList();
		}

		@Override
		public String id() {
			return "probe";
		}

		@Override
		public void run() {
			long start = System.nanoTime();
			try {
				Thread.sleep(500);
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
			}
			runs.add(new ProbeRun(Thread.currentThread().getName(), start, System.nanoTime()));
		}
	}

	@TestConfiguration
	static class ProbeConfig {
		@Bean
		DataSourceModule probeModule() {
			return probe;
		}
	}
}
