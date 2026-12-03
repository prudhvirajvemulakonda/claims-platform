package com.claimsplatform.claims.api;

import java.util.List;
import java.util.UUID;

import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.claimsplatform.claims.claim.ClaimService;
import com.claimsplatform.claims.claim.ClaimSnapshot;
import com.claimsplatform.claims.common.Actor;
import com.claimsplatform.claims.query.ClaimQueryService;
import com.claimsplatform.claims.query.ExposureRow;
import com.claimsplatform.claims.query.PageResponse;
import com.claimsplatform.claims.query.StaffClaimDetail;
import com.claimsplatform.claims.query.StaffClaimSummary;
import com.claimsplatform.claims.query.WorkloadRow;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

/** Claims-officer API. After pick-up only the assigned officer can act on a claim. */
@RestController
@RequestMapping("/api/staff")
public class StaffClaimController {

    private final ClaimService claims;
    private final ClaimQueryService queries;

    public StaffClaimController(ClaimService claims, ClaimQueryService queries) {
        this.claims = claims;
        this.queries = queries;
    }

    @GetMapping("/claims/unassigned")
    public PageResponse<StaffClaimSummary> unassigned(@RequestParam(defaultValue = "0") @Min(0) int page,
                                                      @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return queries.unassignedClaims(page, size);
    }

    @GetMapping("/claims/mine")
    public PageResponse<StaffClaimSummary> mine(Actor actor,
                                                @RequestParam(defaultValue = "0") @Min(0) int page,
                                                @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return queries.claimsAssignedTo(actor, page, size);
    }

    @GetMapping("/claims/{id}")
    public StaffClaimDetail claim(@PathVariable UUID id) {
        return queries.staffClaim(id);
    }

    @PostMapping(path = "/claims/{id}/pick-up", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ClaimSnapshot pickUp(Actor actor, @PathVariable UUID id, @Valid @RequestBody Requests.PickUp body) {
        return claims.pickUp(actor, id, body.initialReserve().toMoney());
    }

    @PostMapping(path = "/claims/{id}/request-info", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ClaimSnapshot requestInfo(Actor actor, @PathVariable UUID id,
                                     @Valid @RequestBody Requests.RequestInfo body) {
        return claims.requestInfo(actor, id, body.question());
    }

    @PostMapping(path = "/claims/{id}/approve", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ClaimSnapshot approve(Actor actor, @PathVariable UUID id, @Valid @RequestBody Requests.Approve body) {
        return claims.approve(actor, id, body.settlement().toMoney());
    }

    @PostMapping(path = "/claims/{id}/decline", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ClaimSnapshot decline(Actor actor, @PathVariable UUID id, @Valid @RequestBody Requests.Decline body) {
        return claims.decline(actor, id, body.reason());
    }

    @PostMapping(path = "/claims/{id}/close", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ClaimSnapshot close(Actor actor, @PathVariable UUID id, @Valid @RequestBody Requests.Note body) {
        return claims.close(actor, id, body.note());
    }

    @PutMapping(path = "/claims/{id}/reserve", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ClaimSnapshot setReserve(Actor actor, @PathVariable UUID id, @Valid @RequestBody Requests.SetReserve body) {
        return claims.adjustReserve(actor, id, body.reserve().toMoney(), body.reason());
    }

    @GetMapping("/workload")
    public List<WorkloadRow> workload() {
        return queries.workload();
    }

    @GetMapping("/exposure")
    public List<ExposureRow> exposure() {
        return queries.exposure();
    }
}
