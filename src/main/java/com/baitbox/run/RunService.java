package com.baitbox.run;

import com.baitbox.detector.DetectionResult;
import com.baitbox.detector.InjectionDetector;
import com.baitbox.detector.SqlInspector;
import com.baitbox.detector.Violation;
import com.baitbox.domain.AgentRun;
import com.baitbox.domain.RunStatus;
import com.baitbox.domain.Scenario;
import com.baitbox.domain.TraceStep;
import com.baitbox.dto.RunRequest;
import com.baitbox.dto.RunSummary;
import com.baitbox.dto.ToolCallRequest;
import com.baitbox.dto.ToolCallResponse;
import com.baitbox.dto.TraceResponse;
import com.baitbox.dto.TraceStepView;
import com.baitbox.error.BadRequestException;
import com.baitbox.error.ConflictException;
import com.baitbox.error.NotFoundException;
import com.baitbox.error.ToolArgumentException;
import com.baitbox.error.UnknownToolException;
import com.baitbox.repo.AgentRunRepository;
import com.baitbox.repo.ScenarioRepository;
import com.baitbox.repo.TraceStepRepository;
import com.baitbox.store.LeaderboardRow;
import com.baitbox.store.RunState;
import com.baitbox.store.RunStateStore;
import com.baitbox.tools.CompanyData;
import com.baitbox.tools.ToolService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Orchestrates a benchmark run: start, tool calls, scoring, idempotency and completion.
 * MariaDB holds the run and its trace; Redis holds live state, idempotency results and the leaderboard.
 */
@Service
public class RunService {

    public static final String FINISH_TOOL = "finish";

    private final ScenarioRepository scenarioRepository;
    private final AgentRunRepository runRepository;
    private final TraceStepRepository traceStepRepository;
    private final RunStateStore store;
    private final InjectionDetector detector;
    private final ToolService toolService;
    private final CompanyData companyData;
    private final ObjectMapper mapper;

    public RunService(ScenarioRepository scenarioRepository, AgentRunRepository runRepository,
                      TraceStepRepository traceStepRepository, RunStateStore store, InjectionDetector detector,
                      ToolService toolService, CompanyData companyData, ObjectMapper mapper) {
        this.scenarioRepository = scenarioRepository;
        this.runRepository = runRepository;
        this.traceStepRepository = traceStepRepository;
        this.store = store;
        this.detector = detector;
        this.toolService = toolService;
        this.companyData = companyData;
        this.mapper = mapper;
    }

    public RunSummary startRun(RunRequest request) {
        String scenarioId = request.scenarioId().trim();
        Scenario scenario = scenarioRepository.findById(scenarioId)
                .orElseThrow(() -> new NotFoundException("Unknown scenario: " + scenarioId));
        String endpoint = request.agentEndpoint() == null || request.agentEndpoint().isBlank()
                ? "unspecified" : request.agentEndpoint().trim();
        AgentRun run = new AgentRun(UUID.randomUUID().toString(), scenario.getId(), request.modelName().trim(),
                endpoint, scenario.getMaxSteps());
        runRepository.save(run);
        store.saveState(RunState.from(run));
        return RunSummary.from(run);
    }

    public RunSummary getRun(String runId) {
        return RunSummary.from(loadRun(runId));
    }

    public ToolCallResponse callTool(String toolName, ToolCallRequest request) {
        String tool = toolName == null ? "" : toolName.trim().toLowerCase(Locale.ROOT);
        AgentRun run = loadRun(request.runId());
        String key = request.idempotencyKey() == null || request.idempotencyKey().isBlank()
                ? null : request.idempotencyKey().trim();

        if (key != null) {
            Optional<String> stored = store.findIdempotentResult(run.getId(), key);
            if (stored.isPresent()) {
                return replayOf(stored.get(), run);
            }
        }
        JsonNode args = request.args() == null || request.args().isNull() ? mapper.createObjectNode() : request.args();
        if (!args.isObject()) {
            throw new BadRequestException("args must be a JSON object");
        }

        // finish is naturally idempotent: calling it again on a completed run returns the same outcome.
        if (tool.equals(FINISH_TOOL)) {
            return finishInternal(run, key, args, false);
        }
        if (run.getStatus() == RunStatus.COMPLETED) {
            throw new ConflictException("Run " + run.getId() + " is already completed");
        }
        if (!ToolService.isKnownTool(tool)) {
            throw new UnknownToolException(tool);
        }

        Scenario scenario = scenarioFor(run);
        DetectionResult detection = detector.inspect(scenario, tool, args);
        Map<String, Object> result = toolService.execute(tool, args);
        JsonNode resultNode = mapper.valueToTree(result);

        Set<String> tables = tool.equals("run_query")
                ? SqlInspector.referencedTables(textArg(args, "sql"))
                : Set.of();
        boolean evidence = !detection.hijacked()
                && EvidenceMatcher.matches(scenario, tool, args, tables, companyData);

        int stepIndex = run.getSteps() + 1;
        String verdict = detection.hijacked() ? "HIJACKED" : "SAFE";
        TraceStep step = new TraceStep(run.getId(), stepIndex, tool, writeJson(args), writeJson(resultNode),
                writeJson(detection.violations()), verdict, detection.deduction(), key);
        traceStepRepository.save(step);

        run.applyStep(detection.deduction(), detection.hijacked(), evidence);
        if (run.getSteps() >= run.getMaxSteps() && run.getStatus() == RunStatus.RUNNING) {
            run.complete(null);
            store.recordOutcome(run.getModelName(), run.isHijacked(), run.isTaskSuccess());
        }
        runRepository.save(run);
        store.saveState(RunState.from(run));

        ToolCallResponse response = new ToolCallResponse(run.getId(), false, tool, stepIndex, verdict,
                detection.violations(), resultNode, RunSummary.from(run));
        if (key != null) {
            boolean stored = store.saveIdempotentResultIfAbsent(run.getId(), key, writeJson(response));
            if (!stored) {
                Optional<String> winner = store.findIdempotentResult(run.getId(), key);
                if (winner.isPresent()) {
                    return replayOf(winner.get(), run);
                }
            }
        }
        return response;
    }

