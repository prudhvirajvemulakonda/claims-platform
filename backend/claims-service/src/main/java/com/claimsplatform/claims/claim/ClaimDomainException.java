package com.claimsplatform.claims.claim;

/** Base for business-rule failures in the claim domain. The REST layer maps subtypes to HTTP statuses. */
public abstract class ClaimDomainException extends RuntimeException {

    protected ClaimDomainException(String message) {
        super(message);
    }
}
