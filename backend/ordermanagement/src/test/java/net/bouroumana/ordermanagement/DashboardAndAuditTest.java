package net.bouroumana.ordermanagement;

import com.jayway.jsonpath.JsonPath;
import net.bouroumana.ordermanagement.user.User;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.lessThanOrEqualTo;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** The dashboard and the audit log (contract, section 9; DSH-01..04, AUD-04). */
class DashboardAndAuditTest extends ApiTestSupport {

	@Test
	void dashboardCountsAndRecentItems() throws Exception {
		String before = body(getAs(founder(), "/api/admin/dashboard"));
		long order = product(newUser(), "Newest order");

		getAs(founder(), "/api/admin/dashboard")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.users.invited").isNumber())
				.andExpect(jsonPath("$.users.active").isNumber())
				.andExpect(jsonPath("$.users.inactive").isNumber())
				.andExpect(jsonPath("$.users.deleted").isNumber())
				.andExpect(jsonPath("$.orders.pending")
						.value(((Number) JsonPath.read(before, "$.orders.pending")).intValue() + 1))
				.andExpect(jsonPath("$.pendingReturnRequests").isNumber())
				.andExpect(jsonPath("$.recentOrders.length()").value(lessThanOrEqualTo(5)))
				.andExpect(jsonPath("$.recentOrders[0].id").value(order));
	}

	@Test
	void theDashboardIsForAdminsOnly() throws Exception {
		getAs(newUser(), "/api/admin/dashboard").andExpect(status().isForbidden());
	}

	@Test
	void auditLogIsFilteredByTarget() throws Exception {
		long order = confirmed(newUser());

		String json = body(getAs(founder(), "/api/admin/audit-log?targetType=ORDER&targetId=" + order)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.totalElements").value(2))
				.andExpect(jsonPath("$.content[0].action").value("ORDER_STATUS_CHANGED"))
				.andExpect(jsonPath("$.content[0].actor.id").value(User.FOUNDER_ID))
				.andExpect(jsonPath("$.content[1].action").value("ORDER_CREATED")));
		assertThat(json).doesNotContain("passwordHash");

		getAs(founder(), "/api/admin/audit-log?action=ORDER_CREATED&targetId=" + order)
				.andExpect(jsonPath("$.totalElements").value(1));
	}

	@Test
	void auditLogRefusesUnknownSortsAndUsers() throws Exception {
		getAs(founder(), "/api/admin/audit-log?sort=details").andExpect(status().isBadRequest());
		getAs(newUser(), "/api/admin/audit-log").andExpect(status().isForbidden());
	}

	@Test
	void auditLogIsFilteredByActorAndDates() throws Exception {
		User owner = newUser();
		product(owner);
		String mine = "/api/admin/audit-log?actorId=" + owner.getId();

		getAs(founder(), mine).andExpect(jsonPath("$.totalElements").value(1));
		getAs(founder(), mine + "&from=2020-01-01T00:00:00Z&to=2100-01-01T00:00:00Z")
				.andExpect(jsonPath("$.totalElements").value(1));
		getAs(founder(), mine + "&from=2100-01-01T00:00:00Z").andExpect(jsonPath("$.totalElements").value(0));
		getAs(founder(), mine + "&to=2020-01-01T00:00:00Z").andExpect(jsonPath("$.totalElements").value(0));
	}
}
