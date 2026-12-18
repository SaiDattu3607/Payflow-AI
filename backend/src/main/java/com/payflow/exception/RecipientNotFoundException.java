package com.payflow.exception;

public class RecipientNotFoundException extends RuntimeException {

    public RecipientNotFoundException() {
        super("Recipient was not found");
    }
}
