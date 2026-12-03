package com.claimsplatform.claims.security;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import com.claimsplatform.claims.common.Actor;
import com.claimsplatform.claims.common.Role;

/** Logged-in user loaded from app_user. The only source of {@link Actor} for API calls. */
public record AppUserPrincipal(UUID id, String username, String passwordHash, Role role) implements UserDetails {

    public Actor toActor() {
        return new Actor(id, role);
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + role.name()));
    }

    @Override
    public String getPassword() {
        return passwordHash;
    }

    @Override
    public String getUsername() {
        return username;
    }

    @Override
    public String toString() {
        return "AppUserPrincipal[id=" + id + ", username=" + username + ", role=" + role + "]";
    }
}
