package com.claimsplatform.claims.security;

import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import com.claimsplatform.claims.common.Role;

@Service
public class AppUserDetailsService implements UserDetailsService {

    private final JdbcTemplate jdbc;

    public AppUserDetailsService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public UserDetails loadUserByUsername(String username) {
        return jdbc.query("select id, username, password_hash, role from app_user where username = ?",
                        (rs, i) -> new AppUserPrincipal(rs.getObject("id", UUID.class), rs.getString("username"),
                                rs.getString("password_hash"), Role.valueOf(rs.getString("role"))),
                        username)
                .stream()
                .findFirst()
                .orElseThrow(() -> new UsernameNotFoundException("Unknown user"));
    }
}
