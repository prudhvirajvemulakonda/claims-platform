package com.claimsplatform.claims.claim;

/** The action is not allowed from the claim's current status. */
public class InvalidTransitionException extends ClaimDomainException {

    public InvalidTransitionException(ClaimStatus from, ClaimAction action) {
        super("Cannot " + action + " a claim in status " + (from == null ? "<new>" : from));
    }
}
