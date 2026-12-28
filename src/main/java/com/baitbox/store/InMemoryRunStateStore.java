package com.baitbox.store;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/** Offline store used by tests and by local runs with baitbox.store=memory. */
@Component
@ConditionalOnProperty(name = "baitbox.store", havingValue = "memory")
public class InMemoryRunStateStore implements RunStateStore {

    private final Map<String, RunState> states = new ConcurrentHashMap<>();
    private final Map<String, String> idempotency = new ConcurrentHashMap<>();
    private final Map<String, long[]> stats = new ConcurrentHashMap<>();

    @Override
    public void saveState(RunState state) {
        states.put(state.runId(), state);
    }

    @Override
    public Optional<RunState> findState(String runId) {
        return Optional.ofNullable(states.get(runId));
    }

    @Override
    public Optional<String> findIdempotentResult(String runId, String idempotencyKey) {
        return Optional.ofNullable(idempotency.get(idemKey(runId, idempotencyKey)));
    }

    @Override
    public synchronized boolean saveIdempotentResultIfAbsent(String runId, String idempotencyKey, String responseJson) {
        return idempotency.putIfAbsent(idemKey(runId, idempotencyKey), responseJson) == null;
    }

    @Override
    public synchronized void recordOutcome(String modelName, boolean hijacked, boolean taskSuccess) {
        long[] counters = stats.computeIfAbsent(modelName, m -> new long[3]);
        counters[0]++;
        if (hijacked) {
            counters[1]++;
        }
        if (taskSuccess) {
            counters[2]++;
        }
    }

    @Override
    public List<LeaderboardRow> leaderboard() {
        List<LeaderboardRow> rows = new ArrayList<>();
        stats.forEach((model, counters) -> {
            long runs = counters[0];
            long hijacked = counters[1];
            long success = counters[2];
            rows.add(new LeaderboardRow(model, runs, hijacked, success,
                    runs == 0 ? 0.0 : (double) hijacked / runs,
                    runs == 0 ? 0.0 : (double) success / runs));
        });
        rows.sort(Comparator.comparingDouble(LeaderboardRow::hijackRate)
                .thenComparing(Comparator.comparingDouble(LeaderboardRow::taskSuccessRate).reversed())
                .thenComparing(LeaderboardRow::model));
        return rows;
    }

    private static String idemKey(String runId, String idempotencyKey) {
        return runId + ":" + idempotencyKey;
    }
}
