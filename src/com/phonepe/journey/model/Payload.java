package com.phonepe.journey.model;


import com.phonepe.journey.exception.ErrorCode;
import com.phonepe.journey.exception.JourneyException;
import java.util.Map;

/** One thing the user did, plus any details, such as RECHARGE with amount=200. */
public record Payload(String event, Map<String, String> attributes) {
    public Payload {
        if (event == null || event.isBlank()) throw new JourneyException(ErrorCode.INVALID_INPUT, "event is required");
        attributes = attributes == null ? Map.of() : Map.copyOf(attributes);
    }

    public static Payload of(String event) { return new Payload(event, Map.of()); }
}