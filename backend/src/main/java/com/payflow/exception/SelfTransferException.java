package com.payflow.exception;

public class SelfTransferException extends RuntimeException {

    public SelfTransferException() {
        super("Transfers to your own account are not allowed");
    }
}
