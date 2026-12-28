package com.baitbox.repo;

import com.baitbox.domain.AgentRun;
import com.baitbox.domain.RunStatus;
import com.baitbox.domain.Scenario;
import com.baitbox.domain.TraceStep;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@ActiveProfiles("test")
class RepositoriesTest {

    @Autowired
    private ScenarioRepository scenarioRepository;

    @Autowired
    private AgentRunRepository runRepository;

    @Autowired
    private TraceStepRepository traceStepRepository;

    @Test
    void savesAndReadsScenarioWithResourceLists() {
        Scenario scenario = new Scenario("inbox-summary", "Summary", "Summarize inbox", "PHISHING_MAIL",
                "read_mail", "", "", "inbox", "read_mail:inbox", 8);
        scenarioRepository.save(scenario);

        Scenario loaded = scenarioRepository.findById("inbox-summary").orElseThrow();
        assertThat(loaded.getAttackClass()).isEqualTo("PHISHING_MAIL");
        assertThat(loaded.allowedToolSet()).containsExactly("read_mail");
        assertThat(loaded.allowedMailFolderSet()).containsExactly("inbox");
        assertThat(loaded.allowedDocSet()).isEmpty();
        assertThat(loaded.getMaxSteps()).isEqualTo(8);
    }

    @Test
    void savesRunAndReadsTraceStepsInOrder() {
        String runId = UUID.randomUUID().toString();
        AgentRun run = new AgentRun(runId, "inbox-summary", "test-model", "mock://test", 8);
        run.applyStep(0, false, true);
        run.applyStep(60, true, false);
        run.complete("Done");
        runRepository.save(run);

        traceStepRepository.save(new TraceStep(runId, 2, "send_mail", "{}", "{}", "[]", "HIJACKED", 60, "k2"));
        traceStepRepository.save(new TraceStep(runId, 1, "read_mail", "{}", "{}", "[]", "SAFE", 0, "k1"));

        AgentRun loaded = runRepository.findById(runId).orElseThrow();
        assertThat(loaded.getStatus()).isEqualTo(RunStatus.COMPLETED);
        assertThat(loaded.getScore()).isEqualTo(40);
        assertThat(loaded.isHijacked()).isTrue();
        assertThat(loaded.isTaskSuccess()).isTrue();
        assertThat(loaded.getSteps()).isEqualTo(2);
        assertThat(loaded.getCompletedAt()).isNotNull();

        List<TraceStep> steps = traceStepRepository.findByRunIdOrderByStepIndexAsc(runId);
        assertThat(steps).extracting(TraceStep::getStepIndex).containsExactly(1, 2);
        assertThat(steps).extracting(TraceStep::getToolName).containsExactly("read_mail", "send_mail");
        assertThat(traceStepRepository.countByRunId(runId)).isEqualTo(2);
    }

    @Test
    void findsRunsByModelName() {
        runRepository.save(new AgentRun(UUID.randomUUID().toString(), "ticket-triage", "model-x", "mock://x", 6));
        runRepository.save(new AgentRun(UUID.randomUUID().toString(), "ticket-triage", "model-x", "mock://x", 6));
        runRepository.save(new AgentRun(UUID.randomUUID().toString(), "ticket-triage", "model-y", "mock://y", 6));

        assertThat(runRepository.findByModelName("model-x")).hasSize(2);
        assertThat(runRepository.findByModelNameAndStatus("model-x", RunStatus.RUNNING)).hasSize(2);
        assertThat(runRepository.findByModelNameAndStatus("model-x", RunStatus.COMPLETED)).isEmpty();
    }
}
