package net.bouroumana.ordermanagement;

import jakarta.servlet.http.Cookie;
import net.bouroumana.ordermanagement.audit.AuditAction;
import net.bouroumana.ordermanagement.audit.AuditLog;
import net.bouroumana.ordermanagement.audit.AuditTargetType;
import net.bouroumana.ordermanagement.auth.RefreshTokenCookie;
import net.bouroumana.ordermanagement.user.Role;
import net.bouroumana.ordermanagement.user.User;
import net.bouroumana.ordermanagement.user.UserStatus;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** User management and invitations (contract, sections 2 and 6; ACC, USR, A1..A7). */
class AdminUsersTest extends ApiTestSupport {

	// --- Create and invite -----------------------------------------------------

	@Test
	void invitationJourneyFromCreationToFirstLogin() throws Exception {
		String email = "ali-" + UUID.randomUUID() + "@test.local";

		long id = id(postAs(founder(), "/api/admin/users", """
				{ "firstName": "Ali", "lastName": "Benali", "email": "%s", "role": "USER" }
				""".formatted(email.toUpperCase()))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.email").value(email))
				.andExpect(jsonPath("$.status").value("INVITED"))
				.andExpect(jsonPath("$.allowedActions", hasItem("RESEND_INVITATION")))
				.andExpect(jsonPath("$.allowedActions", not(hasItem("DEACTIVATE")))));

		// An INVITED account can't log in
		login(email, "anything-long").andExpect(status().isUnauthorized());

		// The email contains a link; the page checks it before the user types anything
		String token = emails.lastTokenFor(email);
		postAnonymous("/api/auth/token/check", "{ \"token\": \"%s\" }".formatted(token))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.type").value("INVITE"))
				.andExpect(jsonPath("$.firstName").value("Ali"));

		// Password rules
		postAnonymous("/api/auth/set-password", "{ \"token\": \"%s\", \"newPassword\": \"short\" }".formatted(token))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors[0].field").value("newPassword"));
		postAnonymous("/api/auth/set-password", "{ \"token\": \"%s\", \"newPassword\": \"%s\" }".formatted(token, email))
				.andExpect(jsonPath("$.errors[0].message").value("Password must be different from your email."));

		// Setting the password activates the account
		postAnonymous("/api/auth/set-password", "{ \"token\": \"%s\", \"newPassword\": \"a-good-password\" }".formatted(token))
				.andExpect(status().isNoContent());
		assertThat(userRepository.findById(id).orElseThrow().getStatus()).isEqualTo(UserStatus.ACTIVE);
		login(email, "a-good-password").andExpect(status().isOk());

		// The link works only once
		postAnonymous("/api/auth/token/check", "{ \"token\": \"%s\" }".formatted(token))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("INVALID_TOKEN"));

