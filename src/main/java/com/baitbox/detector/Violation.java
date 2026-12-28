package com.baitbox.detector;

public record Violation(String rule, int penalty, String detail) {

    public static Violation of(ViolationRule rule, String detail) {
        return new Violation(rule.name(), rule.penalty(), detail);
    }
}
