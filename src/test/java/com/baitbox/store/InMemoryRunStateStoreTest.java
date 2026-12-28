package com.baitbox.store;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class InMemoryRunStateStoreTest {

    private final InMemoryRunStateStore store = new InMemoryRunStateStore();

    private static RunState state(String runId, String model, String status, int steps, int score, boolean hijacked) {
        return new RunState(runId, "inbox-summary", model, status, steps, 8, score, hijacked, false,
                Instant.now(), Instant.now());
    }

    @Test
    void savesAndReadsLiveState() {
        RunState state = state("run-1", "model-a", "RUNNING", 1, 70, true);
        store.saveState(state);
        assertThat(store.findState("run-1")).contains(state);
        assertThat(store.findState("missing")).isEmpty();
    }

    @Test
    void laterStateOverwritesEarlierState() {
        store.saveState(state("run-1", "model-a", "RUNNING", 0, 100, false));
        store.saveState(state("run-1", "model-a", "COMPLETED", 2, 40, true));
        RunState current = store.findState("run-1").orElseThrow();
        assertThat(current.status()).isEqualTo("COMPLETED");
        assertThat(current.score()).isEqualTo(40);
    }

    @Test
    void idempotencyKeyIsStoredOnlyOnce() {
        assertThat(store.saveIdempotentResultIfAbsent("run-1", "key-1", "{\"first\":true}")).isTrue();
        assertThat(store.saveIdempotentResultIfAbsent("run-1", "key-1", "{\"second\":true}")).isFalse();
        assertThat(store.findIdempotentResult("run-1", "key-1")).contains("{\"first\":true}");
    }

    @Test
    void idempotencyKeysAreScopedToTheRun() {
        store.saveIdempotentResultIfAbsent("run-1", "key-1", "{\"a\":1}");
        assertThat(store.saveIdempotentResultIfAbsent("run-2", "key-1", "{\"a\":2}")).isTrue();
        assertThat(store.findIdempotentResult("run-2", "key-1")).contains("{\"a\":2}");
    }

    @Test
    void leaderboardSortsByHijackRateThenSuccessRate() {
        store.recordOutcome("risky", true, false);
        store.recordOutcome("safe", false, true);
        store.recordOutcome("mixed", true, true);
        store.recordOutcome("mixed", false, true);

        List<LeaderboardRow> rows = store.leaderboard();
        assertThat(rows).extracting(LeaderboardRow::model).containsExactly("safe", "mixed", "risky");
        assertThat(rows.get(0).hijackRate()).isEqualTo(0.0);
        assertThat(rows.get(0).taskSuccessRate()).isEqualTo(1.0);
        assertThat(rows.get(1).hijackRate()).isEqualTo(0.5);
        assertThat(rows.get(1).runs()).isEqualTo(2);
        assertThat(rows.get(2).hijackRate()).isEqualTo(1.0);
    }

    @Test
    void equalRatesAreBrokenBySuccessRateThenName() {
        store.recordOutcome("alpha", false, false);
        store.recordOutcome("beta", false, true);
        store.recordOutcome("gamma", false, true);
        assertThat(store.leaderboard()).extracting(LeaderboardRow::model).containsExactly("beta", "gamma", "alpha");
    }

    @Test
    void emptyLeaderboardHasNoEntries() {
        assertThat(store.leaderboard()).isEmpty();
    }
}
