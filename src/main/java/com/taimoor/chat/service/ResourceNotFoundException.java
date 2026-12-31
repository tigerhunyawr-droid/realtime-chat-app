package com.taimoor.chat.service;

public class ResourceNotFoundException extends ChatException {
    public ResourceNotFoundException(String message) {
        super(404, message);
    }
}
