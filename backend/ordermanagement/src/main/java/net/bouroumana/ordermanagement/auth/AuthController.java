package net.bouroumana.ordermanagement.auth;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Public authentication endpoints (/api/auth/** is permitAll in SecurityConfig).
 * The refresh token only ever travels in its cookie, never in a body.
 */
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final PasswordLinkService passwordLinkService;
    private final RefreshTokenCookie refreshTokenCookie;

    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(@Valid @RequestBody LoginRequest request,
                                               HttpServletRequest httpRequest) {
        AuthService.LoginResult result = authService.login(request, httpRequest.getRemoteAddr());
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, refreshTokenCookie.create(result.refreshToken()).toString())
                .body(result.body());
    }

    /** No body: the browser sends the refresh cookie by itself (its Path is /api/auth). */
    @PostMapping("/refresh")
    public ResponseEntity<TokenResponse> refresh(
            @CookieValue(name = RefreshTokenCookie.NAME, required = false) String refreshToken) {
        AuthService.RefreshResult result = authService.refresh(refreshToken);
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, refreshTokenCookie.create(result.refreshToken()).toString())
                .body(result.body());
    }

    /** Always 202, whether or not the email exists (AUTH-05). */
    @PostMapping("/forgot-password")
    public ResponseEntity<Void> forgotPassword(@Valid @RequestBody PasswordRequests.Forgot request) {
        passwordLinkService.requestReset(request.email());
        return ResponseEntity.accepted().build();
    }

    /** Before the user types anything: "Welcome Ali, choose your password", or "this link has expired". */
    @PostMapping("/token/check")
    public PasswordRequests.TokenInfo checkToken(@Valid @RequestBody PasswordRequests.TokenCheck request) {
        return passwordLinkService.check(request.token());
    }

    /** Invitation or reset: the token says which. */
    @PostMapping("/set-password")
    public ResponseEntity<Void> setPassword(@Valid @RequestBody PasswordRequests.SetPassword request) {
        passwordLinkService.setPassword(request.token(), request.newPassword());
        return ResponseEntity.noContent().build();
    }

    /** Always 204: even without a valid session, the browser's cookie is cleared. */
    @PostMapping("/logout")
    public ResponseEntity<Void> logout(
            @CookieValue(name = RefreshTokenCookie.NAME, required = false) String refreshToken) {
        authService.logout(refreshToken);
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, refreshTokenCookie.clear().toString())
                .build();
    }
}
