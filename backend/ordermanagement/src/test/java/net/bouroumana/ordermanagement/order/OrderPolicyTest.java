package net.bouroumana.ordermanagement.order;

import net.bouroumana.ordermanagement.auth.AuthenticatedUser;
import net.bouroumana.ordermanagement.common.error.BusinessException;
import net.bouroumana.ordermanagement.common.error.ErrorCode;
import net.bouroumana.ordermanagement.returnrequest.ReturnRequestStatus;
import net.bouroumana.ordermanagement.user.Role;
import net.bouroumana.ordermanagement.user.User;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Set;

import static net.bouroumana.ordermanagement.order.OrderAction.CANCEL;
import static net.bouroumana.ordermanagement.order.OrderAction.CONFIRM;
import static net.bouroumana.ordermanagement.order.OrderAction.DELIVER;
import static net.bouroumana.ordermanagement.order.OrderAction.EDIT;
import static net.bouroumana.ordermanagement.order.OrderAction.REQUEST_RETURN;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Unit test: every rule of OrderPolicy, with a clock fixed at NOW. No Spring, no database. */
class OrderPolicyTest {

	private static final Instant NOW = Instant.parse("2026-10-10T12:00:00Z");
	private static final long OWNER_ID = 7L;
	private static final AuthenticatedUser ADMIN = new AuthenticatedUser(3L, Role.ADMIN);
	private static final AuthenticatedUser ADMIN_WHO_OWNS_IT = new AuthenticatedUser(OWNER_ID, Role.ADMIN);

	private final OrderPolicy policy = new OrderPolicy(Clock.fixed(NOW, ZoneOffset.UTC));

	// --- The owner -------------------------------------------------------------

	@Test
	void ownerCanEditAndCancelAPendingOrder() {
		assertThat(policy.ownerActions(order(OrderStatus.PENDING), Set.of())).containsExactly(EDIT, CANCEL);
	}

	@Test
	void ownerCanOnlyCancelAConfirmedOrder() {
		assertThat(policy.ownerActions(order(OrderStatus.CONFIRMED), Set.of())).containsExactly(CANCEL);
	}

	@Test
	void ownerCanDoNothingWithACancelledOrder() {
		assertThat(policy.ownerActions(order(OrderStatus.CANCELLED), Set.of())).isEmpty();
	}

	@Test
	void deliveredProductCanBeReturnedWithinSevenDays() {
		Order order = delivered(OrderType.PRODUCT, NOW.minus(Duration.ofDays(6)));

		assertThat(policy.ownerActions(order, Set.of())).containsExactly(REQUEST_RETURN);
		assertThat(policy.returnWindowEndsAt(order)).isEqualTo(NOW.plus(Duration.ofDays(1)));
	}

	@Test
	void returnWindowClosesAfterSevenDays() {
		Order order = delivered(OrderType.PRODUCT, NOW.minus(Duration.ofDays(7)));

		assertThat(policy.ownerActions(order, Set.of())).isEmpty();
		assertRefused(ErrorCode.RETURN_WINDOW_CLOSED,
				() -> policy.requireOwnerCan(order, REQUEST_RETURN, Set.of()));
	}

	@Test
	void aServiceCanNeverBeReturned() {
		Order order = delivered(OrderType.SERVICE, NOW.minus(Duration.ofDays(1)));

		assertThat(policy.returnWindowEndsAt(order)).isNull();
		assertRefused(ErrorCode.RETURN_NOT_ALLOWED, () -> policy.requireOwnerCan(order, REQUEST_RETURN, Set.of()));
	}

	@Test
	void onlyOnePendingReturnAtATime() {
		Order order = delivered(OrderType.PRODUCT, NOW.minus(Duration.ofDays(1)));

		assertThat(policy.ownerActions(order, Set.of(ReturnRequestStatus.PENDING))).isEmpty();
		assertRefused(ErrorCode.RETURN_ALREADY_PENDING,
				() -> policy.requireOwnerCan(order, REQUEST_RETURN, Set.of(ReturnRequestStatus.PENDING)));
	}

	@Test
	void noNewReturnOnceOneWasAccepted() {
		Order order = delivered(OrderType.PRODUCT, NOW.minus(Duration.ofDays(1)));
		Set<ReturnRequestStatus> returns = Set.of(ReturnRequestStatus.REJECTED, ReturnRequestStatus.ACCEPTED);

		assertThat(policy.ownerActions(order, returns)).isEmpty();
		assertRefused(ErrorCode.RETURN_ALREADY_ACCEPTED, () -> policy.requireOwnerCan(order, REQUEST_RETURN, returns));
	}

	@Test
	void aRejectedOrWithdrawnReturnAllowsANewOne() {
		Order order = delivered(OrderType.PRODUCT, NOW.minus(Duration.ofDays(1)));

		assertThat(policy.ownerActions(order, Set.of(ReturnRequestStatus.REJECTED, ReturnRequestStatus.WITHDRAWN)))
				.containsExactly(REQUEST_RETURN);
	}

	@Test
	void editingAConfirmedOrderIsRefused() {
		assertRefused(ErrorCode.ORDER_NOT_EDITABLE, () -> policy.requireOwnerCan(order(OrderStatus.CONFIRMED), EDIT, Set.of()));
	}

	@Test
	void cancellingADeliveredOrderIsRefused() {
		Order order = delivered(OrderType.PRODUCT, NOW);
		assertRefused(ErrorCode.INVALID_STATUS_TRANSITION, () -> policy.requireOwnerCan(order, CANCEL, Set.of()));
	}

	// --- Admins ----------------------------------------------------------------

	@Test
	void adminActionsFollowTheStatus() {
		assertThat(policy.adminActions(order(OrderStatus.PENDING), ADMIN)).containsExactly(EDIT, CANCEL, CONFIRM);
		assertThat(policy.adminActions(order(OrderStatus.CONFIRMED), ADMIN)).containsExactly(CANCEL, DELIVER);
		assertThat(policy.adminActions(delivered(OrderType.PRODUCT, NOW), ADMIN)).isEmpty();
	}

	@Test
	void adminCantSkipOrGoBack() {
		assertRefused(ErrorCode.INVALID_STATUS_TRANSITION,
				() -> policy.requireAdminCan(order(OrderStatus.PENDING), DELIVER, ADMIN));
		assertRefused(ErrorCode.INVALID_STATUS_TRANSITION,
				() -> policy.requireAdminCan(order(OrderStatus.CONFIRMED), CONFIRM, ADMIN));
	}

	@Test
	void fourEyesAnAdminCantHandleTheirOwnOrder() {
		Order order = order(OrderStatus.PENDING);

		assertThat(policy.adminActions(order, ADMIN_WHO_OWNS_IT)).isEmpty();
		assertRefused(ErrorCode.OWN_ORDER, () -> policy.requireAdminCan(order, CONFIRM, ADMIN_WHO_OWNS_IT));
	}

	// --- Helpers ---------------------------------------------------------------

	private static Order order(OrderStatus status) {
		User owner = new User();
		owner.setId(OWNER_ID);
		Order order = new Order();
		order.setUser(owner);
		order.setType(OrderType.PRODUCT);
		order.setStatus(status);
		return order;
	}

	private static Order delivered(OrderType type, Instant deliveredAt) {
		Order order = order(OrderStatus.CONFIRMED);
		order.setType(type);
		order.deliver(deliveredAt);
		return order;
	}

	private static void assertRefused(ErrorCode code, Runnable action) {
		BusinessException error = assertThrows(BusinessException.class, action::run);
		assertThat(error.getErrorCode()).isEqualTo(code);
	}
}
