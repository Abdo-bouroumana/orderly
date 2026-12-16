package net.bouroumana.ordermanagement;

import com.jayway.jsonpath.JsonPath;
import net.bouroumana.ordermanagement.audit.AuditAction;
import net.bouroumana.ordermanagement.audit.AuditTargetType;
import net.bouroumana.ordermanagement.user.Role;
import net.bouroumana.ordermanagement.user.User;
import net.bouroumana.ordermanagement.user.UserStatus;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Order management by admins (contract, section 7; ORD-04, ORD-08..12, O3/O4, four-eyes). */
class AdminOrdersTest extends ApiTestSupport {

	// --- List ------------------------------------------------------------------

	@Test
	void listsEveryonesOrdersWithFilters() throws Exception {
		User alice = newUser();
		User bob = newUser();
		product(alice, "Alice's chair");
		product(bob, "Bob's chair");

		getAs(founder(), "/api/admin/orders?userId=" + bob.getId())
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.totalElements").value(1))
				.andExpect(jsonPath("$.content[0].owner.id").value(bob.getId()))
				.andExpect(jsonPath("$.content[0].allowedActions", contains("EDIT", "CANCEL", "CONFIRM")));

		getAs(founder(), "/api/admin/orders?lastName=" + alice.getLastName().toUpperCase())
				.andExpect(jsonPath("$.totalElements").value(1));
	}

	@Test
	void aUserCantUseTheAdminEndpoints() throws Exception {
		getAs(newUser(), "/api/admin/orders")
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
	}

	// --- Status changes --------------------------------------------------------

	@Test
	void confirmsThenDelivers() throws Exception {
		long id = product(newUser());

		postAs(founder(), "/api/admin/orders/" + id + "/confirm", null)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("CONFIRMED"))
				.andExpect(jsonPath("$.allowedActions", contains("CANCEL", "DELIVER")));

