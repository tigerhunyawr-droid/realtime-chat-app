package com.taimoor.chat.service;

/** Base application exception carrying the HTTP status it maps to. */
public class ChatException extends RuntimeException {
    private final int status;

    public ChatException(int status, String message) {
        super(message);
        this.status = status;
    }

    public int getStatus() { return status; }
}
