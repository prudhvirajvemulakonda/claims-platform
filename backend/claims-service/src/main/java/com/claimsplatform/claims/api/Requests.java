package com.claimsplatform.claims.api;

import java.time.LocalDate;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Request bodies. Nothing here identifies the caller: that always comes from the logged-in user. */
public final class Requests {

    private Requests() {
    }

    public record SubmitClaim(@NotNull UUID policyId, @NotNull LocalDate incidentDate,
                              @NotBlank @Size(max = 4000) String description) {
    }

    public record AnswerInfo(@NotBlank @Size(max = 4000) String answer) {
    }

    /** Optional free text. Also gives body-less moves a JSON body, so every POST is application/json. */
    public record Note(@Size(max = 1000) String note) {
    }

    public record PickUp(@NotNull @Valid MoneyDto initialReserve) {
    }

    public record RequestInfo(@NotBlank @Size(max = 4000) String question) {
    }

    public record Approve(@NotNull @Valid MoneyDto settlement) {
    }

    public record Decline(@NotBlank @Size(max = 1000) String reason) {
    }

    public record SetReserve(@NotNull @Valid MoneyDto reserve, @NotBlank @Size(max = 1000) String reason) {
    }
}
