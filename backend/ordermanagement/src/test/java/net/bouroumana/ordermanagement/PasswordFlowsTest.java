package net.bouroumana.ordermanagement;

import java.util.List;
import com.jayway.jsonpath.JsonPath;
import jakarta.servlet.http.Cookie;
import net.bouroumana.ordermanagement.audit.AuditAction;
import net.bouroumana.ordermanagement.audit.AuditTargetType;
import net.bouroumana.ordermanagement.auth.RefreshTokenCookie;
import net.bouroumana.ordermanagement.user.Role;
import net.bouroumana.ordermanagement.user.User;
import net.bouroumana.ordermanagement.user.UserStatus;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Forgot password, reset links and changing one's own password (AUTH-04..07, AUTH-09). */
class PasswordFlowsTest extends ApiTestSupport {

	// --- Forgot password -------------------------------------------------------

	@Test
	void forgotPasswordAlwaysAnswersTheSame() throws Exception {
		User active = newUser();
		User inactive = saveUser(Role.USER, UserStatus.INACTIVE);
		String unknown = "nobody-" + active.getId() + "@test.local";

		forgot(active.getEmail()).andExpect(status().isAccepted());
		forgot(inactive.getEmail()).andExpect(status().isAccepted());
		forgot(unknown).andExpect(status().isAccepted());

		// Only the active account actually gets an email
		assertThat(emails.requestedFor(active.getEmail())).hasSize(1);
		assertThat(emails.requestedFor(inactive.getEmail())).isEmpty();
		assertThat(emails.requestedFor(unknown)).isEmpty();
	}

	@Test
	void resetJourneyEndsEverySession() throws Exception {
		User user = newUser();
		String oldSession = refreshCookie(login(user.getEmail(), PASSWORD));

		forgot(user.getEmail());
		String token = emails.lastTokenFor(user.getEmail());
		postAnonymous("/api/auth/token/check", "{ \"token\": \"%s\" }".formatted(token))
				.andExpect(jsonPath("$.type").value("RESET"));

		postAnonymous("/api/auth/set-password", "{ \"token\": \"%s\", \"newPassword\": \"my-new-password\" }"
				.formatted(token))
				.andExpect(status().isNoContent());

		refresh(oldSession).andExpect(status().isUnauthorized());   // AUTH-09
		login(user.getEmail(), PASSWORD).andExpect(status().isUnauthorized());
		login(user.getEmail(), "my-new-password").andExpect(status().isOk());
		assertThat(audit(AuditAction.PASSWORD_RESET_COMPLETED, AuditTargetType.USER, user.getId())).hasSize(1);
	}

	@Test
	void aResetLinkExpiresAfterOneHour() throws Exception {
		User user = newUser();
		forgot(user.getEmail());
		String token = emails.lastTokenFor(user.getEmail());

		clock.advance(Duration.ofMinutes(61));

		postAnonymous("/api/auth/set-password", "{ \"token\": \"%s\", \"newPassword\": \"my-new-password\" }"
				.formatted(token))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("INVALID_TOKEN"));
	}

	@Test
	void aNewerResetLinkReplacesTheOlderOne() throws Exception {
		User user = newUser();
		forgot(user.getEmail());
		String first = emails.lastTokenFor(user.getEmail());
		forgot(user.getEmail());

		postAnonymous("/api/auth/token/check", "{ \"token\": \"%s\" }".formatted(first))
				.andExpect(status().isConflict());
	}

	@Test
	void anUnknownTokenIsInvalid() throws Exception {
		postAnonymous("/api/auth/token/check", "{ \"token\": \"not-a-real-token\" }")
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("INVALID_TOKEN"));
	}

	// --- Change my password ----------------------------------------------------

	@Test
	void changingMyPasswordKeepsMeLoggedInHereOnly() throws Exception {
		User user = newUser();
		String otherDevice = refreshCookie(login(user.getEmail(), PASSWORD));
		String accessToken = JsonPath.read(body(login(user.getEmail(), PASSWORD)), "$.accessToken");

		ResultActions changed = mockMvc.perform(put("/api/me/password")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"currentPassword\": \"%s\", \"newPassword\": \"another-password\" }".formatted(PASSWORD)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.accessToken").isNotEmpty())
				.andExpect(header().string(HttpHeaders.SET_COOKIE, containsString(RefreshTokenCookie.NAME + "=")));

		refresh(otherDevice).andExpect(status().isUnauthorized());   // the other device is logged out
		refresh(refreshCookie(changed)).andExpect(status().isOk());   // this one carries on
		login(user.getEmail(), "another-password").andExpect(status().isOk());
	}

	@Test
	void theCurrentPasswordMustBeRight() throws Exception {
		putAs(newUser(), "/api/me/password", """
				{ "currentPassword": "wrong-password", "newPassword": "another-password" }
				""")
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("WRONG_CURRENT_PASSWORD"));
	}

	@Test
	void theNewPasswordFollowsTheRules() throws Exception {
		putAs(newUser(), "/api/me/password", """
				{ "currentPassword": "%s", "newPassword": "short" }
				""".formatted(PASSWORD))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors[0].field").value("newPassword"));
	}

	// --- Helpers ---------------------------------------------------------------

	private ResultActions forgot(String email) throws Exception {
		return postAnonymous("/api/auth/forgot-password", "{ \"email\": \"%s\" }".formatted(email));
	}

	private ResultActions refresh(String refreshToken) throws Exception {
		return mockMvc.perform(post("/api/auth/refresh").cookie(new Cookie(RefreshTokenCookie.NAME, refreshToken)));
	}

	private static String refreshCookie(ResultActions result) {
		return result.andReturn().getResponse().getCookie(RefreshTokenCookie.NAME).getValue();
	}

	/** 64 characters is our limit, but BCrypt's is 72 bytes, and "é" takes 2. */
	@Test
	void tooLongPasswordsAreRefusedCleanly() throws Exception {
		for (String tooLong : List.of("a".repeat(65), "é".repeat(40))) {
			putAs(newUser(), "/api/me/password", """
					{ "currentPassword": "%s", "newPassword": "%s" }
					""".formatted(PASSWORD, tooLong))
					.andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.errors[0].field").value("newPassword"));
		}
	}
}
