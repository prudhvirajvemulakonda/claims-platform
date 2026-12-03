package com.claimsplatform.claims.claim;

/** The actor may not do this: wrong role, someone else's claim, or not the assigned officer. */
public class ActionNotPermittedException extends ClaimDomainException {

    public ActionNotPermittedException(String message) {
        super(message);
    }
}
