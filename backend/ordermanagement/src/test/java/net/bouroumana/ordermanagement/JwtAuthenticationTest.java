package net.bouroumana.ordermanagement;

import net.bouroumana.ordermanagement.auth.JwtService;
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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Goes through the real JwtAuthenticationFilter with real access tokens (no @WithMockUser).
 * @Transactional: the users created by each test are rolled back afterwards.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Transactional
class JwtAuthenticationTest {

	private static final long FOUNDER_ID = 1L;

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private JwtService jwtService;

	@Autowired
	private UserRepository userRepository;

	// --- A valid token identifies the user --------------------------------

	@Test
	void validTokenGivesTheProfile() throws Exception {
		User user = saveActiveUser("jane.doe@test.local");

		mockMvc.perform(get("/api/me").header(HttpHeaders.AUTHORIZATION, bearer(user)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.id").value(user.getId()))
				.andExpect(jsonPath("$.firstName").value("Jane"))
				.andExpect(jsonPath("$.lastName").value("Doe"))
				.andExpect(jsonPath("$.email").value("jane.doe@test.local"))
				.andExpect(jsonPath("$.role").value("USER"))
				.andExpect(jsonPath("$.createdAt").exists())
				// The DTO never exposes the hash or internal fields
				.andExpect(jsonPath("$.passwordHash").doesNotExist())
				.andExpect(jsonPath("$.status").doesNotExist());
	}

	// --- No usable token: the visitor stays anonymous -> 401 ---------------

	@Test
	void noHeaderIsUnauthenticated() throws Exception {
		mockMvc.perform(get("/api/me"))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
	}

	@Test
	void otherAuthorizationSchemeIsIgnored() throws Exception {
		mockMvc.perform(get("/api/me").header(HttpHeaders.AUTHORIZATION, "Basic YWRtaW46YWRtaW4="))
				.andExpect(status().isUnauthorized());
	}

	@Test
	void invalidTokenIsUnauthenticated() throws Exception {
		mockMvc.perform(get("/api/me").header(HttpHeaders.AUTHORIZATION, "Bearer not-a-real-token"))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
	}

	@Test
	void emptyTokenIsUnauthenticated() throws Exception {
		mockMvc.perform(get("/api/me").header(HttpHeaders.AUTHORIZATION, "Bearer "))
				.andExpect(status().isUnauthorized());
	}

	@Test
	void tokenOfUnknownUserIsUnauthenticated() throws Exception {
		// Validly signed, but no such user in the database
		User ghost = new User();
		ghost.setId(999_999L);
		ghost.setRole(Role.USER);

		mockMvc.perform(get("/api/me").header(HttpHeaders.AUTHORIZATION, bearer(ghost)))
				.andExpect(status().isUnauthorized());
	}

	// --- A valid token is not enough: the account must still be active -----

	@Test
	void deactivatedUserIsLockedOutImmediately() throws Exception {
		User user = saveActiveUser("deactivated@test.local");
		String header = bearer(user);   // token created while the user was ACTIVE

		user.setStatus(UserStatus.INACTIVE);
		userRepository.saveAndFlush(user);

		mockMvc.perform(get("/api/me").header(HttpHeaders.AUTHORIZATION, header))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
	}

	@Test
	void deletedUserIsLockedOutImmediately() throws Exception {
		User user = saveActiveUser("deleted@test.local");
		String header = bearer(user);

		user.setDeletedAt(Instant.now());
		userRepository.saveAndFlush(user);

		mockMvc.perform(get("/api/me").header(HttpHeaders.AUTHORIZATION, header))
				.andExpect(status().isUnauthorized());
	}

	// --- Roles come from the database --------------------------------------

	@Test
	void userTokenCantReachAdmin() throws Exception {
		User user = saveActiveUser("user@test.local");

		mockMvc.perform(get("/api/admin/users").header(HttpHeaders.AUTHORIZATION, bearer(user)))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
	}

	@Test
	void adminTokenReachesAdmin() throws Exception {
		User founder = userRepository.findById(FOUNDER_ID).orElseThrow();

		// No admin endpoint yet: 404 means security let the request through
		mockMvc.perform(get("/api/admin/users").header(HttpHeaders.AUTHORIZATION, bearer(founder)))
				.andExpect(status().isNotFound());
	}

	@Test
	void roleChangeTakesEffectImmediately() throws Exception {
		User user = saveActiveUser("promoted@test.local");
		String header = bearer(user);   // the token still says "role": "USER"

		user.setRole(Role.ADMIN);
		userRepository.saveAndFlush(user);

		mockMvc.perform(get("/api/admin/users").header(HttpHeaders.AUTHORIZATION, header))
				.andExpect(status().isNotFound());
	}

	// --- The filter never blocks public URLs -------------------------------

	@Test
	void invalidTokenDoesNotBlockPublicUrls() throws Exception {
		mockMvc.perform(get("/api/auth/anything").header(HttpHeaders.AUTHORIZATION, "Bearer garbage"))
				.andExpect(status().isNotFound());
	}

	private String bearer(User user) {
		return "Bearer " + jwtService.createAccessToken(user).value();
	}

	private User saveActiveUser(String email) {
		User user = new User();
		user.setFirstName("Jane");
		user.setLastName("Doe");
		user.setEmail(email);
		user.setRole(Role.USER);
		user.setStatus(UserStatus.ACTIVE);
		user.setPasswordHash("not-a-real-hash");   // an ACTIVE user must have one (ck_users_password_unless_invited)
		return userRepository.saveAndFlush(user);
	}

}
