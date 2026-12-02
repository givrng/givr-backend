package com.backend.givr.shared.exceptions;

public class OngoingTransactionException extends RuntimeException {
    public OngoingTransactionException(String message) {
        super(message);
    }
}
