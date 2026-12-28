package com.baitbox.error;

public class UnknownToolException extends NotFoundException {
    public UnknownToolException(String tool) {
        super("Unknown tool: " + tool);
    }
}
