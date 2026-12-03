package com.claimsplatform.claims.api;

import java.net.URI;
import java.util.UUID;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.claimsplatform.claims.claim.ClaimService;
import com.claimsplatform.claims.common.Actor;
import com.claimsplatform.claims.query.ClaimQueryService;
import com.claimsplatform.claims.query.ClaimantClaimDetail;
import com.claimsplatform.claims.query.ClaimantClaimSummary;
import com.claimsplatform.claims.query.PageResponse;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

/** Claimant API. Responses never include reserves. Another claimant's claim is a 404. */
@RestController
@RequestMapping("/api/claimant/claims")
public class ClaimantClaimController {

    private final ClaimService claims;
    private final ClaimQueryService queries;

    public ClaimantClaimController(ClaimService claims, ClaimQueryService queries) {
        this.claims = claims;
        this.queries = queries;
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ClaimantClaimDetail> submit(Actor actor, @Valid @RequestBody Requests.SubmitClaim body) {
        UUID id = claims.submit(actor, body.policyId(), body.incidentDate(), body.description()).id();
        return ResponseEntity.created(URI.create("/api/claimant/claims/" + id)).body(queries.claimantClaim(actor, id));
    }

    @GetMapping
    public PageResponse<ClaimantClaimSummary> myClaims(Actor actor,
                                                       @RequestParam(defaultValue = "0") @Min(0) int page,
                                                       @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return queries.claimantClaims(actor, page, size);
    }

    @GetMapping("/{id}")
    public ClaimantClaimDetail myClaim(Actor actor, @PathVariable UUID id) {
        return queries.claimantClaim(actor, id);
    }

    @PostMapping(path = "/{id}/info-answer", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ClaimantClaimDetail answerInfo(Actor actor, @PathVariable UUID id,
                                          @Valid @RequestBody Requests.AnswerInfo body) {
        claims.answerInfo(actor, id, body.answer());
        return queries.claimantClaim(actor, id);
    }

    @PostMapping(path = "/{id}/withdraw", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ClaimantClaimDetail withdraw(Actor actor, @PathVariable UUID id, @Valid @RequestBody Requests.Note body) {
        claims.withdraw(actor, id, body.note());
        return queries.claimantClaim(actor, id);
    }
}
