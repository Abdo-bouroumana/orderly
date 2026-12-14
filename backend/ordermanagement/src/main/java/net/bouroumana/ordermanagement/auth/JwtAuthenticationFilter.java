package net.bouroumana.ordermanagement.auth;

import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.bouroumana.ordermanagement.user.User;
import net.bouroumana.ordermanagement.user.UserRepository;
import net.bouroumana.ordermanagement.user.UserStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;
import java.util.Optional;

/**
 * Runs on every request: turns "Authorization: Bearer <access token>" into a known user.
 * It never refuses a request itself. When it can't identify the caller, it leaves them
 * anonymous and the URL rules of SecurityConfig decide (401 on a protected URL).
 * Created in SecurityConfig, not a @Component: Spring Boot would also register it as a
 * plain servlet filter, and it would run twice.
 */
@Slf4j
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final String BEARER_PREFIX = "Bearer ";

    private final JwtService jwtService;
    private final UserRepository userRepository;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String header = request.getHeader("Authorization");

        if (header != null && header.startsWith(BEARER_PREFIX)) {
            String token = header.substring(BEARER_PREFIX.length());
            findActiveUser(token).ifPresent(JwtAuthenticationFilter::authenticate);
        }

        // Always pass the request on, identified or not
        filterChain.doFilter(request, response);
    }

    /** The token's user, if the token is valid and the account is still active. */
    private Optional<User> findActiveUser(String token) {
        Long userId;
        try {
            userId = jwtService.verifyAccessToken(token);
        } catch (JwtException | IllegalArgumentException e) {
            // Expired tokens are normal (every 15 minutes), so debug and not warn
            log.debug("Rejected access token: {}", e.getMessage());
            return Optional.empty();
        }

        // Reloaded on every request: a deactivated or deleted user is locked out at once
        return userRepository.findById(userId)
                .filter(user -> user.getStatus() == UserStatus.ACTIVE && !user.isDeleted());
    }

    private static void authenticate(User user) {
        var principal = new AuthenticatedUser(user.getId(), user.getRole());
        var authorities = List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole().name()));
        var authentication = UsernamePasswordAuthenticationToken.authenticated(principal, null, authorities);

        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
    }
}
