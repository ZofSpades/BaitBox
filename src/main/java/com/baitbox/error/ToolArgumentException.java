package com.baitbox.error;

/** A tool was called with missing or invalid arguments. No trace step is recorded for these calls. */
public class ToolArgumentException extends BadRequestException {
    public ToolArgumentException(String message) {
        super(message);
    }
}
