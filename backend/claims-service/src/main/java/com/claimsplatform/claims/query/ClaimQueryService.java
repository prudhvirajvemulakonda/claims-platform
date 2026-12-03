package com.claimsplatform.claims.query;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.claimsplatform.claims.claim.NotFoundException;
import com.claimsplatform.claims.common.Actor;

/**
 * Read side: plain SQL returning records, separate from the JPA write model on purpose (ADR-002).
 * Claimant queries always filter on the logged-in claimant's id.
 */
@Service
@Transactional(readOnly = true)
public class ClaimQueryService {

    private static final String OPEN_STATUSES = "('UNDER_REVIEW', 'INFO_REQUESTED', 'APPROVED')";

    private final JdbcTemplate jdbc;

    public ClaimQueryService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    // --- claimant -------------------------------------------------------------------------------

    public PageResponse<ClaimantClaimSummary> claimantClaims(Actor claimant, int page, int size) {
        List<ClaimantClaimSummary> rows = jdbc.query("""
                select id, claim_number, status, market, line, incident_date, submitted_at, status_changed_at
                from claim where claimant_id = ?
                order by submitted_at desc, id
                limit ? offset ?
                """, (rs, i) -> new ClaimantClaimSummary(uuid(rs, "id"), rs.getString("claim_number"),
                rs.getString("status"), rs.getString("market"), rs.getString("line"), date(rs, "incident_date"),
                instant(rs, "submitted_at"), instant(rs, "status_changed_at")), claimant.id(), size, (long) page * size);
        Long total = jdbc.queryForObject("select count(*) from claim where claimant_id = ?", Long.class, claimant.id());
        return new PageResponse<>(rows, page, size, total);
    }

    public ClaimantClaimDetail claimantClaim(Actor claimant, UUID claimId) {
        List<ClaimantClaimDetail.StatusChange> history = jdbc.query("""
                select h.from_status, h.to_status, h.reason, h.occurred_at
                from claim_status_history h join claim c on c.id = h.claim_id
                where h.claim_id = ? and c.claimant_id = ?
                order by h.id
                """, (rs, i) -> new ClaimantClaimDetail.StatusChange(rs.getString("from_status"),
                rs.getString("to_status"), rs.getString("reason"), instant(rs, "occurred_at")), claimId, claimant.id());

        return jdbc.query("""
                        select c.id, c.claim_number, p.policy_number, c.status, c.market, c.line, c.incident_date,
                               c.description, c.submitted_at, c.status_changed_at,
                               (select r.question from information_request r
                                where r.claim_id = c.id and r.status = 'OPEN') as open_question
                        from claim c join policy p on p.id = c.policy_id
                        where c.id = ? and c.claimant_id = ?
                        """, (rs, i) -> new ClaimantClaimDetail(uuid(rs, "id"), rs.getString("claim_number"),
                        rs.getString("policy_number"), rs.getString("status"), rs.getString("market"),
                        rs.getString("line"), date(rs, "incident_date"), rs.getString("description"),
                        instant(rs, "submitted_at"), instant(rs, "status_changed_at"), rs.getString("open_question"),
                        history), claimId, claimant.id())
                .stream()
                .findFirst()
                // Same answer for "doesn't exist" and "not yours".
                .orElseThrow(() -> new NotFoundException("Claim " + claimId + " not found"));
    }

    public List<PolicyView> claimantPolicies(Actor claimant) {
        return jdbc.query("""
                select id, policy_number, line, market, currency from policy
                where holder_id = ? order by policy_number
                """, (rs, i) -> new PolicyView(uuid(rs, "id"), rs.getString("policy_number"), rs.getString("line"),
                rs.getString("market"), rs.getString("currency")), claimant.id());
    }

    // --- staff ----------------------------------------------------------------------------------

    public StaffClaimDetail staffClaim(UUID claimId) {
        List<ClaimantClaimDetail.StatusChange> history = jdbc.query("""
                select from_status, to_status, reason, occurred_at
                from claim_status_history where claim_id = ? order by id
                """, (rs, i) -> new ClaimantClaimDetail.StatusChange(rs.getString("from_status"),
                rs.getString("to_status"), rs.getString("reason"), instant(rs, "occurred_at")), claimId);

        return jdbc.query("""
                        select c.id, c.claim_number, p.policy_number, c.status, c.market, c.line, c.incident_date,
                               c.description, c.claimant_id, c.assigned_officer_id, c.outstanding_reserve,
                               c.currency, c.submitted_at, c.status_changed_at,
                               (select r.question from information_request r
                                where r.claim_id = c.id and r.status = 'OPEN') as open_question
                        from claim c join policy p on p.id = c.policy_id
                        where c.id = ?
                        """, (rs, i) -> new StaffClaimDetail(uuid(rs, "id"), rs.getString("claim_number"),
                        rs.getString("policy_number"), rs.getString("status"), rs.getString("market"),
                        rs.getString("line"), date(rs, "incident_date"), rs.getString("description"),
                        uuid(rs, "claimant_id"), uuid(rs, "assigned_officer_id"), rs.getBigDecimal("outstanding_reserve"),
                        rs.getString("currency"), instant(rs, "submitted_at"), instant(rs, "status_changed_at"),
                        rs.getString("open_question"), history), claimId)
                .stream()
                .findFirst()
                .orElseThrow(() -> new NotFoundException("Claim " + claimId + " not found"));
    }

