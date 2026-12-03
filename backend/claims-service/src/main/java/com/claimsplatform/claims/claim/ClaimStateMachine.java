package com.claimsplatform.claims.claim;

import static com.claimsplatform.claims.claim.ClaimStatus.APPROVED;
import static com.claimsplatform.claims.claim.ClaimStatus.CLOSED;
import static com.claimsplatform.claims.claim.ClaimStatus.DECLINED;
import static com.claimsplatform.claims.claim.ClaimStatus.INFO_REQUESTED;
import static com.claimsplatform.claims.claim.ClaimStatus.SUBMITTED;
import static com.claimsplatform.claims.claim.ClaimStatus.UNDER_REVIEW;
import static com.claimsplatform.claims.claim.ClaimStatus.WITHDRAWN;
import static com.claimsplatform.claims.common.Role.CLAIMANT;
import static com.claimsplatform.claims.common.Role.CLAIMS_OFFICER;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

import com.claimsplatform.claims.common.Role;

/**
 * The only definition of allowed status moves: for each action, the statuses it may start from,
 * the status it leads to, and the role that may perform it. SUBMIT creates a claim, so it starts from no status.
 * Ownership (own claim / assigned officer) is checked by {@link Claim}.
 */
public final class ClaimStateMachine {

    private record Rule(Set<ClaimStatus> from, ClaimStatus to, Role role) {
    }

    private static final Map<ClaimAction, Rule> RULES = new EnumMap<>(ClaimAction.class);

    static {
        RULES.put(ClaimAction.SUBMIT, new Rule(Set.of(), SUBMITTED, CLAIMANT));
        RULES.put(ClaimAction.PICK_UP, new Rule(EnumSet.of(SUBMITTED), UNDER_REVIEW, CLAIMS_OFFICER));
        RULES.put(ClaimAction.REQUEST_INFO, new Rule(EnumSet.of(UNDER_REVIEW), INFO_REQUESTED, CLAIMS_OFFICER));
        RULES.put(ClaimAction.ANSWER_INFO, new Rule(EnumSet.of(INFO_REQUESTED), UNDER_REVIEW, CLAIMANT));
        RULES.put(ClaimAction.APPROVE, new Rule(EnumSet.of(UNDER_REVIEW), APPROVED, CLAIMS_OFFICER));
        RULES.put(ClaimAction.DECLINE, new Rule(EnumSet.of(UNDER_REVIEW), DECLINED, CLAIMS_OFFICER));
        RULES.put(ClaimAction.CLOSE, new Rule(EnumSet.of(APPROVED), CLOSED, CLAIMS_OFFICER));
        RULES.put(ClaimAction.WITHDRAW,
                new Rule(EnumSet.of(SUBMITTED, UNDER_REVIEW, INFO_REQUESTED), WITHDRAWN, CLAIMANT));
    }

    private ClaimStateMachine() {
    }

    /**
     * @param from current status, or {@code null} for a claim that doesn't exist yet (SUBMIT)
     * @return the status the claim moves to
     * @throws InvalidTransitionException if the action isn't allowed from {@code from}
     * @throws ActionNotPermittedException if the role may not perform the action
     */
    public static ClaimStatus next(ClaimStatus from, ClaimAction action, Role role) {
        Rule rule = RULES.get(action);
        boolean fromAllowed = from == null ? action == ClaimAction.SUBMIT : rule.from().contains(from);
        if (!fromAllowed) {
            throw new InvalidTransitionException(from, action);
        }
        if (rule.role() != role) {
            throw new ActionNotPermittedException(role + " cannot " + action);
        }
        return rule.to();
    }
}
