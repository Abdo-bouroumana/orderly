package net.bouroumana.ordermanagement.email;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The one class the other tests replace: sends a real email over SMTP to a throwaway Mailpit
 * (same image as docker-compose.yml), then reads it back through Mailpit's web API.
 */
@Testcontainers
class SmtpEmailSenderTest {

	@Container
	private static final GenericContainer<?> MAILPIT =
			new GenericContainer<>(DockerImageName.parse("axllent/mailpit:v1.34.0")).withExposedPorts(1025, 8025);

	@Test
	void sendsARealEmail() throws Exception {
		JavaMailSenderImpl mailSender = new JavaMailSenderImpl();
		mailSender.setHost(MAILPIT.getHost());
		mailSender.setPort(MAILPIT.getMappedPort(1025));
		EmailSender sender = new SmtpEmailSender(mailSender,
				new EmailProperties("no-reply@gestionapp.local", "http://localhost:4200"));

		sender.send("ali@test.local", "Your order has a new status", "Your order \"Chaise été\" was confirmed.");

		String inbox = HttpClient.newHttpClient().send(
				HttpRequest.newBuilder(URI.create("http://%s:%d/api/v1/messages"
						.formatted(MAILPIT.getHost(), MAILPIT.getMappedPort(8025)))).build(),
				HttpResponse.BodyHandlers.ofString()).body();
		assertThat(JsonPath.<Integer>read(inbox, "$.messages.length()")).isEqualTo(1);
		assertThat(JsonPath.<String>read(inbox, "$.messages[0].From.Address")).isEqualTo("no-reply@gestionapp.local");
		assertThat(JsonPath.<String>read(inbox, "$.messages[0].To[0].Address")).isEqualTo("ali@test.local");
		assertThat(JsonPath.<String>read(inbox, "$.messages[0].Subject")).isEqualTo("Your order has a new status");
		assertThat(JsonPath.<String>read(inbox, "$.messages[0].Snippet")).contains("Chaise été");
	}
}
