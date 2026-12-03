package com.claimsplatform.claims.notification;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.claimsplatform.claims.common.Actor;
import com.claimsplatform.claims.query.PageResponse;

@Service
@Transactional(readOnly = true)
public class NotificationQueryService {

    private final JdbcTemplate jdbc;

    public NotificationQueryService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** The logged-in claimant's notifications, newest first. */
    public PageResponse<NotificationView> forClaimant(Actor claimant, int page, int size) {
        List<NotificationView> rows = jdbc.query("""
                select n.id, n.claim_id, c.claim_number, n.type, n.message, n.created_at, n.read_at
                from notification n join claim c on c.id = n.claim_id
                where n.recipient_id = ?
                order by n.created_at desc, n.id
                limit ? offset ?
                """, (rs, i) -> new NotificationView(rs.getObject("id", UUID.class),
                rs.getObject("claim_id", UUID.class), rs.getString("claim_number"), rs.getString("type"),
                rs.getString("message"), instant(rs.getObject("created_at", OffsetDateTime.class)),
                instant(rs.getObject("read_at", OffsetDateTime.class))), claimant.id(), size, (long) page * size);
        Long total = jdbc.queryForObject("select count(*) from notification where recipient_id = ?", Long.class,
                claimant.id());
        return new PageResponse<>(rows, page, size, total);
    }

    private static Instant instant(OffsetDateTime value) {
        return value == null ? null : value.toInstant();
    }
}