    public PageResponse<StaffClaimSummary> unassignedClaims(int page, int size) {
        return staffPage("status = 'SUBMITTED' and assigned_officer_id is null", "submitted_at, id", page, size);
    }

    public PageResponse<StaffClaimSummary> claimsAssignedTo(Actor officer, int page, int size) {
        return staffPage("assigned_officer_id = ? and status in " + OPEN_STATUSES, "status_changed_at, id", page, size,
                officer.id());
    }

    public List<WorkloadRow> workload() {
        return jdbc.query("""
                select u.id, u.username,
                       count(c.id) as open_claims,
                       count(c.id) filter (where date_part('day', now() - c.submitted_at) <= 7) as age_0_7,
                       count(c.id) filter (where date_part('day', now() - c.submitted_at) between 8 and 30) as age_8_30,
                       count(c.id) filter (where date_part('day', now() - c.submitted_at) >= 31) as age_31_plus,
                       count(c.id) filter (where c.status = 'INFO_REQUESTED') as waiting,
                       coalesce(max(date_part('day', now() - c.status_changed_at))
                                filter (where c.status = 'INFO_REQUESTED'), 0) as max_waiting_days
                from app_user u
                left join claim c on c.assigned_officer_id = u.id and c.status in %s
                where u.role = 'CLAIMS_OFFICER'
                group by u.id, u.username
                order by open_claims desc, u.username
                """.formatted(OPEN_STATUSES), (rs, i) -> new WorkloadRow(uuid(rs, "id"), rs.getString("username"),
                rs.getLong("open_claims"), rs.getLong("age_0_7"), rs.getLong("age_8_30"), rs.getLong("age_31_plus"),
                rs.getLong("waiting"), rs.getLong("max_waiting_days")));
    }

    public List<ExposureRow> exposure() {
        return jdbc.query("""
                select market, currency, count(*) as claims, sum(outstanding_reserve) as outstanding
                from claim
                where outstanding_reserve > 0
                group by market, currency
                order by market, currency
                """, (rs, i) -> new ExposureRow(rs.getString("market"), rs.getString("currency"),
                rs.getLong("claims"), rs.getBigDecimal("outstanding")));
    }

    // --- helpers --------------------------------------------------------------------------------

    private PageResponse<StaffClaimSummary> staffPage(String where, String orderBy, int page, int size,
                                                      Object... params) {
        Object[] pageParams = append(params, size, (long) page * size);
        List<StaffClaimSummary> rows = jdbc.query("""
                select id, claim_number, status, market, line, incident_date, submitted_at, status_changed_at,
                       assigned_officer_id, outstanding_reserve, currency
                from claim where %s
                order by %s
                limit ? offset ?
                """.formatted(where, orderBy), (rs, i) -> new StaffClaimSummary(uuid(rs, "id"),
                rs.getString("claim_number"), rs.getString("status"), rs.getString("market"), rs.getString("line"),
                date(rs, "incident_date"), instant(rs, "submitted_at"), instant(rs, "status_changed_at"),
                uuid(rs, "assigned_officer_id"), rs.getBigDecimal("outstanding_reserve"), rs.getString("currency")),
                pageParams);
        Long total = jdbc.queryForObject("select count(*) from claim where " + where, Long.class, params);
        return new PageResponse<>(rows, page, size, total);
    }

    private static Object[] append(Object[] params, Object... more) {
        Object[] all = new Object[params.length + more.length];
        System.arraycopy(params, 0, all, 0, params.length);
        System.arraycopy(more, 0, all, params.length, more.length);
        return all;
    }

    private static UUID uuid(ResultSet rs, String column) throws SQLException {
        return rs.getObject(column, UUID.class);
    }

    private static LocalDate date(ResultSet rs, String column) throws SQLException {
        return rs.getObject(column, LocalDate.class);
    }

    private static Instant instant(ResultSet rs, String column) throws SQLException {
        OffsetDateTime value = rs.getObject(column, OffsetDateTime.class);
        return value == null ? null : value.toInstant();
    }
}
