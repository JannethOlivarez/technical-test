package com.jolivarez.paymentinitiation.domain.model;

import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

public record PaymentOrder(
        String id,
        String externalReference,
        AccountReference debtorAccount,
        AccountReference creditorAccount,
        Money instructedAmount,
        String remittanceInformation,
        LocalDate requestedExecutionDate,
        PaymentOrderStatus status,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt,
        String idempotencyKey
) {

    public PaymentOrder {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(externalReference, "externalReference");
        Objects.requireNonNull(debtorAccount, "debtorAccount");
        Objects.requireNonNull(creditorAccount, "creditorAccount");
        Objects.requireNonNull(instructedAmount, "instructedAmount");
        Objects.requireNonNull(requestedExecutionDate, "requestedExecutionDate");
        Objects.requireNonNull(status, "status");
        Objects.requireNonNull(createdAt, "createdAt");
        Objects.requireNonNull(updatedAt, "updatedAt");
        if (remittanceInformation != null && remittanceInformation.isBlank()) {
            throw new IllegalArgumentException("remittanceInformation must not be blank");
        }
        if (idempotencyKey != null && idempotencyKey.isBlank()) {
            throw new IllegalArgumentException("idempotencyKey must not be blank");
        }
    }

    public static PaymentOrder initiate(
            String externalReference,
            AccountReference debtorAccount,
            AccountReference creditorAccount,
            Money instructedAmount,
            Optional<String> remittanceInformation,
            LocalDate requestedExecutionDate,
            Clock clock,
            Optional<String> idempotencyKey
    ) {
        Objects.requireNonNull(clock, "clock");
        Objects.requireNonNull(idempotencyKey, "idempotencyKey");
        OffsetDateTime now = OffsetDateTime.now(clock);
        return new PaymentOrder(
                generateId(),
                externalReference,
                debtorAccount,
                creditorAccount,
                instructedAmount,
                remittanceInformation.filter(s -> !s.isBlank()).orElse(null),
                requestedExecutionDate,
                PaymentOrderStatus.RECEIVED,
                now,
                now,
                idempotencyKey.filter(s -> !s.isBlank()).orElse(null)
        );
    }

    public static PaymentOrder restore(
            String id,
            String externalReference,
            AccountReference debtorAccount,
            AccountReference creditorAccount,
            Money instructedAmount,
            String remittanceInformation,
            LocalDate requestedExecutionDate,
            PaymentOrderStatus status,
            OffsetDateTime createdAt,
            OffsetDateTime updatedAt,
            String idempotencyKey
    ) {
        return new PaymentOrder(
                id,
                externalReference,
                debtorAccount,
                creditorAccount,
                instructedAmount,
                remittanceInformation,
                requestedExecutionDate,
                status,
                createdAt,
                updatedAt,
                idempotencyKey
        );
    }

    public PaymentOrder withStatus(PaymentOrderStatus newStatus, Clock clock) {
        Objects.requireNonNull(newStatus, "newStatus");
        Objects.requireNonNull(clock, "clock");
        return new PaymentOrder(
                id,
                externalReference,
                debtorAccount,
                creditorAccount,
                instructedAmount,
                remittanceInformation,
                requestedExecutionDate,
                newStatus,
                createdAt,
                OffsetDateTime.now(clock),
                idempotencyKey
        );
    }

    public Optional<String> remittanceInformationOptional() {
        return Optional.ofNullable(remittanceInformation);
    }

    public Optional<String> idempotencyKeyOptional() {
        return Optional.ofNullable(idempotencyKey);
    }

    private static String generateId() {
        return "PO-" + UUID.randomUUID();
    }
}
