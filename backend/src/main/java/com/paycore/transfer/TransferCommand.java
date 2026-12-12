package com.paycore.transfer;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record TransferCommand(
        @NotNull Long fromAccountId,
        @NotNull @Pattern(regexp = "\\d{20}", message = "номер счёта — 20 цифр") String toAccountNumber,
        @Positive long amountMinor,
        @Size(max = 140) String description) {}
