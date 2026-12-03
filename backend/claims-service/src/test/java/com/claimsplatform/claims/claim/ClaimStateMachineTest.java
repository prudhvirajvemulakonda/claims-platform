package com.claimsplatform.claims.claim;

import static com.claimsplatform.claims.claim.ClaimAction.ANSWER_INFO;
import static com.claimsplatform.claims.claim.ClaimAction.APPROVE;
import static com.claimsplatform.claims.claim.ClaimAction.CLOSE;
import static com.claimsplatform.claims.claim.ClaimAction.DECLINE;
import static com.claimsplatform.claims.claim.ClaimAction.PICK_UP;
import static com.claimsplatform.claims.claim.ClaimAction.REQUEST_INFO;
import static com.claimsplatform.claims.claim.ClaimAction.SUBMIT;
import static com.claimsplatform.claims.claim.ClaimAction.WITHDRAW;
import static com.claimsplatform.claims.claim.ClaimStatus.APPROVED;
import static com.claimsplatform.claims.claim.ClaimStatus.CLOSED;
import static com.claimsplatform.claims.claim.ClaimStatus.DECLINED;
import static com.claimsplatform.claims.claim.ClaimStatus.INFO_REQUESTED;
import static com.claimsplatform.claims.claim.ClaimStatus.SUBMITTED;
import static com.claimsplatform.claims.claim.ClaimStatus.UNDER_REVIEW;
import static com.claimsplatform.claims.claim.ClaimStatus.WITHDRAWN;
import static com.claimsplatform.claims.common.Role.CLAIMANT;
import static com.claimsplatform.claims.common.Role.CLAIMS_OFFICER;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

import com.claimsplatform.claims.common.Role;

class ClaimStateMachineTest {

    record Move(ClaimStatus from, ClaimAction action, Role role, ClaimStatus to) {
    }

    /** Expected moves, written out independently of the production table. */
    static final List<Move> ALLOWED = List.of(
            new Move(null, SUBMIT, CLAIMANT, SUBMITTED),
            new Move(SUBMITTED, PICK_UP, CLAIMS_OFFICER, UNDER_REVIEW),
            new Move(UNDER_REVIEW, REQUEST_INFO, CLAIMS_OFFICER, INFO_REQUESTED),
            new Move(INFO_REQUESTED, ANSWER_INFO, CLAIMANT, UNDER_REVIEW),
            new Move(UNDER_REVIEW, APPROVE, CLAIMS_OFFICER, APPROVED),
            new Move(UNDER_REVIEW, DECLINE, CLAIMS_OFFICER, DECLINED),
            new Move(APPROVED, CLOSE, CLAIMS_OFFICER, CLOSED),
            new Move(SUBMITTED, WITHDRAW, CLAIMANT, WITHDRAWN),
            new Move(UNDER_REVIEW, WITHDRAW, CLAIMANT, WITHDRAWN),
            new Move(INFO_REQUESTED, WITHDRAW, CLAIMANT, WITHDRAWN));

    static Stream<Move> allowedMoves() {
        return ALLOWED.stream();
    }

    static Stream<Arguments> everyOtherCombination() {
        List<ClaimStatus> froms = new ArrayList<>(Arrays.asList(ClaimStatus.values()));
        froms.add(null);
        List<Arguments> rejected = new ArrayList<>();
        for (ClaimStatus from : froms) {
            for (ClaimAction action : ClaimAction.values()) {
                for (Role role : Role.values()) {
                    boolean allowed = ALLOWED.stream()
                            .anyMatch(m -> m.from() == from && m.action() == action && m.role() == role);
                    if (!allowed) {
                        rejected.add(Arguments.of(from, action, role));
                    }
                }
            }
        }
        return rejected.stream();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("allowedMoves")
    void allowedMoveReachesExpectedStatus(Move move) {
        assertThat(ClaimStateMachine.next(move.from(), move.action(), move.role())).isEqualTo(move.to());
    }

    @ParameterizedTest(name = "{0} --{1}--> as {2} is rejected")
    @MethodSource("everyOtherCombination")
    void everyOtherCombinationIsRejected(ClaimStatus from, ClaimAction action, Role role) {
        assertThatThrownBy(() -> ClaimStateMachine.next(from, action, role))
                .isInstanceOf(ClaimDomainException.class);
    }

    @ParameterizedTest
    @EnumSource(value = ClaimStatus.class, names = {"DECLINED", "CLOSED", "WITHDRAWN"})
    void terminalStatusesHaveNoMoves(ClaimStatus terminal) {
        for (ClaimAction action : ClaimAction.values()) {
            for (Role role : Role.values()) {
                assertThatThrownBy(() -> ClaimStateMachine.next(terminal, action, role))
                        .isInstanceOf(InvalidTransitionException.class);
            }
        }
    }

    @Test
    void wrongRoleIsNotPermitted() {
        assertThatThrownBy(() -> ClaimStateMachine.next(UNDER_REVIEW, APPROVE, CLAIMANT))
                .isInstanceOf(ActionNotPermittedException.class);
        assertThatThrownBy(() -> ClaimStateMachine.next(null, SUBMIT, CLAIMS_OFFICER))
                .isInstanceOf(ActionNotPermittedException.class);
    }

    @Test
    void wrongStatusIsInvalidTransition() {
        assertThatThrownBy(() -> ClaimStateMachine.next(SUBMITTED, APPROVE, CLAIMS_OFFICER))
                .isInstanceOf(InvalidTransitionException.class);
        assertThatThrownBy(() -> ClaimStateMachine.next(SUBMITTED, SUBMIT, CLAIMANT))
                .isInstanceOf(InvalidTransitionException.class);
    }
}
