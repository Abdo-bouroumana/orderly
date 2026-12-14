package net.bouroumana.ordermanagement;

import net.bouroumana.ordermanagement.audit.AuditAction;
import net.bouroumana.ordermanagement.audit.AuditLog;
import net.bouroumana.ordermanagement.audit.AuditTargetType;
import net.bouroumana.ordermanagement.user.User;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** "My orders" (contract, section 4; ORD-01..07). */
class MyOrdersTest extends ApiTestSupport {

	// --- Create ----------------------------------------------------------------

	@Test
	void createsAProductOrder() throws Exception {
		User me = newUser();

		var result = postAs(me, "/api/me/orders", """
				{ "title": "  Office chair ", "type": "PRODUCT", "quantity": 2, "comment": "Mine is broken." }
				""")
				.andExpect(status().isCreated())
				.andExpect(header().string(HttpHeaders.LOCATION, containsString("/api/me/orders/")))
				.andExpect(jsonPath("$.title").value("Office chair"))
				.andExpect(jsonPath("$.status").value("PENDING"))
				.andExpect(jsonPath("$.owner.id").value(me.getId()))
				.andExpect(jsonPath("$.createdBy.id").value(me.getId()))
				.andExpect(jsonPath("$.returnWindowEndsAt").doesNotExist())
				.andExpect(jsonPath("$.allowedActions", contains("EDIT", "CANCEL")));

		assertThat(audit(AuditAction.ORDER_CREATED, AuditTargetType.ORDER, id(result))).hasSize(1);
	}

	@Test
	void createsAServiceWithoutQuantity() throws Exception {
		postAs(newUser(), "/api/me/orders", """
				{ "title": "Printer repair", "type": "SERVICE", "comment": "It jams." }
				""")
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.quantity").doesNotExist());
	}

	@Test
	void quantityMustMatchTheType() throws Exception {
		User me = newUser();

		postAs(me, "/api/me/orders", """
				{ "title": "Chair", "type": "PRODUCT", "comment": "Needed." }
				""")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors[0].field").value("quantity"))
				.andExpect(jsonPath("$.errors[0].message").value("Quantity is required for a product."));

		postAs(me, "/api/me/orders", """
				{ "title": "Chair", "type": "PRODUCT", "quantity": 0, "comment": "Needed." }
				""")
				.andExpect(jsonPath("$.errors[0].message").value("Quantity must be at least 1."));

		postAs(me, "/api/me/orders", """
				{ "title": "Repair", "type": "SERVICE", "quantity": 3, "comment": "Needed." }
				""")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors[0].message").value("A service has no quantity."));
	}

	@Test
	void titleAndCommentAreRequired() throws Exception {
		postAs(newUser(), "/api/me/orders", """
				{ "title": "   ", "type": "SERVICE" }
				""")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
				.andExpect(jsonPath("$.errors", hasSize(2)));
	}

	@Test
	void theFounderNeverHasOrders() throws Exception {
		postAs(founder(), "/api/me/orders", """
				{ "title": "Chair", "type": "PRODUCT", "quantity": 1, "comment": "Needed." }
				""")
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.code").value("FOUNDER_HAS_NO_ORDERS"));
	}

	// --- List ------------------------------------------------------------------

	@Test
	void listsOnlyMyOrdersNewestFirst() throws Exception {
		User me = newUser();
		product(me, "First");
		product(me, "Second");
		product(newUser(), "Someone else's");

		getAs(me, "/api/me/orders")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.totalElements").value(2))
				.andExpect(jsonPath("$.size").value(20))
				.andExpect(jsonPath("$.content[*].title", contains("Second", "First")))
				.andExpect(jsonPath("$.content[0].owner.firstName").value("Jane"))
				.andExpect(jsonPath("$.content[0].hasPendingReturn").value(false));
	}

	@Test
	void filtersByTitleTypeAndStatus() throws Exception {
		User me = newUser();
		product(me, "Blue OFFICE chair");
		product(me, "Desk lamp");
		service(me);

		getAs(me, "/api/me/orders?title=office").andExpect(jsonPath("$.totalElements").value(1));
		getAs(me, "/api/me/orders?type=SERVICE").andExpect(jsonPath("$.totalElements").value(1));
		getAs(me, "/api/me/orders?status=PENDING").andExpect(jsonPath("$.totalElements").value(3));
		getAs(me, "/api/me/orders?status=CANCELLED").andExpect(jsonPath("$.totalElements").value(0));
	}

