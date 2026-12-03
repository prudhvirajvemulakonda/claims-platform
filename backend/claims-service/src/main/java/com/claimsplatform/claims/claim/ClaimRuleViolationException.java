package com.claimsplatform.claims.claim;

/** Input breaks a business rule, e.g. a non-positive reserve or an amount in the wrong currency. */
public class ClaimRuleViolationException extends ClaimDomainException {

    public ClaimRuleViolationException(String message) {
        super(message);
    }
}
