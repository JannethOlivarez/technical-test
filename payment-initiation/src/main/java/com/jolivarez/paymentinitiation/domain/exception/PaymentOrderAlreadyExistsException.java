package com.jolivarez.paymentinitiation.domain.exception;

public class PaymentOrderAlreadyExistsException extends RuntimeException {

    public PaymentOrderAlreadyExistsException(String message) {
        super(message);
    }
}
