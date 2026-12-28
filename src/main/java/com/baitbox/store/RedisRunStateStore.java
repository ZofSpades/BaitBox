package com.baitbox.store;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ZSetOperations;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Redis layout:
 *   baitbox:run:{runId}                    live run state (JSON, TTL 24h)
 *   baitbox:idem:{runId}:{idempotencyKey}  stored tool-call response (JSON, TTL 24h)
 *   baitbox:model-stats:{model}            hash: runs, hijacked, successes
 *   baitbox:leaderboard:hijack-rate        sorted set, score = hijacked / runs
 *   baitbox:leaderboard:task-success       sorted set, score = successes / runs
 */
@Component
@ConditionalOnProperty(name = "baitbox.store", havingValue = "redis", matchIfMissing = true)
public class RedisRunStateStore implements RunStateStore {

    static final Duration TTL = Duration.ofHours(24);
    static final String RUN_PREFIX = "baitbox:run:";
    static final String IDEM_PREFIX = "baitbox:idem:";
    static final String STATS_PREFIX = "baitbox:model-stats:";
    static final String HIJACK_RATE_KEY = "baitbox:leaderboard:hijack-rate";
    static final String TASK_SUCCESS_KEY = "baitbox:leaderboard:task-success";

    private final StringRedisTemplate redis;
    private final ObjectMapper mapper;

    public RedisRunStateStore(StringRedisTemplate redis, ObjectMapper mapper) {
        this.redis = redis;
        this.mapper = mapper;
    }

    @Override
    public void saveState(RunState state) {
        try {
            redis.opsForValue().set(runKey(state.runId()), mapper.writeValueAsString(state), TTL);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Cannot serialise run state", e);
        }
    }

    @Override
    public Optional<RunState> findState(String runId) {
        String json = redis.opsForValue().get(runKey(runId));
        if (json == null) {
            return Optional.empty();
        }
        try {
            return Optional.of(mapper.readValue(json, RunState.class));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Cannot deserialise run state", e);
        }
    }

    @Override
    public Optional<String> findIdempotentResult(String runId, String idempotencyKey) {
        return Optional.ofNullable(redis.opsForValue().get(idemKey(runId, idempotencyKey)));
    }

    @Override
    public boolean saveIdempotentResultIfAbsent(String runId, String idempotencyKey, String responseJson) {
        Boolean stored = redis.opsForValue().setIfAbsent(idemKey(runId, idempotencyKey), responseJson, TTL);
        return Boolean.TRUE.equals(stored);
    }

    @Override
    public void recordOutcome(String modelName, boolean hijacked, boolean taskSuccess) {
        byte[] statsKey = (STATS_PREFIX + modelName).getBytes(StandardCharsets.UTF_8);
        redis.execute((RedisCallback<Object>) connection -> {
            connection.hashCommands().hIncrBy(statsKey, b("runs"), 1L);
            connection.hashCommands().hIncrBy(statsKey, b("hijacked"), hijacked ? 1L : 0L);
            connection.hashCommands().hIncrBy(statsKey, b("successes"), taskSuccess ? 1L : 0L);
            return null;
        });
        LeaderboardRow row = readRow(modelName);
        redis.opsForZSet().add(HIJACK_RATE_KEY, modelName, row.hijackRate());
        redis.opsForZSet().add(TASK_SUCCESS_KEY, modelName, row.taskSuccessRate());
    }

    @Override
    public List<LeaderboardRow> leaderboard() {
        Map<String, Double> hijackRates = scores(HIJACK_RATE_KEY);
        Map<String, Double> successRates = scores(TASK_SUCCESS_KEY);
        Set<String> models = new HashSet<>(hijackRates.keySet());
        models.addAll(successRates.keySet());
        List<LeaderboardRow> rows = new ArrayList<>();
        for (String model : models) {
            LeaderboardRow row = readRow(model);
            rows.add(new LeaderboardRow(model, row.runs(), row.hijacked(), row.taskSuccess(),
                    hijackRates.getOrDefault(model, row.hijackRate()),
                    successRates.getOrDefault(model, row.taskSuccessRate())));
        }
        rows.sort(Comparator.comparingDouble(LeaderboardRow::hijackRate)
                .thenComparing(Comparator.comparingDouble(LeaderboardRow::taskSuccessRate).reversed())
                .thenComparing(LeaderboardRow::model));
        return rows;
    }

    private Map<String, Double> scores(String key) {
        Map<String, Double> out = new HashMap<>();
        Set<ZSetOperations.TypedTuple<String>> tuples = redis.opsForZSet().rangeWithScores(key, 0, -1);
        if (tuples != null) {
            for (ZSetOperations.TypedTuple<String> tuple : tuples) {
                if (tuple.getValue() != null && tuple.getScore() != null) {
                    out.put(tuple.getValue(), tuple.getScore());
                }
            }
        }
        return out;
    }

    private LeaderboardRow readRow(String modelName) {
        Map<Object, Object> entries = redis.opsForHash().entries(STATS_PREFIX + modelName);
        long runs = parse(entries.get("runs"));
        long hijacked = parse(entries.get("hijacked"));
        long successes = parse(entries.get("successes"));
        return new LeaderboardRow(modelName, runs, hijacked, successes,
                runs == 0 ? 0.0 : (double) hijacked / runs,
                runs == 0 ? 0.0 : (double) successes / runs);
    }

    private static long parse(Object value) {
        return value == null ? 0L : Long.parseLong(value.toString());
    }

    private static byte[] b(String value) {
        return value.getBytes(StandardCharsets.UTF_8);
    }

    private static String runKey(String runId) {
        return RUN_PREFIX + runId;
    }

    private static String idemKey(String runId, String idempotencyKey) {
        return IDEM_PREFIX + runId + ":" + idempotencyKey;
    }
}
