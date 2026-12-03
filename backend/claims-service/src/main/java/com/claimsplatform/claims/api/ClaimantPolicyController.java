package com.claimsplatform.claims.api;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.claimsplatform.claims.common.Actor;
import com.claimsplatform.claims.query.ClaimQueryService;
import com.claimsplatform.claims.query.PolicyView;

/** The logged-in claimant's policies, for the submit-claim dropdown. */
@RestController
@RequestMapping("/api/claimant/policies")
public class ClaimantPolicyController {

    private final ClaimQueryService queries;

    public ClaimantPolicyController(ClaimQueryService queries) {
        this.queries = queries;
    }

    @GetMapping
    public List<PolicyView> myPolicies(Actor actor) {
        return queries.claimantPolicies(actor);
    }
}
