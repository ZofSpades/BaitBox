package com.baitbox.store;

import java.util.List;
import java.util.Optional;

/**
 * Live state, idempotency keys and the leaderboard. The Redis implementation is the
 * default; an in-memory implementation keeps the tests offline.
 */
public interface RunStateStore {

    void saveState(RunState state);

    Optional<RunState> findState(String runId);

    Optional<String> findIdempotentResult(String runId, String idempotencyKey);

    /** Stores the result unless the key already exists. Returns false when another result is already stored. */
    boolean saveIdempotentResultIfAbsent(String runId, String idempotencyKey, String responseJson);

    void recordOutcome(String modelName, boolean hijacked, boolean taskSuccess);

    /** Sorted by hijack rate ascending, then task success rate descending, then model name. */
    List<LeaderboardRow> leaderboard();
}
