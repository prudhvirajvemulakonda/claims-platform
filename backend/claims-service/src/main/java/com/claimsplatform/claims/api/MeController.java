package com.claimsplatform.claims.api;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import com.claimsplatform.claims.common.Role;
import com.claimsplatform.claims.security.AppUserPrincipal;

/** Who am I: lets the frontend check credentials with one call and route by role. */
@RestController
public class MeController {

    public record Me(String username, Role role) {
    }

    @GetMapping("/api/me")
    public Me me(@AuthenticationPrincipal AppUserPrincipal user) {
        return new Me(user.username(), user.role());
    }
}
