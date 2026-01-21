package com.jolivarez.paymentinitiation.domain.model;

import java.util.Objects;
import java.util.regex.Pattern;

public final class AccountReference {


    private final String iban;
    private static final Pattern IBAN_PATTERN = Pattern.compile("^[A-Z]{2}[0-9]{2}[A-Z0-9]{9,30}$");

    private AccountReference(String iban) {
        this.iban = iban;
    }

    public static AccountReference of(String iban) {
        Objects.requireNonNull(iban, "iban");
        var trimmed = iban.trim();
        if (trimmed.isEmpty()) {
            throw new IllegalArgumentException("IBAN must not be blank");
        }

        if (!IBAN_PATTERN.matcher(trimmed).matches()) {
            throw new IllegalArgumentException("IBAN format is invalid");
        }

        return new AccountReference(trimmed);
    }

    public String iban() {
        return iban;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof AccountReference that)) {
            return false;
        }
        return iban.equals(that.iban);
    }

    @Override
    public int hashCode() {
        return Objects.hash(iban);
    }

    @Override
    public String toString() {
        return "AccountReference{" + "iban='" + iban + '\'' + '}';
    }
}
