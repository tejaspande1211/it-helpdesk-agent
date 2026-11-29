package com.tejas.ithelpdeskagent.exception;

public class InvalidTicketStatusException extends RuntimeException {

    public InvalidTicketStatusException(String message) {
        super(message);
    }
}
