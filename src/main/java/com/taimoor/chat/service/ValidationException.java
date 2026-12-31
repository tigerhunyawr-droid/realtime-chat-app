package com.taimoor.chat.service;

public class ValidationException extends ChatException {
    public ValidationException(String message) {
        super(400, message);
    }
}
