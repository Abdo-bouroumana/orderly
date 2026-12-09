package net.bouroumana.ordermanagement.auth;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import io.jsonwebtoken.security.WeakKeyException;
import net.bouroumana.ordermanagement.user.Role;
import net.bouroumana.ordermanagement.user.User;
import org.junit.jupiter.api.Test;

import javax.crypto.SecretKey;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Unit test: JwtService on its own, no Spring, no database.
 */
class JwtServiceTest {

	private static final String SECRET = "dGVzdC1zZWNyZXQtdGhhdC1pcy1hdC1sZWFzdC0zMi1ieXRlcw==";
	private static final String OTHER_SECRET = "YW5vdGhlci1zZWNyZXQtdGhhdC1pcy1hdC1sZWFzdC0zMi1ieXRlcw==";
	private static final String SHORT_SECRET = "b25seS0xNi1ieXRlcyEhIQ==";
	private static final Duration TTL = Duration.ofMinutes(15);

	/** The same key the service builds, to read or forge tokens in the tests. */
	private static final SecretKey KEY = Keys.hmacShaKeyFor(Decoders.BASE64.decode(SECRET));

	private final JwtService jwtService = new JwtService(new JwtProperties(SECRET, TTL));

	// --- Creating ------------------------------------------------------------

	@Test
	void createdTokenCanBeVerified() {
		AccessToken token = jwtService.createAccessToken(admin(7L));

		assertThat(jwtService.verifyAccessToken(token.value())).isEqualTo(7L);
	}

	@Test
	void createdTokenHasTheExpectedClaims() {
		AccessToken token = jwtService.createAccessToken(admin(7L));

		Claims claims = Jwts.parser().verifyWith(KEY).build()
				.parseSignedClaims(token.value()).getPayload();
		Instant expectedExpiry = Instant.now().plus(TTL);

		assertThat(claims.getSubject()).isEqualTo("7");
		assertThat(claims.get("role", String.class)).isEqualTo("ADMIN");
		assertThat(claims.getIssuer()).isEqualTo(JwtService.ISSUER);
		assertThat(claims.getExpiration().toInstant()).isCloseTo(expectedExpiry, within(5, ChronoUnit.SECONDS));
		// JWT dates are in whole seconds, so compare at that precision
		assertThat(token.expiresAt().truncatedTo(ChronoUnit.SECONDS)).isEqualTo(claims.getExpiration().toInstant());
	}

	// --- Refusing ------------------------------------------------------------

	@Test
	void modifiedTokenIsRefused() {
		String token = jwtService.createAccessToken(admin(7L)).value();
		String[] parts = token.split("\\.");
		// Change one character in the payload, keep the original signature
		char first = parts[1].charAt(0);
		String tamperedPayload = (first == 'A' ? 'B' : 'A') + parts[1].substring(1);
		String tampered = parts[0] + "." + tamperedPayload + "." + parts[2];

		assertThrows(JwtException.class, () -> jwtService.verifyAccessToken(tampered));
	}

	@Test
	void tokenFromAnotherSecretIsRefused() {
		JwtService otherService = new JwtService(new JwtProperties(OTHER_SECRET, TTL));
		String token = otherService.createAccessToken(admin(7L)).value();

		assertThrows(JwtException.class, () -> jwtService.verifyAccessToken(token));
	}

	@Test
	void expiredTokenIsRefused() {
		// Beyond the 60 seconds of clock tolerance
		Instant expired = Instant.now().minus(Duration.ofMinutes(2));
		String token = Jwts.builder()
				.issuer(JwtService.ISSUER)
				.subject("7")
				.issuedAt(Date.from(expired.minus(TTL)))
				.expiration(Date.from(expired))
				.signWith(KEY, Jwts.SIG.HS256)
				.compact();

		assertThrows(ExpiredJwtException.class, () -> jwtService.verifyAccessToken(token));
	}

	@Test
	void tokenFromAnotherIssuerIsRefused() {
		String token = Jwts.builder()
				.issuer("someone-else")
				.subject("7")
				.expiration(Date.from(Instant.now().plus(TTL)))
				.signWith(KEY, Jwts.SIG.HS256)
				.compact();

		assertThrows(JwtException.class, () -> jwtService.verifyAccessToken(token));
	}

	@Test
	void unsignedTokenIsRefused() {
		// The "alg: none" attack: a token with no signature at all
		String token = Jwts.builder()
				.issuer(JwtService.ISSUER)
				.subject("7")
				.expiration(Date.from(Instant.now().plus(TTL)))
				.compact();

		assertThrows(JwtException.class, () -> jwtService.verifyAccessToken(token));
	}

	// --- Configuration -------------------------------------------------------

	@Test
	void shortSecretIsRejected() {
		JwtProperties properties = new JwtProperties(SHORT_SECRET, TTL);

		assertThrows(WeakKeyException.class, () -> new JwtService(properties));
	}

	@Test
	void missingSecretIsRejected() {
		assertThrows(IllegalStateException.class, () -> new JwtProperties("${JWT_SECRET}", TTL));
		assertThrows(IllegalStateException.class, () -> new JwtProperties("", TTL));
	}

	private static User admin(Long id) {
		User user = new User();
		user.setId(id);
		user.setRole(Role.ADMIN);
		return user;
	}

}
