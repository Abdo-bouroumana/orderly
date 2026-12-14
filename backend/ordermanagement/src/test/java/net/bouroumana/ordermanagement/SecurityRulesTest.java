package net.bouroumana.ordermanagement;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;


@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class SecurityRulesTest {

	@Autowired
	private MockMvc mockMvc;


	@Test
	void anonymousCantReachApi() throws Exception {
		mockMvc.perform(get("/api/me"))
				.andExpect(status().isUnauthorized())
				.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
	}

	@Test
	@WithMockUser(roles = "USER")
	void userReachesApi() throws Exception {
		// No endpoint here yet: a 404 proves security let the request through.
		// (Not /api/me: it needs a real AuthenticatedUser, see JwtAuthenticationTest.)
		mockMvc.perform(get("/api/orders"))
				.andExpect(status().isNotFound());
	}


	@Test
	void anonymousCantReachAdmin() throws Exception {
		mockMvc.perform(get("/api/admin/users"))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
	}

	@Test
	@WithMockUser(roles = "USER")
	void userCantReachAdmin() throws Exception {
		mockMvc.perform(get("/api/admin/users"))
				.andExpect(status().isForbidden())
				.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
	}

	@Test
	@WithMockUser(roles = "ADMIN")
	void adminReachesAdmin() throws Exception {
		// A URL with no endpoint: 404 proves security let the request through.
		// (Real admin endpoints need a real AuthenticatedUser, see JwtAuthenticationTest.)
		mockMvc.perform(get("/api/admin/not-an-endpoint"))
				.andExpect(status().isNotFound());
	}

	// --- Public URLs -------------------------------------------------------

	@Test
	void anonymousReachesAuth() throws Exception {
		mockMvc.perform(get("/api/auth/anything"))
				.andExpect(status().isNotFound());
	}

	@Test
	void anonymousReachesApiDocs() throws Exception {
		mockMvc.perform(get("/v3/api-docs"))
				.andExpect(status().isOk());
	}

	@Test
	void anonymousReachesHealthCheck() throws Exception {
		mockMvc.perform(get("/actuator/health"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("UP"));
	}


	@Test
	void anonymousCantReachUnknownUrl() throws Exception {
		mockMvc.perform(get("/not-an-api"))
				.andExpect(status().isUnauthorized());
	}

	@Test
	@WithMockUser(roles = "ADMIN")
	void evenAdminCantReachUnknownUrl() throws Exception {
		mockMvc.perform(get("/not-an-api"))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
	}

}