	@Test
	void wildcardsInATextFilterAreSearchedLiterally() throws Exception {
		User me = newUser();
		product(me, "Paper 50% recycled");
		product(me, "Paper");

		// MockMvc encodes the URL itself: "%" is sent as "%25" and the server receives "%".
		// Not escaped, "%" would be a wildcard and match both orders.
		getAs(me, "/api/me/orders?title=%").andExpect(jsonPath("$.totalElements").value(1));
	}

	@Test
	void pageSizeIsCappedAt100() throws Exception {
		getAs(newUser(), "/api/me/orders?size=500")
				.andExpect(jsonPath("$.size").value(100));
	}

	@Test
	void sortingByAHiddenFieldIsRefused() throws Exception {
		getAs(newUser(), "/api/me/orders?sort=user.passwordHash")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
	}

	@Test
	void anUnknownStatusIsABadRequest() throws Exception {
		getAs(newUser(), "/api/me/orders?status=LOST")
				.andExpect(status().isBadRequest());
	}

	// --- Details ---------------------------------------------------------------

	@Test
	void someoneElsesOrderIsNotFound() throws Exception {
		long theirs = product(newUser());

		getAs(newUser(), "/api/me/orders/" + theirs)
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("NOT_FOUND"));
	}

	@Test
	void theOwnerDoesNotSeeTheHistory() throws Exception {
		User me = newUser();
		long id = product(me);

		getAs(me, "/api/me/orders/" + id)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.history").isEmpty())
				.andExpect(jsonPath("$.returnRequests").isEmpty());
	}

	// --- Edit ------------------------------------------------------------------

	@Test
	void editsAPendingOrderAndAuditsTheChanges() throws Exception {
		User me = newUser();
		long id = product(me);

		putAs(me, "/api/me/orders/" + id, """
				{ "title": "Office chair", "quantity": 1, "comment": "Only one is broken." }
				""")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.quantity").value(1));

		AuditLog edit = audit(AuditAction.ORDER_EDITED, AuditTargetType.ORDER, id).getFirst();
		assertThat(edit.getDetails()).containsKeys("quantity", "comment").doesNotContainKey("title");
		assertThat(edit.getDetails().get("quantity")).isEqualTo(Map.of("from", 2, "to", 1));
	}

	@Test
	void aConfirmedOrderCantBeEdited() throws Exception {
		User me = newUser();
		long id = confirmed(me);

		putAs(me, "/api/me/orders/" + id, """
				{ "title": "Chair", "quantity": 1, "comment": "Changed my mind." }
				""")
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("ORDER_NOT_EDITABLE"));
	}

	@Test
	void editingAServiceCantAddAQuantity() throws Exception {
		User me = newUser();
		long id = service(me);

		putAs(me, "/api/me/orders/" + id, """
				{ "title": "Printer repair", "quantity": 2, "comment": "It jams." }
				""")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors[0].field").value("quantity"));
	}

	// --- Cancel ----------------------------------------------------------------

	@Test
	void cancelsWithoutAReason() throws Exception {
		User me = newUser();
		long id = product(me);

		postAs(me, "/api/me/orders/" + id + "/cancel", null)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("CANCELLED"))
				.andExpect(jsonPath("$.cancelledBy.id").value(me.getId()))
				.andExpect(jsonPath("$.cancelReason").doesNotExist())
				.andExpect(jsonPath("$.allowedActions").isEmpty());
	}

	@Test
	void cancelsAConfirmedOrderWithAReason() throws Exception {
		User me = newUser();
		long id = confirmed(me);

		postAs(me, "/api/me/orders/" + id + "/cancel", """
				{ "reason": "Not needed any more." }
				""")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.cancelReason").value("Not needed any more."));
	}

	@Test
	void aDeliveredOrderCantBeCancelled() throws Exception {
		User me = newUser();
		long id = delivered(me);

		postAs(me, "/api/me/orders/" + id + "/cancel", null)
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("INVALID_STATUS_TRANSITION"));
	}
}
