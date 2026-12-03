package com.claimsplatform.claims.claim;

/** Things a user can do that change a claim's status. Which moves are allowed lives in {@link ClaimStateMachine}. */
public enum ClaimAction {
    SUBMIT,
    PICK_UP,
    REQUEST_INFO,
    ANSWER_INFO,
    APPROVE,
    DECLINE,
    CLOSE,
    WITHDRAW
}
