package net.bouroumana.ordermanagement.common.error;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Checks that every kind of error ends up in the format of the API contract.
 * Uses a controller of its own that fails on purpose. Security filters are off:
 * they are not what this test is about.
 */
@WebMvcTest
@AutoConfigureMockMvc(addFilters = false)
@Import(ErrorHandlingTest.TestController.class)
class ErrorHandlingTest {

	@Autowired
	private MockMvc mockMvc;

	@Test
	void businessExceptionGivesItsCodeAndDetail() throws Exception {
		mockMvc.perform(get("/test/business"))
				.andExpect(status().isConflict())
				.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.status").value(409))
				.andExpect(jsonPath("$.code").value("ORDER_NOT_EDITABLE"))
				.andExpect(jsonPath("$.title").value("Order can't be edited"))
				.andExpect(jsonPath("$.detail").value("Only PENDING orders can be edited. This order is CONFIRMED."))
				.andExpect(jsonPath("$.errors").isEmpty());
	}

	@Test
	void businessExceptionWithoutDetailUsesTitle() throws Exception {
		mockMvc.perform(get("/test/business-no-detail"))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("NOT_FOUND"))
				.andExpect(jsonPath("$.detail").value("Not found"));
	}

	@Test
	void invalidFieldsAreListed() throws Exception {
		mockMvc.perform(post("/test/validation")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{ "title": "  ", "quantity": 0 }
								"""))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
				.andExpect(jsonPath("$.detail").value("Some fields are invalid."))
				.andExpect(jsonPath("$.errors", hasSize(2)))
				.andExpect(jsonPath("$.errors[*].field", containsInAnyOrder("title", "quantity")))
				.andExpect(jsonPath("$.errors[?(@.field == 'quantity')].message").value("Quantity must be at least 1."));
	}

	@Test
	void unexpectedErrorRevealsNothing() throws Exception {
		mockMvc.perform(get("/test/crash"))
				.andExpect(status().isInternalServerError())
				.andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
				.andExpect(jsonPath("$.detail").value("Something went wrong. Please try again later."))
				.andExpect(content().string(not(containsString("SELECT"))))
				.andExpect(content().string(not(containsString("IllegalStateException"))));
	}

	@Test
	void malformedJsonIsAnInvalidRequest() throws Exception {
		mockMvc.perform(post("/test/validation")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ not json"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("INVALID_REQUEST"))
				.andExpect(jsonPath("$.title").value("Invalid request"))
				.andExpect(jsonPath("$.errors").isEmpty());
	}

	@Test
	void wrongMethodIsAnInvalidRequest() throws Exception {
		mockMvc.perform(post("/test/business"))
				.andExpect(status().isMethodNotAllowed())
				.andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
	}

	@Test
	void unknownUrlIsNotFound() throws Exception {
		mockMvc.perform(get("/test/does-not-exist"))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("NOT_FOUND"))
				.andExpect(jsonPath("$.title").value("Not found"));
	}

	@RestController
	static class TestController {

		@GetMapping("/test/business")
		void business() {
			throw new BusinessException(ErrorCode.ORDER_NOT_EDITABLE,
					"Only PENDING orders can be edited. This order is CONFIRMED.");
		}

		@GetMapping("/test/business-no-detail")
		void businessNoDetail() {
			throw new BusinessException(ErrorCode.NOT_FOUND);
		}

		@PostMapping("/test/validation")
		void validation(@Valid @RequestBody TestBody body) {
		}

		@GetMapping("/test/crash")
		void crash() {
			throw new IllegalStateException("SELECT * FROM users WHERE id = 1");
		}
	}

	record TestBody(
			@NotBlank(message = "Title is required.") String title,
			@NotNull @Min(value = 1, message = "Quantity must be at least 1.") Integer quantity) {
	}

}
