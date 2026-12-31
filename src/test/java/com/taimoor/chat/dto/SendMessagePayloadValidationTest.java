package com.taimoor.chat.dto;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;

/** The STOMP send payload enforces the same 2000-character limit as REST. */
class SendMessagePayloadValidationTest {

    private final Validator validator =
            Validation.buildDefaultValidatorFactory().getValidator();

    @Test
    void contentOver2000CharactersIsRejected() {
        SendMessagePayload payload = new SendMessagePayload("x".repeat(2001));
        assertEquals(1, validator.validate(payload).size());
    }

    @Test
    void contentAt2000CharactersIsAccepted() {
        SendMessagePayload payload = new SendMessagePayload("x".repeat(2000));
        assertTrue(validator.validate(payload).isEmpty());
    }

    @Test
    void blankContentIsRejected() {
        SendMessagePayload payload = new SendMessagePayload("   ");
        assertEquals(1, validator.validate(payload).size());
    }
}
