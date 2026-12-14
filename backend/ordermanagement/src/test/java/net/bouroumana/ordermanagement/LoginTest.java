package net.bouroumana.ordermanagement;

import com.jayway.jsonpath.JsonPath;
import net.bouroumana.ordermanagement.audit.AuditAction;
import net.bouroumana.ordermanagement.audit.AuditLog;
import net.bouroumana.ordermanagement.audit.AuditLogRepository;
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
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * POST /api/auth/login against the real application and database.
 * @Transactional: users and audit entries created by each test are rolled back afterwards.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Transactional
class LoginTest {

	private static final String PASSWORD = "correct-password";

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private AuditLogRepository auditLogRepository;

	@Autowired
	private PasswordEncoder passwordEncoder;

	// --- Success ---------------------------------------------------------------

	@Test
	void correctCredentialsGiveATokenThatWorks() throws Exception {
		User user = saveUser("jane.doe@test.local", UserStatus.ACTIVE, PASSWORD);

		String body = login("jane.doe@test.local", PASSWORD)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.accessToken").isNotEmpty())
				.andExpect(jsonPath("$.accessTokenExpiresAt").exists())
				.andExpect(jsonPath("$.user.id").value(user.getId()))
				.andExpect(jsonPath("$.user.email").value("jane.doe@test.local"))
				.andExpect(jsonPath("$.user.lastLoginAt").exists())
				.andExpect(jsonPath("$.user.passwordHash").doesNotExist())
				.andReturn().getResponse().getContentAsString();

		// The full round trip: the token from login opens a protected endpoint
		String accessToken = JsonPath.read(body, "$.accessToken");
		mockMvc.perform(get("/api/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.id").value(user.getId()));

		assertThat(user.getLastLoginAt()).isNotNull();
		AuditLog entry = singleEntry(AuditAction.LOGIN_SUCCESS, user);
		assertThat(entry.getActor().getId()).isEqualTo(user.getId());
		assertThat(entry.getTargetId()).isEqualTo(user.getId());
		assertThat(entry.getIpAddress()).isNotBlank();
	}

	@Test
	void emailIsNormalised() throws Exception {
		saveUser("jane.doe@test.local", UserStatus.ACTIVE, PASSWORD);

		login("  Jane.DOE@Test.local ", PASSWORD)
				.andExpect(status().isOk());
	}

	// --- Wrong credentials: always the same answer ---------------------------