		var delivered = postAs(founder(), "/api/admin/orders/" + id + "/deliver", null)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("DELIVERED"));

		Instant deliveredAt = Instant.parse(JsonPath.read(body(delivered), "$.deliveredAt"));
		Instant windowEnd = Instant.parse(JsonPath.read(body(delivered), "$.returnWindowEndsAt"));
		assertThat(windowEnd).isEqualTo(deliveredAt.plus(Duration.ofDays(7)));

		assertThat(audit(AuditAction.ORDER_STATUS_CHANGED, AuditTargetType.ORDER, id)).hasSize(2);
	}

	@Test
	void stepsCantBeSkippedOrRepeated() throws Exception {
		long id = product(newUser());

		postAs(founder(), "/api/admin/orders/" + id + "/deliver", null)
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("INVALID_STATUS_TRANSITION"));

		postAs(founder(), "/api/admin/orders/" + id + "/confirm", null).andExpect(status().isOk());
		postAs(founder(), "/api/admin/orders/" + id + "/confirm", null).andExpect(status().isConflict());
	}

	@Test
	void historyShowsEveryStepWithWhoDidIt() throws Exception {
		long id = confirmed(newUser());

		getAs(founder(), "/api/admin/orders/" + id)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.history[*].action", contains("ORDER_CREATED", "ORDER_STATUS_CHANGED")))
				.andExpect(jsonPath("$.history[1].by.id").value(User.FOUNDER_ID))
				.andExpect(jsonPath("$.history[1].details.from").value("PENDING"))
				.andExpect(jsonPath("$.history[1].details.to").value("CONFIRMED"));
	}

	// --- Four-eyes -------------------------------------------------------------

	@Test
	void anAdminCantHandleTheirOwnOrder() throws Exception {
		User admin = newAdmin();
		long own = product(admin);

		getAs(admin, "/api/admin/orders/" + own)
				.andExpect(jsonPath("$.allowedActions").isEmpty());
		postAs(admin, "/api/admin/orders/" + own + "/confirm", null)
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.code").value("OWN_ORDER"));

		// Another admin can
		postAs(founder(), "/api/admin/orders/" + own + "/confirm", null).andExpect(status().isOk());
	}

	// --- Cancel and edit -------------------------------------------------------

	@Test
	void anAdminMustGiveAReasonToCancel() throws Exception {
		long id = product(newUser());

		postAs(founder(), "/api/admin/orders/" + id + "/cancel", null)
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors[0].field").value("reason"));

		postAs(founder(), "/api/admin/orders/" + id + "/cancel", """
				{ "reason": "Out of stock." }
				""")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("CANCELLED"))
				.andExpect(jsonPath("$.cancelledBy.id").value(User.FOUNDER_ID))
				.andExpect(jsonPath("$.cancelReason").value("Out of stock."));
	}

	@Test
	void anAdminEditsSomeoneElsesPendingOrder() throws Exception {
		long id = product(newUser());

		putAs(founder(), "/api/admin/orders/" + id, """
				{ "title": "Ergonomic chair", "quantity": 2, "comment": "Needed for work." }
				""")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.title").value("Ergonomic chair"));

		assertThat(audit(AuditAction.ORDER_EDITED, AuditTargetType.ORDER, id).getFirst().getActor().getId())
				.isEqualTo(User.FOUNDER_ID);
	}

	// --- Create on behalf of a user --------------------------------------------

	@Test
	void createsAnOrderOnBehalfOfAnActiveUser() throws Exception {
		User employee = newUser();

		postAs(founder(), "/api/admin/orders", """
				{ "userId": %d, "title": "Laptop", "type": "PRODUCT", "quantity": 1, "comment": "New hire." }
				""".formatted(employee.getId()))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.owner.id").value(employee.getId()))
				.andExpect(jsonPath("$.createdBy.id").value(User.FOUNDER_ID));
	}

	@Test
	void refusesTheWrongOwners() throws Exception {
		User admin = newAdmin();
		User inactive = saveUser(Role.USER, UserStatus.INACTIVE);
		String body = """
				{ "userId": %d, "title": "Laptop", "type": "PRODUCT", "quantity": 1, "comment": "New hire." }
				""";

		postAs(admin, "/api/admin/orders", body.formatted(User.FOUNDER_ID))
				.andExpect(jsonPath("$.code").value("FOUNDER_HAS_NO_ORDERS"));
		postAs(admin, "/api/admin/orders", body.formatted(admin.getId()))
				.andExpect(jsonPath("$.code").value("OWN_ORDER"));
		postAs(admin, "/api/admin/orders", body.formatted(inactive.getId()))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("USER_NOT_ACTIVE"));
		postAs(admin, "/api/admin/orders", body.formatted(999_999))
				.andExpect(status().isNotFound());
	}

	// --- Refusals and filters found missing by the coverage report (Phase 6) ------

	@Test
	void aConfirmedOrderCantBeEditedNorADeliveredOneCancelled() throws Exception {
		User owner = newUser();
		putAs(founder(), "/api/admin/orders/" + confirmed(owner), """
				{ "title": "Other", "quantity": 1, "comment": "Other." }
				""")
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("ORDER_NOT_EDITABLE"));
		postAs(founder(), "/api/admin/orders/" + delivered(owner) + "/cancel", "{ \"reason\": \"Too late.\" }")
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("INVALID_STATUS_TRANSITION"));
	}

	@Test
	void aReasonMadeOfSpacesIsNoReason() throws Exception {
		postAs(founder(), "/api/admin/orders/" + product(newUser()) + "/cancel", "{ \"reason\": \"   \" }")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors[0].field").value("reason"));
	}

	@Test
	void unknownOrdersAndDeletedUsersAreNotFound() throws Exception {
		User deleted = newUser();
		deleteAs(founder(), "/api/admin/users/" + deleted.getId());

		getAs(founder(), "/api/admin/orders/999999").andExpect(status().isNotFound());
		postAs(founder(), "/api/admin/orders", """
				{ "userId": %d, "title": "Laptop", "type": "PRODUCT", "quantity": 1, "comment": "New hire." }
				""".formatted(deleted.getId())).andExpect(status().isNotFound());
	}

	@Test
	void everyFilterNarrowsTheList() throws Exception {
		User owner = newUser();
		confirmed(owner);
		service(owner);
		String mine = "/api/admin/orders?userId=" + owner.getId();

		getAs(founder(), mine).andExpect(jsonPath("$.totalElements").value(2));
		getAs(founder(), mine + "&title=CHAIR").andExpect(jsonPath("$.totalElements").value(1));
		getAs(founder(), mine + "&type=SERVICE").andExpect(jsonPath("$.totalElements").value(1));
		getAs(founder(), mine + "&status=CONFIRMED").andExpect(jsonPath("$.totalElements").value(1));
		getAs(founder(), mine + "&firstName=jane").andExpect(jsonPath("$.totalElements").value(2));
		getAs(founder(), mine + "&firstName=nobody").andExpect(jsonPath("$.totalElements").value(0));
	}
}
