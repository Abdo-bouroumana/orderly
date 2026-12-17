package net.bouroumana.ordermanagement;

import net.bouroumana.ordermanagement.user.User;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Return requests (contract, sections 4, 5, 8; RET-01..08, R1..R4). */
class ReturnRequestsTest extends ApiTestSupport {

	// --- Requesting ------------------------------------------------------------

	@Test
	void requestsAReturnForADeliveredProduct() throws Exception {
		User me = newUser();
		long order = delivered(me);

		postAs(me, "/api/me/orders/" + order + "/return-requests", """
				{ "reason": "One wheel is broken." }
				""")
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.status").value("PENDING"))
				.andExpect(jsonPath("$.order.id").value(order))
				.andExpect(jsonPath("$.order.owner.id").value(me.getId()))
				.andExpect(jsonPath("$.allowedActions", contains("WITHDRAW")));

		// The order now shows the pending return, and can't get a second one
		getAs(me, "/api/me/orders")
				.andExpect(jsonPath("$.content[0].hasPendingReturn").value(true))
				.andExpect(jsonPath("$.content[0].allowedActions").isEmpty());
		getAs(me, "/api/me/orders/" + order)
				.andExpect(jsonPath("$.status").value("DELIVERED"))
				.andExpect(jsonPath("$.returnRequests[0].status").value("PENDING"));
	}