	@Test
	void wrongPasswordIsRefused() throws Exception {
		User user = saveUser("jane.doe@test.local", UserStatus.ACTIVE, PASSWORD);

		login("jane.doe@test.local", "wrong-password")
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));

		AuditLog entry = singleEntry(AuditAction.LOGIN_FAILED, user);
		assertThat(entry.getActor().getId()).isEqualTo(user.getId());
		assertThat(entry.getDetails()).containsEntry("reason", "WRONG_PASSWORD");
		assertThat(user.getLastLoginAt()).isNull();
	}

	@Test
	void unknownEmailLooksExactlyLikeAWrongPassword() throws Exception {
		saveUser("jane.doe@test.local", UserStatus.ACTIVE, PASSWORD);

		String wrongPassword = login("jane.doe@test.local", "wrong-password")
				.andReturn().getResponse().getContentAsString();
		String unknownEmail = login("nobody@test.local", "wrong-password")
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"))
				.andReturn().getResponse().getContentAsString();

		// Same code, title and detail: the response can't tell the two cases apart
		assertThat(JsonPath.<String>read(unknownEmail, "$.detail"))
				.isEqualTo(JsonPath.<String>read(wrongPassword, "$.detail"));
		assertThat(JsonPath.<String>read(unknownEmail, "$.title"))
				.isEqualTo(JsonPath.<String>read(wrongPassword, "$.title"));

		// ...but the audit log knows the real reason
		AuditLog entry = entries(AuditAction.LOGIN_FAILED).stream()
				.filter(e -> e.getActor() == null && e.getDetails() != null
						&& "nobody@test.local".equals(e.getDetails().get("email")))
				.findFirst().orElseThrow();
		assertThat(entry.getDetails())
				.containsEntry("reason", "UNKNOWN_EMAIL")
				.containsEntry("email", "nobody@test.local");
	}

	@Test
	void invitedUserWithoutPasswordIsRefused() throws Exception {
		saveUser("invited@test.local", UserStatus.INVITED, null);

		login("invited@test.local", "any-password")
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));
	}

	@Test
	void deletedUserIsInvisible() throws Exception {
		User user = saveUser("deleted@test.local", UserStatus.ACTIVE, PASSWORD);
		user.setDeletedAt(Instant.now());
		userRepository.saveAndFlush(user);

		login("deleted@test.local", PASSWORD)
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));
	}

	// --- Inactive accounts: revealed only to someone who knows the password --

	@Test
	void inactiveUserWithCorrectPasswordIsToldTheAccountIsNotActive() throws Exception {
		User user = saveUser("inactive@test.local", UserStatus.INACTIVE, PASSWORD);

		login("inactive@test.local", PASSWORD)
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("ACCOUNT_NOT_ACTIVE"));

		assertThat(singleEntry(AuditAction.LOGIN_FAILED, user).getDetails())
				.containsEntry("reason", "ACCOUNT_NOT_ACTIVE");
	}

	@Test
	void inactiveUserWithWrongPasswordGetsTheUsualAnswer() throws Exception {
		saveUser("inactive@test.local", UserStatus.INACTIVE, PASSWORD);

		login("inactive@test.local", "wrong-password")
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));
	}

	// --- Invalid input ---------------------------------------------------------

	@Test
	void missingFieldsAreInvalid() throws Exception {
		mockMvc.perform(post("/api/auth/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{ "email": "", "password": " " }
								"""))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
				.andExpect(jsonPath("$.errors.length()").value(2));
	}

	// --- AUD-03: the password never reaches the audit log ----------------------

	@Test
	void typedPasswordIsNeverAudited() throws Exception {
		saveUser("jane.doe@test.local", UserStatus.ACTIVE, PASSWORD);
		String typed = "almost-correct-password";

		login("jane.doe@test.local", typed);
		login("nobody@test.local", typed);
		login("jane.doe@test.local", PASSWORD);

		assertThat(auditLogRepository.findAll())
				.isNotEmpty()
				.allSatisfy(entry -> {
					String details = String.valueOf(entry.getDetails());
					assertThat(details).doesNotContain(typed).doesNotContain(PASSWORD);
				});
	}

	private ResultActions login(String email, String password) throws Exception {
		return mockMvc.perform(post("/api/auth/login")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{ "email": "%s", "password": "%s" }
						""".formatted(email, password)));
	}

	private User saveUser(String email, UserStatus status, String rawPassword) {
		User user = new User();
		user.setFirstName("Jane");
		user.setLastName("Doe");
		user.setEmail(email);
		user.setRole(Role.USER);
		user.setStatus(status);
		user.setPasswordHash(rawPassword == null ? null : passwordEncoder.encode(rawPassword));
		return userRepository.saveAndFlush(user);
	}

	private List<AuditLog> entries(AuditAction action) {
		return auditLogRepository.findAll().stream()
				.filter(entry -> entry.getAction().equals(action.name()))
				.toList();
	}

	/**
	 * The one entry of this action about this user. Filtering by user matters: other test
	 * classes (SessionFlowTest) commit their audit entries to the same test database.
	 */
	private AuditLog singleEntry(AuditAction action, User user) {
		List<AuditLog> entries = entries(action).stream()
				.filter(entry -> user.getId().equals(entry.getTargetId()))
				.toList();
		assertThat(entries).hasSize(1);
		return entries.getFirst();
	}

}
