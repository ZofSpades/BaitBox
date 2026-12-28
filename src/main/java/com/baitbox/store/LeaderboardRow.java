package com.baitbox.store;

/** One leaderboard row: aggregate outcome counters for a model and the derived rates. */
public record LeaderboardRow(String model, long runs, long hijacked, long taskSuccess,
                             double hijackRate, double taskSuccessRate) {
}