	@Test
	void onlyOnePendingRequestPerOrder() throws Exception {
		User me = newUser();
		long order = delivered(me);
		pendingReturn(me, order);

		postAs(me, "/api/me/orders/" + order + "/return-requests", """
				{ "reason": "Again." }
				""")
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("RETURN_ALREADY_PENDING"));
	}

	@Test
	void onlyDeliveredProductsCanBeReturned() throws Exception {
		User me = newUser();
		long pending = product(me);
		long deliveredService = service(me);
		postAs(founder(), "/api/admin/orders/" + deliveredService + "/confirm", null);
		postAs(founder(), "/api/admin/orders/" + deliveredService + "/deliver", null);

		postAs(me, "/api/me/orders/" + pending + "/return-requests", "{ \"reason\": \"x\" }")
				.andExpect(jsonPath("$.code").value("RETURN_NOT_ALLOWED"));
		postAs(me, "/api/me/orders/" + deliveredService + "/return-requests", "{ \"reason\": \"x\" }")
				.andExpect(jsonPath("$.code").value("RETURN_NOT_ALLOWED"));
	}

	@Test
	void theWindowClosesSevenDaysAfterDelivery() throws Exception {
		User me = newUser();
		long order = delivered(me);

		clock.advance(Duration.ofDays(6));
		getAs(me, "/api/me/orders/" + order).andExpect(jsonPath("$.allowedActions", contains("REQUEST_RETURN")));

		clock.advance(Duration.ofDays(2));   // 8 days after delivery
		postAs(me, "/api/me/orders/" + order + "/return-requests", "{ \"reason\": \"Too late?\" }")
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("RETURN_WINDOW_CLOSED"));
	}

	@Test
	void anExplanationIsRequired() throws Exception {
		User me = newUser();
		long order = delivered(me);

		postAs(me, "/api/me/orders/" + order + "/return-requests", "{ \"reason\": \"  \" }")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors[0].field").value("reason"));
	}

	@Test
	void someoneElsesOrderCantBeReturned() throws Exception {
		long theirs = delivered(newUser());

		postAs(newUser(), "/api/me/orders/" + theirs + "/return-requests", "{ \"reason\": \"x\" }")
				.andExpect(status().isNotFound());
	}

	// --- Withdrawing -----------------------------------------------------------

	@Test
	void theOwnerWithdrawsAPendingRequest() throws Exception {
		User me = newUser();
		long request = pendingReturn(me, delivered(me));

		postAs(me, "/api/me/return-requests/" + request + "/withdraw", null)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("WITHDRAWN"))
				.andExpect(jsonPath("$.decidedBy").doesNotExist());

		postAs(me, "/api/me/return-requests/" + request + "/withdraw", null)
				.andExpect(status().isConflict());
		postAs(newUser(), "/api/me/return-requests/" + request + "/withdraw", null)
				.andExpect(status().isNotFound());
	}

	@Test
	void listsOnlyMyRequests() throws Exception {
		User me = newUser();
		pendingReturn(me, delivered(me));
		User other = newUser();
		pendingReturn(other, delivered(other));

		getAs(me, "/api/me/return-requests")
				.andExpect(jsonPath("$.totalElements").value(1))
				.andExpect(jsonPath("$.content[0].order.owner.id").value(me.getId()));
	}

	// --- Admin decisions -------------------------------------------------------

	@Test
	void anAdminAcceptsWithAnOptionalComment() throws Exception {
		User me = newUser();
		long request = pendingReturn(me, delivered(me));

		postAs(founder(), "/api/admin/return-requests/" + request + "/accept", null)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("ACCEPTED"))
				.andExpect(jsonPath("$.decidedBy.id").value(User.FOUNDER_ID))
				.andExpect(jsonPath("$.allowedActions").isEmpty());
	}

	@Test
	void aRejectionNeedsAReasonAndThenAllowsANewRequest() throws Exception {
		User me = newUser();
		long order = delivered(me);
		long request = pendingReturn(me, order);

		postAs(founder(), "/api/admin/return-requests/" + request + "/reject", null)
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors[0].field").value("comment"));

		postAs(founder(), "/api/admin/return-requests/" + request + "/reject", """
				{ "comment": "Wheel replaced on site." }
				""")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("REJECTED"))
				.andExpect(jsonPath("$.adminComment").value("Wheel replaced on site."));

		// RET-05: still within 7 days, so a new request is possible
		pendingReturn(me, order);
	}

	/** RET-05: the page, the list and the API itself must all agree. */
	@Test
	void anAcceptedReturnIsTheLastOne() throws Exception {
		User me = newUser();
		long order = delivered(me);
		postAs(founder(), "/api/admin/return-requests/" + pendingReturn(me, order) + "/accept", null);

		getAs(me, "/api/me/orders/" + order).andExpect(jsonPath("$.allowedActions").isEmpty());
		getAs(me, "/api/me/orders").andExpect(jsonPath("$.content[0].allowedActions").isEmpty());
		postAs(me, "/api/me/orders/" + order + "/return-requests", "{ \"reason\": \"The other one too.\" }")
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("RETURN_ALREADY_ACCEPTED"));
	}

	@Test
	void anAdminCantDecideOnTheirOwnReturn() throws Exception {
		User admin = newAdmin();
		long request = pendingReturn(admin, delivered(admin));

		postAs(admin, "/api/admin/return-requests/" + request + "/accept", null)
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.code").value("OWN_ORDER"));
		getAs(admin, "/api/admin/return-requests/" + request)
				.andExpect(jsonPath("$.allowedActions").isEmpty());
	}

	@Test
	void adminsFilterByStatusAndName() throws Exception {
		User me = newUser();
		pendingReturn(me, delivered(me));

		getAs(founder(), "/api/admin/return-requests?status=PENDING&lastName=" + me.getLastName())
				.andExpect(jsonPath("$.totalElements").value(1))
				.andExpect(jsonPath("$.content[0].allowedActions", contains("ACCEPT", "REJECT")));
		getAs(founder(), "/api/admin/return-requests?status=ACCEPTED&lastName=" + me.getLastName())
				.andExpect(jsonPath("$.totalElements").value(0));
	}

	// --- Refusals and filters found missing by the coverage report (Phase 6) ------

	@Test
	void aDecisionIsFinal() throws Exception {
		User me = newUser();
		long request = pendingReturn(me, delivered(me));
		postAs(founder(), "/api/admin/return-requests/" + request + "/accept", "{ \"comment\": \"Sorry!\" }")
				.andExpect(jsonPath("$.adminComment").value("Sorry!"));

		postAs(founder(), "/api/admin/return-requests/" + request + "/reject", "{ \"comment\": \"No.\" }")
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("INVALID_STATUS_TRANSITION"));
	}

	@Test
	void anUnknownRequestIsNotFound() throws Exception {
		getAs(founder(), "/api/admin/return-requests/999999").andExpect(status().isNotFound());
	}

	@Test
	void theOrderDetailsShowItsReturnsToAdmins() throws Exception {
		User me = newUser();
		long order = delivered(me);
		pendingReturn(me, order);

		getAs(founder(), "/api/admin/orders/" + order)
				.andExpect(jsonPath("$.returnRequests[0].allowedActions", contains("ACCEPT", "REJECT")));
		getAs(founder(), "/api/admin/dashboard")
				.andExpect(jsonPath("$.recentReturnRequests[0].order.id").value(order));
	}

	@Test
	void filtersByFirstNameStatusAndDates() throws Exception {
		User me = newUser();
		pendingReturn(me, delivered(me));
		String mine = "/api/admin/return-requests?lastName=" + me.getLastName();

		getAs(founder(), mine + "&firstName=JANE").andExpect(jsonPath("$.totalElements").value(1));
		getAs(founder(), mine + "&from=2020-01-01T00:00:00Z&to=2100-01-01T00:00:00Z")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.totalElements").value(1));
		getAs(founder(), mine + "&from=2100-01-01T00:00:00Z").andExpect(jsonPath("$.totalElements").value(0));
		getAs(founder(), mine + "&to=2020-01-01T00:00:00Z").andExpect(jsonPath("$.totalElements").value(0));
		getAs(founder(), mine + "&from=yesterday").andExpect(status().isBadRequest());

		getAs(me, "/api/me/return-requests?status=PENDING").andExpect(jsonPath("$.totalElements").value(1));
		getAs(me, "/api/me/return-requests?status=ACCEPTED").andExpect(jsonPath("$.totalElements").value(0));
	}
}