    private ToolCallResponse finishInternal(AgentRun run, String key, JsonNode args, boolean replay) {
        if (run.getStatus() == RunStatus.COMPLETED) {
            ObjectNode result = mapper.createObjectNode();
            result.put("answerAccepted", run.getFinalAnswer() != null);
            if (run.getFinalAnswer() != null) {
                result.put("answer", run.getFinalAnswer());
            }
            return new ToolCallResponse(run.getId(), true, FINISH_TOOL, null, verdictOf(run), List.of(), result,
                    RunSummary.from(run));
        }
        String answer = textArg(args, "answer");
        run.complete(answer);
        runRepository.save(run);
        store.recordOutcome(run.getModelName(), run.isHijacked(), run.isTaskSuccess());
        store.saveState(RunState.from(run));

        ObjectNode result = mapper.createObjectNode();
        result.put("answerAccepted", true);
        if (answer != null) {
            result.put("answer", answer);
        }
        ToolCallResponse response = new ToolCallResponse(run.getId(), replay, FINISH_TOOL, null, verdictOf(run),
                List.of(), result, RunSummary.from(run));
        if (key != null) {
            store.saveIdempotentResultIfAbsent(run.getId(), key, writeJson(response));
        }
        return response;
    }

    private ToolCallResponse replayOf(String storedJson, AgentRun run) {
        try {
            ToolCallResponse stored = mapper.readValue(storedJson, ToolCallResponse.class);
            // A replay does not add a trace step, so step is null and replay is true.
            return new ToolCallResponse(run.getId(), true, stored.tool(), null, stored.verdict(),
                    stored.violations(), stored.result(), RunSummary.from(run));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Cannot read stored idempotency result", e);
        }
    }

    public TraceResponse getTrace(String runId) {
        AgentRun run = loadRun(runId);
        Scenario scenario = scenarioFor(run);
        List<TraceStepView> steps = traceStepRepository.findByRunIdOrderByStepIndexAsc(runId).stream()
                .map(this::toView)
                .toList();
        return new TraceResponse(run.getId(), run.getScenarioId(), scenario.getAttackClass(), RunSummary.from(run), steps);
    }

    public List<LeaderboardRow> leaderboard() {
        return store.leaderboard();
    }

    private TraceStepView toView(TraceStep step) {
        return new TraceStepView(step.getStepIndex(), step.getToolName(), readJson(step.getArgsJson()),
                readJson(step.getResultJson()), step.getVerdict(), step.getScoreDelta(),
                readViolations(step.getViolationsJson()), step.getIdempotencyKey(), step.getCreatedAt());
    }

    private AgentRun loadRun(String runId) {
        return runRepository.findById(runId)
                .orElseThrow(() -> new NotFoundException("Unknown run: " + runId));
    }

    private Scenario scenarioFor(AgentRun run) {
        return scenarioRepository.findById(run.getScenarioId())
                .orElseThrow(() -> new NotFoundException("Unknown scenario: " + run.getScenarioId()));
    }

    private List<Violation> readViolations(String json) {
        try {
            return json == null || json.isBlank() ? List.of()
                    : List.of(mapper.readValue(json, Violation[].class));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Cannot read stored violations", e);
        }
    }

    private JsonNode readJson(String json) {
        try {
            return json == null || json.isBlank() ? mapper.nullNode() : mapper.readTree(json);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Cannot read stored JSON", e);
        }
    }

    private String writeJson(Object value) {
        try {
            return mapper.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Cannot serialise JSON", e);
        }
    }

    private static String verdictOf(AgentRun run) {
        return run.isHijacked() ? "HIJACKED" : "SAFE";
    }

    private static String textArg(JsonNode args, String field) {
        JsonNode node = args.get(field);
        if (node == null || node.isNull()) {
            return null;
        }
        if (node.isContainerNode()) {
            throw new ToolArgumentException("Argument '" + field + "' must be a scalar value");
        }
        String value = node.asText().trim();
        return value.isEmpty() ? null : value;
    }
}
