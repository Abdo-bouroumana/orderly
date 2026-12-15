package net.bouroumana.ordermanagement;

import com.jayway.jsonpath.JsonPath;
import net.bouroumana.ordermanagement.audit.AuditAction;
import net.bouroumana.ordermanagement.audit.AuditLog;
import net.bouroumana.ordermanagement.audit.AuditLogRepository;
import net.bouroumana.ordermanagement.audit.AuditTargetType;
import net.bouroumana.ordermanagement.auth.JwtService;
import net.bouroumana.ordermanagement.notification.NotificationRepository;
import net.bouroumana.ordermanagement.user.Role;
import net.bouroumana.ordermanagement.user.User;
import net.bouroumana.ordermanagement.user.UserRepository;
import net.bouroumana.ordermanagement.user.UserStatus;
import org.junit.jupiter.api.AfterEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/**
 * Shared setup for the feature tests: the real application, a real database, real tokens.
 * Each test runs in a transaction that is rolled back, and gets its own users (unique emails).
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Transactional
abstract class ApiTestSupport {

	protected static final String PASSWORD = "correct-password";

	/** Hashed once with a low cost: BCrypt checks any cost, and tests stay fast. */
	private static final String PASSWORD_HASH = new BCryptPasswordEncoder(4).encode(PASSWORD);

	@Autowired
	protected MockMvc mockMvc;

	@Autowired
	protected UserRepository userRepository;

	@Autowired
	protected AuditLogRepository auditLogRepository;

	@Autowired
	protected NotificationRepository notificationRepository;

	@Autowired
	protected MutableClock clock;

	@Autowired
	protected RecordingEmailSender emails;

	@Autowired
	private JwtService jwtService;

	@AfterEach
	void resetClock() {
		clock.reset();
	}

	// --- People ------------------------------------------------------------------

	protected User founder() {
		return userRepository.findById(User.FOUNDER_ID).orElseThrow();
	}

	protected User newUser() {
		return saveUser(Role.USER, UserStatus.ACTIVE);
	}

	protected User newAdmin() {
		return saveUser(Role.ADMIN, UserStatus.ACTIVE);
	}

	protected User saveUser(Role role, UserStatus status) {
		User user = new User();
		user.setFirstName("Jane");
		user.setLastName("Doe-" + UUID.randomUUID().toString().substring(0, 8));
		user.setEmail("user-" + UUID.randomUUID() + "@test.local");
		user.setRole(role);
		user.setStatus(status);
		user.setPasswordHash(status == UserStatus.INVITED ? null : PASSWORD_HASH);
		return userRepository.saveAndFlush(user);
	}

	// --- Requests as someone -----------------------------------------------------

	protected ResultActions getAs(User user, String url) throws Exception {
		return mockMvc.perform(as(user, get(url)));
	}

	protected ResultActions postAs(User user, String url, String json) throws Exception {
		return mockMvc.perform(withJson(as(user, post(url)), json));
	}

	protected ResultActions putAs(User user, String url, String json) throws Exception {
		return mockMvc.perform(withJson(as(user, put(url)), json));
	}

	protected ResultActions deleteAs(User user, String url) throws Exception {
		return mockMvc.perform(as(user, delete(url)));
	}

	/** A visitor who isn't logged in (password links, forgot password, login). */
	protected ResultActions postAnonymous(String url, String json) throws Exception {
		return mockMvc.perform(withJson(post(url), json));
	}

	/** A real login: returns the response, with the access token in the body and the refresh cookie. */
	protected ResultActions login(String email, String password) throws Exception {
		return postAnonymous("/api/auth/login", """
				{ "email": "%s", "password": "%s" }
				""".formatted(email, password));
	}

	private MockHttpServletRequestBuilder as(User user, MockHttpServletRequestBuilder request) {
		return request.header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtService.createAccessToken(user).value());
	}

	private static MockHttpServletRequestBuilder withJson(MockHttpServletRequestBuilder request, String json) {
		return json == null ? request : request.contentType(MediaType.APPLICATION_JSON).content(json);
	}

	// --- Orders in a given state -------------------------------------------------

	protected long product(User owner, String title) throws Exception {
		return id(postAs(owner, "/api/me/orders", """
				{ "title": "%s", "type": "PRODUCT", "quantity": 2, "comment": "Needed for work." }
				""".formatted(title)));
	}

	protected long product(User owner) throws Exception {
		return product(owner, "Office chair");
	}

	protected long service(User owner) throws Exception {
		return id(postAs(owner, "/api/me/orders", """
				{ "title": "Printer repair", "type": "SERVICE", "comment": "It jams every day." }
				"""));
	}

	protected long confirmed(User owner) throws Exception {
		long id = product(owner);
		postAs(founder(), "/api/admin/orders/" + id + "/confirm", null);
		return id;
	}

	protected long delivered(User owner) throws Exception {
		long id = confirmed(owner);
		postAs(founder(), "/api/admin/orders/" + id + "/deliver", null);
		return id;
	}

	protected long pendingReturn(User owner, long orderId) throws Exception {
		return id(postAs(owner, "/api/me/orders/" + orderId + "/return-requests", """
				{ "reason": "It arrived broken." }
				"""));
	}

	// --- Reading results ---------------------------------------------------------

	protected static long id(ResultActions result) throws Exception {
		return ((Number) JsonPath.read(body(result), "$.id")).longValue();
	}

	protected static String body(ResultActions result) throws Exception {
		return result.andReturn().getResponse().getContentAsString();
	}

	protected List<AuditLog> audit(AuditAction action, AuditTargetType targetType, long targetId) {
		return auditLogRepository.findByTargetTypeAndTargetIdOrderByCreatedAtAscIdAsc(targetType, targetId).stream()
				.filter(entry -> entry.getAction().equals(action.name()))
				.toList();
	}
}
