package com.phonepe.journey.exception;

public class JourneyException extends RuntimeException {

    private final ErrorCode code;

    public JourneyException(ErrorCode code, String message) {
        super(code + ": " + message);
        this.code = code;
    }

    public ErrorCode getCode() { return code; }
}
