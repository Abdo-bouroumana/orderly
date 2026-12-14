package net.bouroumana.ordermanagement;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.test.context.DynamicPropertyRegistrar;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;
import org.testcontainers.utility.MountableFile;

@TestConfiguration(proxyBeanMethods = false)
class TestcontainersConfiguration {

	static final String APP_USER = "om_app";
	static final String APP_PASSWORD = "app-test-password";

	@Bean
	PostgreSQLContainer postgresContainer() {
		return new PostgreSQLContainer(DockerImageName.parse("postgres:18"))
				// Same script as Docker Compose: creates the application account on first start
				.withCopyFileToContainer(
						MountableFile.forHostPath("../../database/init/01-create-app-user.sh", 0755),
						"/docker-entrypoint-initdb.d/01-create-app-user.sh")
				.withEnv("DB_APP_USER", APP_USER)
				.withEnv("DB_APP_PASSWORD", APP_PASSWORD);
	}

	/** Replaces the application's clock (@Primary wins over TimeConfig's), so tests can move time. */
	@Bean
	@Primary
	MutableClock testClock() {
		return new MutableClock();
	}

	/** Replaces SMTP: emails are kept in memory, so tests can read the links in them. */
	@Bean
	@Primary
	RecordingEmailSender testEmailSender() {
		return new RecordingEmailSender();
	}

	@Bean
	DynamicPropertyRegistrar databaseProperties(PostgreSQLContainer postgres) {
		return registry -> {
			registry.add("spring.datasource.url", postgres::getJdbcUrl);
			registry.add("spring.datasource.username", () -> APP_USER);
			registry.add("spring.datasource.password", () -> APP_PASSWORD);

			registry.add("spring.flyway.user", postgres::getUsername);
			registry.add("spring.flyway.password", postgres::getPassword);
			registry.add("spring.flyway.placeholders.app_user", () -> APP_USER);
			registry.add("spring.flyway.placeholders.founder_first_name", () -> "Test");
			registry.add("spring.flyway.placeholders.founder_last_name", () -> "Founder");
			registry.add("spring.flyway.placeholders.founder_email", () -> "founder@test.local");
			registry.add("spring.flyway.placeholders.founder_password_hash", () -> "$2a$10$not-a-real-hash-only-for-tests");

			// Fixed test key (37 bytes in Base64): it signs only test tokens
			registry.add("app.jwt.secret", () -> "dGVzdC1zZWNyZXQtdGhhdC1pcy1hdC1sZWFzdC0zMi1ieXRlcw==");
		};
	}

}
