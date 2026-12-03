package com.claimsplatform.claims.seed;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Dev-only users and policies. Safe to run on every start: existing rows are left alone.
 * Every seeded user gets the password from SEED_USER_PASSWORD (bcrypt-hashed); there is no default.
 */
@Component
@Profile("dev")
public class DevDataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DevDataSeeder.class);

    private final JdbcTemplate jdbc;
    private final String password;

    public DevDataSeeder(JdbcTemplate jdbc, @Value("${app.seed.user-password}") String password) {
        this.jdbc = jdbc;
        this.password = password;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (password == null || password.isBlank()) {
            throw new IllegalStateException("Set SEED_USER_PASSWORD (see .env.example) to seed dev users");
        }
        String hash = new BCryptPasswordEncoder().encode(password);

        user("claimant.sg", "CLAIMANT", "SG", hash);
        user("claimant.id", "CLAIMANT", "ID", hash);
        user("officer.sg", "CLAIMS_OFFICER", "SG", hash);
        user("officer.au", "CLAIMS_OFFICER", "AU", hash);

        policy("POL-SG-MOTOR-0001", "claimant.sg", "SG", "MOTOR");
        policy("POL-SG-PROP-0001", "claimant.sg", "SG", "PROPERTY");
        policy("POL-ID-MOTOR-0001", "claimant.id", "ID", "MOTOR");
        policy("POL-ID-PROP-0001", "claimant.id", "ID", "PROPERTY");

        log.info("Dev seed done: claimant.sg, claimant.id, officer.sg, officer.au (password from SEED_USER_PASSWORD)");
    }

    private void user(String username, String role, String market, String passwordHash) {
        jdbc.update("""
                insert into app_user (id, username, password_hash, role, market)
                values (?, ?, ?, ?, ?)
                on conflict (username) do nothing
                """, stableId("user:" + username), username, passwordHash, role, market);
    }

    /** Currency is the market's default currency. */
    private void policy(String policyNumber, String holderUsername, String market, String line) {
        jdbc.update("""
                insert into policy (id, policy_number, holder_id, market, line, currency)
                select ?, ?, u.id, m.code, ?, m.default_currency
                from app_user u join market m on m.code = ?
                where u.username = ?
                on conflict (policy_number) do nothing
                """, stableId("policy:" + policyNumber), policyNumber, line, market, holderUsername);
    }

    private static UUID stableId(String key) {
        return UUID.nameUUIDFromBytes(key.getBytes(StandardCharsets.UTF_8));
    }
}
