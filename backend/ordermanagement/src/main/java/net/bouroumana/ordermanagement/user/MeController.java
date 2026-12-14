package net.bouroumana.ordermanagement.user;

import lombok.RequiredArgsConstructor;
import net.bouroumana.ordermanagement.auth.AuthenticatedUser;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** "My account" endpoints: always about the caller, whose identity comes from the access token. */
@RestController
@RequestMapping("/api/me")
@RequiredArgsConstructor
public class MeController {

    private final UserService userService;

    @GetMapping
    public UserProfile me(@AuthenticationPrincipal AuthenticatedUser me) {
        return userService.getProfile(me.id());
    }
}
