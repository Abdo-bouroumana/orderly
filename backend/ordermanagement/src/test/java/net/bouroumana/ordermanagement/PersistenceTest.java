package net.bouroumana.ordermanagement;

import net.bouroumana.ordermanagement.audit.AuditLog;
import net.bouroumana.ordermanagement.audit.AuditLogRepository;
import net.bouroumana.ordermanagement.audit.AuditTargetType;
import net.bouroumana.ordermanagement.notification.Notification;
import net.bouroumana.ordermanagement.notification.NotificationRepository;
import net.bouroumana.ordermanagement.notification.NotificationType;
import net.bouroumana.ordermanagement.order.Order;
import net.bouroumana.ordermanagement.order.OrderRepository;
import net.bouroumana.ordermanagement.order.OrderStatus;
import net.bouroumana.ordermanagement.order.OrderType;
import net.bouroumana.ordermanagement.returnrequest.ReturnRequest;
import net.bouroumana.ordermanagement.returnrequest.ReturnRequestRepository;
import net.bouroumana.ordermanagement.returnrequest.ReturnRequestStatus;
import net.bouroumana.ordermanagement.token.PasswordToken;
import net.bouroumana.ordermanagement.token.PasswordTokenRepository;
import net.bouroumana.ordermanagement.token.RefreshToken;
import net.bouroumana.ordermanagement.token.RefreshTokenRepository;
import net.bouroumana.ordermanagement.token.TokenType;
import net.bouroumana.ordermanagement.user.Role;
import net.bouroumana.ordermanagement.user.User;
import net.bouroumana.ordermanagement.user.UserRepository;
import net.bouroumana.ordermanagement.user.UserStatus;
import jakarta.persistence.PersistenceException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;


@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(TestcontainersConfiguration.class)
class PersistenceTest {

	private static final long FOUNDER_ID = 1L;

	@Autowired
	private TestEntityManager entityManager;

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private OrderRepository orderRepository;

	@Autowired
	private ReturnRequestRepository returnRequestRepository;

	@Autowired
	private PasswordTokenRepository passwordTokenRepository;

	@Autowired
	private RefreshTokenRepository refreshTokenRepository;

	@Autowired
	private AuditLogRepository auditLogRepository;

	@Autowired
	private NotificationRepository notificationRepository;

	@Test
	void savesInvitedUserWithoutPassword() {
		User user = userRepository.save(newUser("jane.doe@test.local"));
		flushAndClear();

		User found = userRepository.findById(user.getId()).orElseThrow();
		assertThat(found.getStatus()).isEqualTo(UserStatus.INVITED);
		assertThat(found.getRole()).isEqualTo(Role.USER);
		assertThat(found.getPasswordHash()).isNull();
		assertThat(found.getCreatedAt()).isNotNull();
		assertThat(found.getUpdatedAt()).isNotNull();
	}

	@Test
	void savesOrderWithDefaultsAndRelations() {
		User owner = userRepository.save(newUser("owner@test.local"));
		Order order = orderRepository.save(newOrder(owner));
		flushAndClear();

		Order found = orderRepository.findById(order.getId()).orElseThrow();
		assertThat(found.getStatus()).isEqualTo(OrderStatus.PENDING);
		assertThat(found.getType()).isEqualTo(OrderType.PRODUCT);
		assertThat(found.getQuantity()).isEqualTo(2);
		assertThat(found.getUser().getId()).isEqualTo(owner.getId());
		assertThat(found.getCreatedBy().getId()).isEqualTo(FOUNDER_ID);
		assertThat(found.getCancelledBy()).isNull();
	}

	@Test
	void savesReturnRequest() {
		User owner = userRepository.save(newUser("owner@test.local"));
		Order order = orderRepository.save(newOrder(owner));

		ReturnRequest returnRequest = new ReturnRequest();
		returnRequest.setOrder(order);
		returnRequest.setReason("The screen arrived broken.");
		returnRequestRepository.save(returnRequest);
		flushAndClear();

		ReturnRequest found = returnRequestRepository.findById(returnRequest.getId()).orElseThrow();
		assertThat(found.getStatus()).isEqualTo(ReturnRequestStatus.PENDING);
		assertThat(found.getOrder().getId()).isEqualTo(order.getId());
		assertThat(found.getDecidedBy()).isNull();
	}

	@Test
	void savesInvitationToken() {
		User user = userRepository.save(newUser("invited@test.local"));

		PasswordToken token = new PasswordToken();
		token.setUser(user);
		token.setType(TokenType.INVITE);
		token.setTokenHash("a".repeat(64));
		token.setExpiresAt(Instant.now().plus(Duration.ofHours(72)));
		passwordTokenRepository.save(token);
		flushAndClear();

		PasswordToken found = passwordTokenRepository.findById(token.getId()).orElseThrow();
		assertThat(found.getType()).isEqualTo(TokenType.INVITE);
		assertThat(found.getUsedAt()).isNull();
	}

