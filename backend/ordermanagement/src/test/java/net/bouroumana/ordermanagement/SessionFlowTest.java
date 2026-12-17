package net.bouroumana.ordermanagement;

import com.jayway.jsonpath.JsonPath;
import jakarta.servlet.http.Cookie;
import net.bouroumana.ordermanagement.auth.RefreshTokenCookie;
import net.bouroumana.ordermanagement.token.RefreshToken;
import net.bouroumana.ordermanagement.token.RefreshTokenRepository;
import net.bouroumana.ordermanagement.user.Role;
import net.bouroumana.ordermanagement.user.User;
import net.bouroumana.ordermanagement.user.UserRepository;
import net.bouroumana.ordermanagement.user.UserStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The whole session flow, end to end: login, API calls, refresh with rotation,
 * theft detection, logout.
 *
 * Deliberately NOT @Transactional: each request commits for real, as in production.
 * That's the only way to prove that the sessions revoked after a reused token stay revoked
 * although the request ends with a 401 (noRollbackFor). Each test uses its own user
 * (unique email), so the committed rows don't affect each other.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class SessionFlowTest {

	private static final String PASSWORD = "correct-password";
	private static final Duration SESSION = Duration.ofHours(8);

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private RefreshTokenRepository refreshTokenRepository;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	// --- The full journey --------------------------------------------------------

	@Test
	void fullSessionJourney() throws Exception {
		User user = saveActiveUser();

		// 1. Login: an access token in the body, a refresh token in the cookie
		MvcResult login = login(user).andExpect(status().isOk()).andReturn();
		callMe(accessToken(login)).andExpect(status().isOk());

		// 2. Refresh: a new access token, and a new refresh token replacing the old one
		MvcResult refreshed = refresh(refreshCookie(login)).andExpect(status().isOk()).andReturn();
		callMe(accessToken(refreshed)).andExpect(status().isOk());

		// 3. Logout: the session ends
		logout(refreshCookie(refreshed)).andExpect(status().isNoContent());
		refresh(refreshCookie(refreshed)).andExpect(status().isUnauthorized());
	}

	// --- Login starts a session ----------------------------------------------------

	@Test
	void loginSetsAProtectedRefreshCookie() throws Exception {
		login(saveActiveUser())
				.andExpect(status().isOk())
				.andExpect(header().string(HttpHeaders.SET_COOKIE, allOf(
						containsString(RefreshTokenCookie.NAME + "="),
						containsString("HttpOnly"),
						containsString("Secure"),
						containsString("SameSite=Strict"),
						containsString("Path=/api/auth"),
						containsString("Max-Age=28"))))   // about 8 hours = 28 800 seconds
				// The refresh token is only in the cookie, never in the body
				.andExpect(jsonPath("$.refreshToken").doesNotExist());
	}

	@Test
	void loginStoresOnlyTheHashOfTheRefreshToken() throws Exception {
		User user = saveActiveUser();
		MvcResult login = login(user).andReturn();
		String rawToken = refreshCookie(login);

		List<RefreshToken> tokens = activeTokens(user);
		assertThat(tokens).hasSize(1);
		RefreshToken stored = tokens.getFirst();
		assertThat(stored.getTokenHash()).hasSize(64).isNotEqualTo(rawToken);
		assertThat(stored.getFamilyId()).isNotNull();

		Instant sessionEnd = Instant.parse(JsonPath.read(body(login), "$.sessionExpiresAt"));
		assertThat(stored.getExpiresAt()).isEqualTo(sessionEnd);
		assertThat(sessionEnd).isCloseTo(Instant.now().plus(SESSION), within(1, ChronoUnit.MINUTES));
	}

	// --- Refresh rotates the token -------------------------------------------------

	@Test
	void refreshRotatesTheTokenWithinTheSameSession() throws Exception {
		User user = saveActiveUser();
		MvcResult login = login(user).andReturn();
		String first = refreshCookie(login);

		MvcResult refreshed = refresh(first).andExpect(status().isOk()).andReturn();
		String second = refreshCookie(refreshed);

		assertThat(second).isNotEqualTo(first);

		// Same session end: rotating never makes a session last longer
		assertThat(JsonPath.<String>read(body(refreshed), "$.sessionExpiresAt"))
				.isEqualTo(JsonPath.<String>read(body(login), "$.sessionExpiresAt"));

		// In the database: the first is used, the second is the only active one, same family
		List<RefreshToken> all = allTokens(user);
		assertThat(all).hasSize(2);
		RefreshToken used = all.stream().filter(t -> t.getUsedAt() != null).findFirst().orElseThrow();
		RefreshToken current = all.stream().filter(t -> t.getUsedAt() == null).findFirst().orElseThrow();
		assertThat(current.getFamilyId()).isEqualTo(used.getFamilyId());
		assertThat(current.getExpiresAt()).isEqualTo(used.getExpiresAt());
		assertThat(current.getRevokedAt()).isNull();
	}

	@Test
	void refreshWithoutCookieIsUnauthenticated() throws Exception {
		refresh(null)
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
	}

	@Test
	void refreshWithUnknownTokenIsUnauthenticated() throws Exception {
		refresh("not-a-real-refresh-token")
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
	}

	// --- Theft detection -----------------------------------------------------------

	@Test
	void reusedTokenEndsEverySessionOfTheUser() throws Exception {
		User user = saveActiveUser();

		String laptopFirst = refreshCookie(login(user).andReturn());
		String laptopSecond = refreshCookie(refresh(laptopFirst).andReturn());
		String phone = refreshCookie(login(user).andReturn());   // a second device
		letTheGracePeriodPass(user);

		// Someone presents the already-used first token: it was copied
		refresh(laptopFirst)
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));

		// Every session of the user is over, on every device, and it was committed
		refresh(laptopSecond).andExpect(status().isUnauthorized());
		refresh(phone).andExpect(status().isUnauthorized());
		assertThat(activeTokens(user)).isEmpty();
	}

	/** Two very fast reloads: the browser never received the cookie of the first one. */
	@Test
	void aDoubleReloadKeepsTheSession() throws Exception {
		User user = saveActiveUser();
		String phone = refreshCookie(login(user).andReturn());
		String first = refreshCookie(login(user).andReturn());

		refresh(first).andExpect(status().isOk());   // this answer is lost
		String second = refreshCookie(refresh(first).andExpect(status().isOk()).andReturn());

		// The session goes on, also later, and the other device didn't notice anything
		letTheGracePeriodPass(user);
		refresh(second).andExpect(status().isOk());
		refresh(phone).andExpect(status().isOk());
	}

	/** A copy used during the grace period isn't refused, but it's found out afterwards. */
	@Test
	void aTheftDuringTheGracePeriodIsDetectedLater() throws Exception {
		User user = saveActiveUser();
		String stolen = refreshCookie(login(user).andReturn());

		String owner = refreshCookie(refresh(stolen).andReturn());
		String thief = refreshCookie(refresh(stolen).andExpect(status().isOk()).andReturn());
		assertThat(allTokens(user)).filteredOn(token -> token.getUsedAt() == null).hasSize(1);

		letTheGracePeriodPass(user);
		refresh(owner).andExpect(status().isUnauthorized());
		refresh(thief).andExpect(status().isUnauthorized());
		assertThat(activeTokens(user)).isEmpty();
	}

	/** Otherwise, a copy could be kept alive by using it every 9 seconds. */
	@Test
	void reusingATokenDoesNotExtendItsGracePeriod() throws Exception {
		User user = saveActiveUser();
		String first = refreshCookie(login(user).andReturn());
		refresh(first).andExpect(status().isOk());
		moveUsesBack(user, 6);
		refresh(first).andExpect(status().isOk());
		moveUsesBack(user, 6);

		refresh(first).andExpect(status().isUnauthorized());   // 12 seconds after its first use
	}

	@Test
	void theGracePeriodDoesNotReopenAnEndedSession() throws Exception {
		User user = saveActiveUser();
		String first = refreshCookie(login(user).andReturn());
		String second = refreshCookie(refresh(first).andReturn());
		logout(second).andExpect(status().isNoContent());

		refresh(first).andExpect(status().isUnauthorized());
	}

	// --- Sessions end --------------------------------------------------------------

	@Test
	void expiredSessionCantBeRefreshed() throws Exception {
		User user = saveActiveUser();
		String token = refreshCookie(login(user).andReturn());

		// Move the session 9 hours into the past
		jdbcTemplate.update("""
				UPDATE refresh_tokens
				SET created_at = now() - interval '9 hours', expires_at = now() - interval '1 hour'
				WHERE user_id = ?""", user.getId());

		refresh(token).andExpect(status().isUnauthorized());
	}

	@Test
	void deactivatedUserCantRefresh() throws Exception {
		User user = saveActiveUser();
		String token = refreshCookie(login(user).andReturn());

		user.setStatus(UserStatus.INACTIVE);
		userRepository.saveAndFlush(user);

		refresh(token).andExpect(status().isUnauthorized());
		assertThat(activeTokens(user)).isEmpty();
	}

	// --- Logout --------------------------------------------------------------------

	@Test
	void logoutClearsTheCookieAndEndsTheWholeSession() throws Exception {
		User user = saveActiveUser();
		String first = refreshCookie(login(user).andReturn());
		String second = refreshCookie(refresh(first).andReturn());

		// Logging out with an older token of the session still ends the whole session
		logout(first)
				.andExpect(status().isNoContent())
				.andExpect(header().string(HttpHeaders.SET_COOKIE, allOf(
						containsString(RefreshTokenCookie.NAME + "="),
						containsString("Max-Age=0"),
						containsString("Path=/api/auth"))));

		refresh(second).andExpect(status().isUnauthorized());
	}

	@Test
	void logoutEndsOnlyThatSession() throws Exception {
		User user = saveActiveUser();
		String laptop = refreshCookie(login(user).andReturn());
		String phone = refreshCookie(login(user).andReturn());

		logout(laptop).andExpect(status().isNoContent());

		refresh(laptop).andExpect(status().isUnauthorized());
		refresh(phone).andExpect(status().isOk());
	}

	@Test
	void logoutWithoutCookieStillSucceeds() throws Exception {
		logout(null)
				.andExpect(status().isNoContent())
				.andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("Max-Age=0")));
	}

	// --- Helpers -------------------------------------------------------------------

	private User saveActiveUser() {
		User user = new User();
		user.setFirstName("Jane");
		user.setLastName("Doe");
		user.setEmail("session-" + UUID.randomUUID() + "@test.local");
		user.setRole(Role.USER);
		user.setStatus(UserStatus.ACTIVE);
		user.setPasswordHash(passwordEncoder.encode(PASSWORD));
		return userRepository.saveAndFlush(user);
	}

	private ResultActions login(User user) throws Exception {
		return mockMvc.perform(post("/api/auth/login")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{ "email": "%s", "password": "%s" }
						""".formatted(user.getEmail(), PASSWORD)));
	}

	private ResultActions refresh(String refreshToken) throws Exception {
		return mockMvc.perform(withCookie(post("/api/auth/refresh"), refreshToken));
	}

	private ResultActions logout(String refreshToken) throws Exception {
		return mockMvc.perform(withCookie(post("/api/auth/logout"), refreshToken));
	}

	private ResultActions callMe(String accessToken) throws Exception {
		return mockMvc.perform(get("/api/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken));
	}

	private void letTheGracePeriodPass(User user) {
		moveUsesBack(user, 11);
	}

	/** As if the tokens of this user had been used that many seconds earlier. */
	private void moveUsesBack(User user, int seconds) {
		jdbcTemplate.update("""
				UPDATE refresh_tokens
				SET created_at = created_at - make_interval(secs => ?), used_at = used_at - make_interval(secs => ?)
				WHERE user_id = ?""", seconds, seconds, user.getId());
	}

	private static MockHttpServletRequestBuilder withCookie(MockHttpServletRequestBuilder request, String token) {
		return token == null ? request : request.cookie(new Cookie(RefreshTokenCookie.NAME, token));
	}

	private static String refreshCookie(MvcResult result) {
		Cookie cookie = result.getResponse().getCookie(RefreshTokenCookie.NAME);
		assertThat(cookie).as("refresh cookie").isNotNull();
		return cookie.getValue();
	}

	private static String accessToken(MvcResult result) throws Exception {
		return JsonPath.read(body(result), "$.accessToken");
	}

	private static String body(MvcResult result) throws Exception {
		return result.getResponse().getContentAsString();
	}

	private List<RefreshToken> activeTokens(User user) {
		return refreshTokenRepository.findByUserIdAndRevokedAtIsNull(user.getId());
	}

	private List<RefreshToken> allTokens(User user) {
		return refreshTokenRepository.findAll().stream()
				.filter(token -> token.getUser().getId().equals(user.getId()))
				.toList();
	}

}