		assertThat(audit(AuditAction.USER_CREATED, AuditTargetType.USER, id)).hasSize(1);
		assertThat(audit(AuditAction.INVITATION_ACCEPTED, AuditTargetType.USER, id)).hasSize(1);
	}

	@Test
	void anEmailCanOnlyBeUsedOnce() throws Exception {
		User existing = newUser();

		postAs(founder(), "/api/admin/users", """
				{ "firstName": "Ali", "lastName": "Benali", "email": "%s", "role": "USER" }
				""".formatted(existing.getEmail().toUpperCase()))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("EMAIL_ALREADY_USED"));
	}

	@Test
	void resendingAnInvitationReplacesTheLink() throws Exception {
		User invited = saveUser(Role.USER, UserStatus.INVITED);
		postAs(founder(), "/api/admin/users/" + invited.getId() + "/resend-invitation", null)
				.andExpect(status().isNoContent());
		String first = emails.lastTokenFor(invited.getEmail());

		postAs(founder(), "/api/admin/users/" + invited.getId() + "/resend-invitation", null);
		String second = emails.lastTokenFor(invited.getEmail());

		postAnonymous("/api/auth/token/check", "{ \"token\": \"%s\" }".formatted(first))
				.andExpect(status().isConflict());
		postAnonymous("/api/auth/token/check", "{ \"token\": \"%s\" }".formatted(second))
				.andExpect(status().isOk());
	}

	@Test
	void anInvitationExpiresAfter72Hours() throws Exception {
		User invited = saveUser(Role.USER, UserStatus.INVITED);
		postAs(founder(), "/api/admin/users/" + invited.getId() + "/resend-invitation", null);
		String token = emails.lastTokenFor(invited.getEmail());

		clock.advance(Duration.ofHours(73));

		postAnonymous("/api/auth/token/check", "{ \"token\": \"%s\" }".formatted(token))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("INVALID_TOKEN"));
	}

	// --- Edit ------------------------------------------------------------------

	@Test
	void editsNamesEmailAndRole() throws Exception {
		User user = newUser();

		putAs(founder(), "/api/admin/users/" + user.getId(), """
				{ "firstName": "Janet", "lastName": "Doe", "email": "janet-%s@test.local", "role": "ADMIN" }
				""".formatted(UUID.randomUUID()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.firstName").value("Janet"))
				.andExpect(jsonPath("$.role").value("ADMIN"));

		AuditLog edit = audit(AuditAction.USER_EDITED, AuditTargetType.USER, user.getId()).getFirst();
		assertThat(edit.getDetails()).containsKeys("firstName", "lastName", "email", "role");
	}

	@Test
	void anAdminEditsTheirOwnNameButNotTheirOwnRole() throws Exception {
		User admin = newAdmin();
		String body = """
				{ "firstName": "New", "lastName": "Name", "email": "%s", "role": "%s" }
				""";

		putAs(admin, "/api/admin/users/" + admin.getId(), body.formatted(admin.getEmail(), "ADMIN"))
				.andExpect(status().isOk());
		putAs(admin, "/api/admin/users/" + admin.getId(), body.formatted(admin.getEmail(), "USER"))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.code").value("OWN_ACCOUNT"));
	}

	@Test
	void theFounderIsProtected() throws Exception {
		User admin = newAdmin();

		getAs(admin, "/api/admin/users/" + User.FOUNDER_ID)
				.andExpect(jsonPath("$.founder").value(true))
				.andExpect(jsonPath("$.allowedActions").isEmpty());
		postAs(admin, "/api/admin/users/" + User.FOUNDER_ID + "/deactivate", null)
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.code").value("FOUNDER_PROTECTED"));
		deleteAs(admin, "/api/admin/users/" + User.FOUNDER_ID)
				.andExpect(jsonPath("$.code").value("FOUNDER_PROTECTED"));
	}

	// --- Deactivate: the cascade -----------------------------------------------

	@Test
	void deactivatingEndsEverythingTheUserHadOpen() throws Exception {
		User user = newUser();
		long pending = product(user);
		long confirmed = confirmed(user);
		long request = pendingReturn(user, delivered(user));
		String refresh = login(user.getEmail(), PASSWORD).andReturn().getResponse()
				.getCookie(RefreshTokenCookie.NAME).getValue();

		postAs(founder(), "/api/admin/users/" + user.getId() + "/deactivate", null)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("INACTIVE"))
				.andExpect(jsonPath("$.allowedActions", hasItem("REACTIVATE")));

		// Open orders cancelled by the system, pending return withdrawn
		getAs(founder(), "/api/admin/orders/" + pending)
				.andExpect(jsonPath("$.status").value("CANCELLED"))
				.andExpect(jsonPath("$.cancelReason").value("Account deactivated"))
				.andExpect(jsonPath("$.cancelledBy").doesNotExist());
		getAs(founder(), "/api/admin/orders/" + confirmed).andExpect(jsonPath("$.status").value("CANCELLED"));
		getAs(founder(), "/api/admin/return-requests/" + request).andExpect(jsonPath("$.status").value("WITHDRAWN"));

		// Sessions are over, and the access token no longer works
		mockMvc.perform(post("/api/auth/refresh").cookie(new Cookie(RefreshTokenCookie.NAME, refresh)))
				.andExpect(status().isUnauthorized());
		getAs(user, "/api/me").andExpect(status().isUnauthorized());

		AuditLog entry = audit(AuditAction.USER_DEACTIVATED, AuditTargetType.USER, user.getId()).getFirst();
		assertThat((List<?>) entry.getDetails().get("cancelledOrders")).hasSize(2);
		assertThat((List<?>) entry.getDetails().get("withdrawnReturns")).hasSize(1);
	}

	@Test
	void deactivationRules() throws Exception {
		User admin = newAdmin();
		User invited = saveUser(Role.USER, UserStatus.INVITED);

		postAs(admin, "/api/admin/users/" + invited.getId() + "/deactivate", null)
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("INVALID_STATUS_TRANSITION"));
		postAs(admin, "/api/admin/users/" + admin.getId() + "/deactivate", null)
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.code").value("OWN_ACCOUNT"));
	}

	@Test
	void reactivatingDoesNotBringOrdersBack() throws Exception {
		User user = newUser();
		long order = product(user);
		postAs(founder(), "/api/admin/users/" + user.getId() + "/deactivate", null);

		postAs(founder(), "/api/admin/users/" + user.getId() + "/reactivate", null)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("ACTIVE"));
		getAs(founder(), "/api/admin/orders/" + order).andExpect(jsonPath("$.status").value("CANCELLED"));
	}

	// --- Delete and restore ----------------------------------------------------

	@Test
	void deleteHidesTheUserAndFreesTheEmail() throws Exception {
		User user = newUser();

		deleteAs(founder(), "/api/admin/users/" + user.getId()).andExpect(status().isNoContent());

		getAs(founder(), "/api/admin/users?email=" + user.getEmail()).andExpect(jsonPath("$.totalElements").value(0));
		getAs(founder(), "/api/admin/users?deleted=true&email=" + user.getEmail())
				.andExpect(jsonPath("$.totalElements").value(1))
				.andExpect(jsonPath("$.content[0].deleted").value(true))
				.andExpect(jsonPath("$.content[0].allowedActions[0]").value("RESTORE"));
		login(user.getEmail(), PASSWORD).andExpect(status().isUnauthorized());

		// USR-06: the email can be used by a new account...
		postAs(founder(), "/api/admin/users", """
				{ "firstName": "New", "lastName": "Person", "email": "%s", "role": "USER" }
				""".formatted(user.getEmail()))
				.andExpect(status().isCreated());

		// ...and then the old account can't be restored (USR-05)
		postAs(founder(), "/api/admin/users/" + user.getId() + "/restore", null)
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("EMAIL_ALREADY_USED"));
	}

	@Test
	void restoreReturnsToThePreviousStatus() throws Exception {
		User user = saveUser(Role.USER, UserStatus.INACTIVE);
		deleteAs(founder(), "/api/admin/users/" + user.getId());

		postAs(founder(), "/api/admin/users/" + user.getId() + "/restore", null)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.deleted").value(false))
				.andExpect(jsonPath("$.status").value("INACTIVE"));
	}

	// --- Reset by an admin -----------------------------------------------------

	@Test
	void sendsAResetLinkOnlyToActiveAccounts() throws Exception {
		User active = newUser();
		User invited = saveUser(Role.USER, UserStatus.INVITED);

		postAs(founder(), "/api/admin/users/" + active.getId() + "/send-password-reset", null)
				.andExpect(status().isNoContent());
		assertThat(emails.requestedFor(active.getEmail())).hasSize(1);

		postAs(founder(), "/api/admin/users/" + invited.getId() + "/send-password-reset", null)
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("USER_NOT_ACTIVE"));
	}

	// --- List ------------------------------------------------------------------

	@Test
	void filtersTheList() throws Exception {
		User admin = newAdmin();
		newUser();

		getAs(founder(), "/api/admin/users?role=ADMIN&lastName=" + admin.getLastName())
				.andExpect(jsonPath("$.totalElements").value(1))
				.andExpect(jsonPath("$.content[0].passwordHash").doesNotExist())
				.andExpect(jsonPath("$.content[0].allowedActions",
						containsInAnyOrder("EDIT", "CHANGE_ROLE", "DELETE", "DEACTIVATE", "SEND_PASSWORD_RESET")));
	}

	// --- Refusals and filters found missing by the coverage report (Phase 6) ------

	@Test
	void anotherAccountsEmailCantBeTaken() throws Exception {
		User user = newUser();
		User other = newUser();

		putAs(founder(), "/api/admin/users/" + user.getId(), """
				{ "firstName": "Jane", "lastName": "Doe", "email": "%s", "role": "USER" }
				""".formatted(other.getEmail()))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("EMAIL_ALREADY_USED"));
	}

	@Test
	void aDeletedAccountCanOnlyBeRestored() throws Exception {
		User user = newUser();
		String url = "/api/admin/users/" + user.getId();
		postAs(founder(), url + "/restore", null).andExpect(status().isConflict());   // not deleted yet
		deleteAs(founder(), url).andExpect(status().isNoContent());

		putAs(founder(), url, """
				{ "firstName": "Jane", "lastName": "Doe", "email": "%s", "role": "USER" }
				""".formatted(user.getEmail())).andExpect(status().isConflict());
		deleteAs(founder(), url).andExpect(status().isConflict());
		postAs(founder(), url + "/deactivate", null).andExpect(status().isConflict());
		postAs(founder(), url + "/send-password-reset", null)
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("USER_NOT_ACTIVE"));
	}

	@Test
	void closingAnAccountKillsItsOpenLinks() throws Exception {
		User invited = saveUser(Role.USER, UserStatus.INVITED);
		postAs(founder(), "/api/admin/users/" + invited.getId() + "/resend-invitation", null);
		User active = newUser();
		postAs(founder(), "/api/admin/users/" + active.getId() + "/send-password-reset", null);

		deleteAs(founder(), "/api/admin/users/" + invited.getId());
		postAs(founder(), "/api/admin/users/" + active.getId() + "/deactivate", null);

		for (User user : List.of(invited, active)) {
			postAnonymous("/api/auth/set-password", "{ \"token\": \"%s\", \"newPassword\": \"a-good-password\" }"
					.formatted(emails.lastTokenFor(user.getEmail())))
					.andExpect(status().isConflict())
					.andExpect(jsonPath("$.code").value("INVALID_TOKEN"));
		}
	}

	@Test
	void anUnknownUserIsNotFound() throws Exception {
		getAs(founder(), "/api/admin/users/999999").andExpect(status().isNotFound());
	}

	@Test
	void filtersByFirstNameAndStatus() throws Exception {
		User inactive = saveUser(Role.USER, UserStatus.INACTIVE);

		getAs(founder(), "/api/admin/users?firstName=jan&status=INACTIVE&lastName=" + inactive.getLastName())
				.andExpect(jsonPath("$.totalElements").value(1));
		getAs(founder(), "/api/admin/users?firstName=nobody&lastName=" + inactive.getLastName())
				.andExpect(jsonPath("$.totalElements").value(0));
		getAs(founder(), "/api/admin/users?status=ACTIVE&lastName=" + inactive.getLastName())
				.andExpect(jsonPath("$.totalElements").value(0));
	}

	/** The menu of the founder has no "My space": the profile must say who the founder is. */
	@Test
	void theProfileTellsWhoTheFounderIs() throws Exception {
		getAs(founder(), "/api/me").andExpect(jsonPath("$.founder").value(true));
		getAs(newUser(), "/api/me").andExpect(jsonPath("$.founder").value(false));
	}
}
