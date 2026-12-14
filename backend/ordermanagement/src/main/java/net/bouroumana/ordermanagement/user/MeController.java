package net.bouroumana.ordermanagement.user;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import net.bouroumana.ordermanagement.auth.AuthService;
import net.bouroumana.ordermanagement.auth.AuthenticatedUser;
import net.bouroumana.ordermanagement.auth.PasswordRequests;
import net.bouroumana.ordermanagement.auth.RefreshTokenCookie;
import net.bouroumana.ordermanagement.auth.TokenResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** "My account" endpoints: always about the caller, whose identity comes from the access token. */
@RestController
@RequestMapping("/api/me")
@RequiredArgsConstructor
public class MeController {

    private final UserService userService;
    private final AuthService authService;
    private final RefreshTokenCookie refreshTokenCookie;

    @GetMapping
    public UserProfile me(@AuthenticationPrincipal AuthenticatedUser me) {
        return userService.getProfile(me.id());
    }

    /** AUTH-07/09: other sessions end; this one gets a new access token and refresh cookie. */
    @PutMapping("/password")
    public ResponseEntity<TokenResponse> changePassword(@AuthenticationPrincipal AuthenticatedUser me,
                                                        @Valid @RequestBody PasswordRequests.Change request) {
        AuthService.RefreshResult result = authService.changePassword(me, request);
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, refreshTokenCookie.create(result.refreshToken()).toString())
                .body(result.body());
    }
}
