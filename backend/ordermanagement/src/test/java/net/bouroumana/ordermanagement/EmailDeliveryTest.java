package net.bouroumana.ordermanagement;

import net.bouroumana.ordermanagement.auth.PasswordLinkService;
import net.bouroumana.ordermanagement.user.User;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mail.MailSendException;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Emails really leave: after the commit, in the background, and without ever blocking the
 * action (NOT-10). NOT_SUPPORTED turns off the test transaction of ApiTestSupport: each request
 * commits for real, as in production. The rows stay, but every test uses its own users.
 */
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class EmailDeliveryTest extends ApiTestSupport {

	private static final Duration SOON = Duration.ofSeconds(5);

	@Autowired
	private PasswordLinkService passwordLinkService;

	@Autowired
	private TransactionTemplate transaction;

	@Test
	void anEmailIsSentAfterTheCommit() throws Exception {
		User owner = newUser();
		confirmed(owner);

		await().atMost(SOON).untilAsserted(() -> assertThat(emails.sentTo(owner.getEmail())).hasSize(1));
		assertThat(emails.sentTo(owner.getEmail()).getFirst().subject()).isEqualTo("Your order has a new status");
	}

	@Test
	void nothingIsSentWhenTheTransactionIsRolledBack() {
		User user = newUser();

		transaction.executeWithoutResult(tx -> {
			passwordLinkService.sendPasswordReset(user);
			tx.setRollbackOnly();
		});

		assertThat(emails.requestedFor(user.getEmail())).hasSize(1);
		await().during(Duration.ofMillis(500)).atMost(SOON)
				.until(() -> emails.sentTo(user.getEmail()).isEmpty());
	}

	@Test
	void theActionSucceedsWhenTheMailServerIsDown() throws Exception {
		User owner = newUser();
		CountDownLatch tried = new CountDownLatch(1);
		emails.beforeSendingTo(owner.getEmail(), () -> {
			tried.countDown();
			throw new MailSendException("Mail server is down (simulated)");
		});
		long order = product(owner);

		postAs(founder(), "/api/admin/orders/" + order + "/confirm", null).andExpect(status().isOk());

		assertThat(tried.await(5, TimeUnit.SECONDS)).as("sending was attempted").isTrue();
		getAs(owner, "/api/me/orders/" + order).andExpect(jsonPath("$.status").value("CONFIRMED"));
		getAs(owner, "/api/me/notifications/unread-count").andExpect(jsonPath("$.count").value(1));
	}

	/** AUTH-05: waiting for the mail server would reveal that the account exists. */
	@Test
	void forgotPasswordDoesNotWaitForTheMailServer() throws Exception {
		User user = newUser();
		CountDownLatch mailServer = new CountDownLatch(1);
		emails.beforeSendingTo(user.getEmail(), () -> waitFor(mailServer));

		postAnonymous("/api/auth/forgot-password", "{ \"email\": \"%s\" }".formatted(user.getEmail()))
				.andExpect(status().isAccepted());

		// The answer is already here, while the mail server is still holding the email
		assertThat(mailServer.getCount()).isEqualTo(1);
		assertThat(emails.sentTo(user.getEmail())).isEmpty();

		mailServer.countDown();
		await().atMost(SOON).untilAsserted(() -> assertThat(emails.sentTo(user.getEmail())).hasSize(1));
	}

	private static void waitFor(CountDownLatch latch) {
		try {
			latch.await(5, TimeUnit.SECONDS);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
	}
}
