package com.claimsplatform.claims.claim;

public enum ClaimEventType {
    CLAIM_SUBMITTED,
    CLAIM_PICKED_UP,
    INFO_REQUESTED,
    INFO_PROVIDED,
    CLAIM_APPROVED,
    CLAIM_DECLINED,
    CLAIM_CLOSED,
    CLAIM_WITHDRAWN,
    RESERVE_ADJUSTED;

    static ClaimEventType forAction(ClaimAction action) {
        return switch (action) {
            case SUBMIT -> CLAIM_SUBMITTED;
            case PICK_UP -> CLAIM_PICKED_UP;
            case REQUEST_INFO -> INFO_REQUESTED;
            case ANSWER_INFO -> INFO_PROVIDED;
            case APPROVE -> CLAIM_APPROVED;
            case DECLINE -> CLAIM_DECLINED;
            case CLOSE -> CLAIM_CLOSED;
            case WITHDRAW -> CLAIM_WITHDRAWN;
        };
    }
}
