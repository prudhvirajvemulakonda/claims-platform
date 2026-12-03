package com.claimsplatform.claims.common;

import java.util.Objects;
import java.util.UUID;

/** The authenticated user performing an action. Supplied by the security layer once REST is in place. */
public record Actor(UUID id, Role role) {

    public Actor {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(role, "role");
    }
}
