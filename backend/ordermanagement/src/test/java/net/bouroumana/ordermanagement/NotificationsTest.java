package net.bouroumana.ordermanagement;

import com.jayway.jsonpath.JsonPath;
import net.bouroumana.ordermanagement.user.Role;
import net.bouroumana.ordermanagement.user.User;
import net.bouroumana.ordermanagement.user.UserStatus;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Who is notified of what, by which channel, and the bell endpoints (NOT-03 to NOT-12).
 * Rolled back like the other feature tests, so emails are checked as "requested" here;
 * EmailDeliveryTest checks that they really leave.
 */
class NotificationsTest extends ApiTestSupport {

	// --- The order owner: bell and email -----------------------------------------

	@Test
	void theOwnerIsNotifiedOfEachStatusChange() throws Exception {
		User owner = newUser();
		long order = delivered(owner);

		getAs(owner, "/api/me/notifications")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content[*].message", contains(
						"Your order \"Office chair\" was delivered.",
						"Your order \"Office chair\" was confirmed.")))
				.andExpect(jsonPath("$.content[0].type").value("ORDER_STATUS_CHANGED"))
				.andExpect(jsonPath("$.content[0].target.type").value("ORDER"))
				.andExpect(jsonPath("$.content[0].target.id").value(order))
				.andExpect(jsonPath("$.content[0].readAt").doesNotExist());

		// The email says the same thing
		assertThat(emails.requestedFor(owner.getEmail())).hasSize(2);
		assertThat(emails.requestedFor(owner.getEmail()).getLast().body())
				.contains("Your order \"Office chair\" was delivered.");
	}

	@Test
	void aCancellationByAnAdminIncludesTheReason() throws Exception {
		User owner = newUser();
		long order = product(owner);

		postAs(founder(), "/api/admin/orders/" + order + "/cancel", "{ \"reason\": \"Out of stock.\" }");

		assertThat(messages(owner)).containsExactly(
				"Your order \"Office chair\" was cancelled. Reason: Out of stock.");
	}

	@Test
	void theOwnerIsNotifiedOfAnEditOnlyIfSomethingChanged() throws Exception {
		User owner = newUser();
		long order = product(owner);

		// Same values as before: nothing changed
		putAs(founder(), "/api/admin/orders/" + order, """
				{ "title": "Office chair", "quantity": 2, "comment": "Needed for work." }
				""").andExpect(status().isOk());
		assertThat(messages(owner)).isEmpty();

		putAs(founder(), "/api/admin/orders/" + order, """
				{ "title": "Office chair", "quantity": 1, "comment": "Needed for work." }
				""").andExpect(status().isOk());
		assertThat(messages(owner)).containsExactly("An administrator changed your order \"Office chair\".");
	}

	@Test
	void returnDecisionsIncludeTheComment() throws Exception {
		User owner = newUser();
		long order = delivered(owner);
		long first = pendingReturn(owner, order);
		postAs(founder(), "/api/admin/return-requests/" + first + "/reject", "{ \"comment\": \"Wheel replaced.\" }");
		long second = pendingReturn(owner, order);
		postAs(founder(), "/api/admin/return-requests/" + second + "/accept", null);

		assertThat(messages(owner)).startsWith(
				"Your return request for \"Office chair\" was accepted.",
				"Your return request for \"Office chair\" was rejected. Comment: Wheel replaced.");
	}

	// --- Nobody is notified of their own action (NOT-09) -----------------------------

	@Test
	void anOrderForYourselfNotifiesTheAdminsOnly() throws Exception {
		User owner = newUser();
		User admin = newAdmin();

		product(owner);

		assertThat(messages(owner)).isEmpty();
		assertThat(emails.requestedFor(owner.getEmail())).isEmpty();
		assertThat(messages(admin)).containsExactly(
				"New order to review: \"Office chair\", from Jane " + owner.getLastName() + ".");
		assertThat(emails.requestedFor(admin.getEmail())).as("admins: bell only").isEmpty();
	}

	@Test
	void anOrderOnBehalfNotifiesTheOwnerAndTheOtherAdmins() throws Exception {
		User owner = newUser();
		User creator = newAdmin();
		User otherAdmin = newAdmin();

		postAs(creator, "/api/admin/orders", """
				{ "userId": %d, "title": "Laptop", "type": "PRODUCT", "quantity": 1, "comment": "New hire." }
				""".formatted(owner.getId())).andExpect(status().isCreated());

		assertThat(messages(owner)).containsExactly("An administrator placed an order for you: \"Laptop\".");
		assertThat(emails.requestedFor(owner.getEmail())).hasSize(1);
		assertThat(messages(creator)).isEmpty();
		assertThat(messages(otherAdmin)).hasSize(1);
	}

	@Test
	void anAdminIsNotAskedToReviewTheirOwnOrderOrReturn() throws Exception {
		User admin = newAdmin();
		User otherAdmin = newAdmin();

		pendingReturn(admin, delivered(admin));

		assertThat(messages(admin)).noneMatch(message -> message.contains("to review"));
		assertThat(messages(otherAdmin)).containsExactly(
				"New return request to review: \"Office chair\", from Jane " + admin.getLastName() + ".",
				"New order to review: \"Office chair\", from Jane " + admin.getLastName() + ".");
	}

	@Test
	void onlyActiveAdminsAreAskedToReview() throws Exception {
		User inactive = saveUser(Role.ADMIN, UserStatus.INACTIVE);

		product(newUser());

		assertThat(notificationRepository.countByUserIdAndReadAtIsNull(inactive.getId())).isZero();
	}

	// --- Accounts (NOT-08, NOT-12) ---------------------------------------------------

	@Test
	void anAdminIsToldWhenTheirAccountIsChanged() throws Exception {
		User admin = newAdmin();

		postAs(founder(), "/api/admin/users/" + admin.getId() + "/deactivate", null).andExpect(status().isOk());

		// They can't log in to see the bell: the email is what reaches them
		assertThat(emails.requestedFor(admin.getEmail())).hasSize(1);
		assertThat(emails.requestedFor(admin.getEmail()).getFirst().body())
				.contains("Another administrator deactivated your account.");

		postAs(founder(), "/api/admin/users/" + admin.getId() + "/reactivate", null).andExpect(status().isOk());
		assertThat(messages(admin)).startsWith("Another administrator reactivated your account.");
	}

	@Test
	void aDemotedAdminIsTold() throws Exception {
		User admin = newAdmin();

		putAs(founder(), "/api/admin/users/" + admin.getId(), """
				{ "firstName": "Jane", "lastName": "Doe", "email": "%s", "role": "USER" }
				""".formatted(admin.getEmail())).andExpect(status().isOk());

		assertThat(messages(admin)).containsExactly("Another administrator changed your role to USER.");
	}

	@Test
	void closingAUsersAccountSendsThemNothing() throws Exception {
		User user = newUser();
		product(user);

		postAs(founder(), "/api/admin/users/" + user.getId() + "/deactivate", null).andExpect(status().isOk());

		assertThat(notificationRepository.countByUserIdAndReadAtIsNull(user.getId())).isZero();
		assertThat(emails.requestedFor(user.getEmail())).isEmpty();
	}

	// --- Reading the bell (NOT-11) ---------------------------------------------------

	@Test
	void marksOneThenAllAsRead() throws Exception {
		User owner = newUser();
		delivered(owner);
		confirmed(owner);
		expectUnread(owner, 3);

		int first = JsonPath.read(body(getAs(owner, "/api/me/notifications")), "$.content[0].id");
		postAs(owner, "/api/me/notifications/" + first + "/read", null).andExpect(status().isNoContent());
		postAs(owner, "/api/me/notifications/" + first + "/read", null).andExpect(status().isNoContent());
		expectUnread(owner, 2);
		getAs(owner, "/api/me/notifications").andExpect(jsonPath("$.content[0].readAt").exists());
		getAs(owner, "/api/me/notifications?unread=true").andExpect(jsonPath("$.totalElements").value(2));

		postAs(owner, "/api/me/notifications/read-all", null).andExpect(status().isNoContent());
		expectUnread(owner, 0);
		getAs(owner, "/api/me/notifications").andExpect(jsonPath("$.totalElements").value(3));
	}

	@Test
	void someoneElsesNotificationIsNotFound() throws Exception {
		User owner = newUser();
		confirmed(owner);
		int id = JsonPath.read(body(getAs(owner, "/api/me/notifications")), "$.content[0].id");

		User other = newUser();
		postAs(other, "/api/me/notifications/" + id + "/read", null).andExpect(status().isNotFound());
		postAs(other, "/api/me/notifications/read-all", null).andExpect(status().isNoContent());

		expectUnread(owner, 1);
	}

	// --- Helpers ---------------------------------------------------------------------

	private List<String> messages(User user) throws Exception {
		return JsonPath.read(body(getAs(user, "/api/me/notifications").andExpect(status().isOk())),
				"$.content[*].message");
	}

	private void expectUnread(User user, int count) throws Exception {
		getAs(user, "/api/me/notifications/unread-count")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.count").value(count));
	}
}