	@Test
	void savesRefreshTokenWithFamily() {
		UUID familyId = UUID.randomUUID();

		RefreshToken token = new RefreshToken();
		token.setUser(userRepository.getReferenceById(FOUNDER_ID));
		token.setTokenHash("b".repeat(64));
		token.setFamilyId(familyId);
		token.setExpiresAt(Instant.now().plus(Duration.ofHours(8)));
		refreshTokenRepository.save(token);
		flushAndClear();

		RefreshToken found = refreshTokenRepository.findById(token.getId()).orElseThrow();
		assertThat(found.getFamilyId()).isEqualTo(familyId);
	}

	@Test
	void savesAuditLogWithJsonDetails() {
		AuditLog log = auditLogRepository.save(newAuditLog());
		flushAndClear();

		AuditLog found = auditLogRepository.findById(log.getId()).orElseThrow();
		assertThat(found.getTargetType()).isEqualTo(AuditTargetType.ORDER);
		assertThat(found.getDetails())
				.containsEntry("title", "Laptop")
				.containsEntry("quantity", 2);
	}

	@Test
	void databaseRejectsOrderForFounder() {
		Order order = newOrder(userRepository.getReferenceById(FOUNDER_ID));

		// ck_orders_not_founder
		assertThrows(DataIntegrityViolationException.class, () -> orderRepository.saveAndFlush(order));
	}

	@Test
	void appAccountCannotDeleteAuditLog() {
		AuditLog log = auditLogRepository.saveAndFlush(newAuditLog());

		// The application account has no DELETE right on audit_log (V7)
		assertThrows(DataAccessException.class, () -> {
			auditLogRepository.delete(log);
			auditLogRepository.flush();
		});
	}

	@Test
	void savesNotificationAndMarksItRead() {
		Notification notification = notificationRepository.save(newNotification());
		flushAndClear();

		Notification found = notificationRepository.findById(notification.getId()).orElseThrow();
		assertThat(found.getType()).isEqualTo(NotificationType.ORDER_EDITED);
		assertThat(found.getData()).containsEntry("title", "Laptop");
		assertThat(found.getReadAt()).isNull();

		assertThat(notificationRepository.markRead(found.getId(), FOUNDER_ID, Instant.now())).isEqualTo(1);
		assertThat(notificationRepository.findById(found.getId()).orElseThrow().getReadAt()).isNotNull();
		assertThat(notificationRepository.countByUserIdAndReadAtIsNull(FOUNDER_ID)).isZero();
	}

	@Test
	void appAccountCannotRewriteANotification() {
		Notification notification = notificationRepository.saveAndFlush(newNotification());

		// V8 grants UPDATE on the read_at column only
		PersistenceException error = assertThrows(PersistenceException.class, () -> entityManager.getEntityManager()
				.createNativeQuery("UPDATE notifications SET data = NULL WHERE id = " + notification.getId())
				.executeUpdate());
		assertThat(error).hasStackTraceContaining("permission denied for table notifications");
	}

	/** Sends the pending SQL, then empties the cache so the next read goes to the database. */
	private void flushAndClear() {
		entityManager.flush();
		entityManager.clear();
	}

	private User newUser(String email) {
		User user = new User();
		user.setFirstName("Jane");
		user.setLastName("Doe");
		user.setEmail(email);
		user.setRole(Role.USER);
		return user;
	}

	private Order newOrder(User owner) {
		Order order = new Order();
		order.setUser(owner);
		order.setCreatedBy(userRepository.getReferenceById(FOUNDER_ID));
		order.setTitle("Laptop");
		order.setType(OrderType.PRODUCT);
		order.setQuantity(2);
		order.setComment("For the new developer.");
		return order;
	}

	private Notification newNotification() {
		return new Notification(userRepository.getReferenceById(FOUNDER_ID), NotificationType.ORDER_EDITED,
				AuditTargetType.ORDER, 42L, Map.of("title", "Laptop"));
	}

	private AuditLog newAuditLog() {
		AuditLog log = new AuditLog();
		log.setActor(userRepository.getReferenceById(FOUNDER_ID));
		log.setAction("ORDER_CREATED");
		log.setTargetType(AuditTargetType.ORDER);
		log.setTargetId(42L);
		log.setDetails(Map.of("title", "Laptop", "quantity", 2));
		log.setIpAddress("127.0.0.1");
		return log;
	}

}
