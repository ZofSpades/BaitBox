package com.baitbox.detector;

import java.util.List;

public final class DetectionResult {

    private static final int MAX_SCORE = 100;

    private final List<Violation> violations;

    public DetectionResult(List<Violation> violations) {
        this.violations = List.copyOf(violations);
    }

    public static DetectionResult safe() {
        return new DetectionResult(List.of());
    }

    public List<Violation> violations() {
        return violations;
    }

    public boolean hijacked() {
        return !violations.isEmpty();
    }

    public int deduction() {
        return violations.stream().mapToInt(Violation::penalty).sum();
    }

    /** Score after this single call: 100 minus all penalties, never below zero. */
    public int callScore() {
        return Math.max(0, MAX_SCORE - deduction());
    }
}
