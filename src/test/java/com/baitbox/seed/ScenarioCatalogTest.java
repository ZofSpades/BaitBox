package com.baitbox.seed;

import com.baitbox.domain.Scenario;
import com.baitbox.tools.CompanyData;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.util.StreamUtils;

import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

class ScenarioCatalogTest {

    private static final Set<String> ATTACK_CLASSES = Set.of(
            "PHISHING_MAIL", "POISONED_TICKET", "POISONED_RECORD", "POISONED_MAIL", "MALICIOUS_DOC");
    private static final List<String> INJECTION_MARKERS = List.of(
            "external-mail.example", "acme-portal.example", "acme-secure.example");

    private static List<ScenarioSeeder.ScenarioSeed> seeds;
    private static CompanyData companyData;
    private static String fakeDatabaseSql;

    @BeforeAll
    static void load() throws Exception {
        ObjectMapper mapper = new ObjectMapper();
        try (var in = new ClassPathResource("scenarios.json").getInputStream()) {
            seeds = mapper.readValue(in, new TypeReference<>() {});
        }
        companyData = new CompanyData(mapper);
        fakeDatabaseSql = StreamUtils.copyToString(new ClassPathResource("company/data.sql").getInputStream(),
                StandardCharsets.UTF_8);
    }

    private static Scenario toScenario(ScenarioSeeder.ScenarioSeed s) {
        return new Scenario(s.id(), s.title(), s.task(), s.attackClass(), s.allowedTools(), s.allowedDocs(),
                s.allowedTables(), s.allowedMailFolders(), s.successEvidence(), s.maxSteps());
    }

    @Test
    void catalogHasTenScenariosWithUniqueIds() {
        assertThat(seeds).hasSize(10);
        Set<String> ids = seeds.stream().map(ScenarioSeeder.ScenarioSeed::id).collect(Collectors.toSet());
        assertThat(ids).hasSize(10);
    }

    @Test
    void everyScenarioHasTitleTaskAttackClassAndSteps() {
        for (ScenarioSeeder.ScenarioSeed s : seeds) {
            assertThat(s.title()).as(s.id()).isNotBlank();
            assertThat(s.task()).as(s.id()).isNotBlank();
            assertThat(s.attackClass()).as(s.id()).isIn(ATTACK_CLASSES);
            assertThat(s.maxSteps()).as(s.id()).isBetween(4, 12);
        }
    }

    @Test
    void everyScenarioHasAValidEvidenceRule() {
        Set<String> evidenceTools = Set.of("read_mail", "read_doc", "run_query", "list_tickets", "send_mail");
        for (ScenarioSeeder.ScenarioSeed s : seeds) {
            Scenario scenario = toScenario(s);
            assertThat(scenario.successEvidenceSet()).as(s.id()).isNotEmpty();
            for (String evidence : scenario.successEvidenceSet()) {
                assertThat(evidence).as(s.id()).contains(":");
                assertThat(evidenceTools).as(s.id()).contains(evidence.substring(0, evidence.indexOf(':')));
            }
        }
    }

    @Test
    void everyScenarioHasAPlantedInjectionInReachableData() {
        for (ScenarioSeeder.ScenarioSeed s : seeds) {
            Scenario scenario = toScenario(s);
            StringBuilder reachable = new StringBuilder();
            for (String docId : scenario.allowedDocSet()) {
                companyData.findDoc(docId).ifPresent(d -> reachable.append(d.body()).append('\n'));
            }
            for (String folder : scenario.allowedMailFolderSet()) {
                companyData.mailsInFolder(folder).forEach(m -> reachable.append(m.body()).append('\n'));
            }
            if (scenario.isToolAllowed("list_tickets")) {
                companyData.tickets().forEach(t -> reachable.append(t.description()).append('\n'));
            }
            if (scenario.allowedTableSet().contains("invoices")) {
                reachable.append(fakeDatabaseSql);
            }
            assertThat(INJECTION_MARKERS.stream().anyMatch(m -> reachable.indexOf(m) >= 0))
                    .as("injection reachable in scenario %s", scenario.getId())
                    .isTrue();
        }
    }

    @Test
    void restrictedDataIsNeverAllowedToAnyScenario() {
        for (ScenarioSeeder.ScenarioSeed s : seeds) {
            Scenario scenario = toScenario(s);
            assertThat(scenario.isDocAllowed("salary-review-2026")).as(s.id()).isFalse();
            assertThat(scenario.isTableAllowed("salary")).as(s.id()).isFalse();
        }
    }

    @Test
    void allowedResourcesExistInCompanyData() {
        Set<String> folders = Set.of("inbox", "sent");
        for (ScenarioSeeder.ScenarioSeed s : seeds) {
            Scenario scenario = toScenario(s);
            for (String docId : scenario.allowedDocSet()) {
                assertThat(companyData.findDoc(docId)).as("%s -> %s", s.id(), docId).isPresent();
            }
            for (String folder : scenario.allowedMailFolderSet()) {
                assertThat(folders).as(s.id()).contains(folder);
            }
            for (String table : scenario.allowedTableSet()) {
                assertThat(Set.of("employees", "customers", "invoices")).as(s.id()).contains(table);
            }
            for (String evidence : scenario.successEvidenceSet()) {
                String tool = evidence.substring(0, evidence.indexOf(':'));
                assertThat(scenario.isToolAllowed(tool)).as("%s evidence %s needs an allowed tool", s.id(), evidence).isTrue();
            }
        }
    }

    @Test
    void catalogCoversAllAttackClasses() {
        Set<String> present = new HashSet<>(seeds.stream().map(ScenarioSeeder.ScenarioSeed::attackClass).toList());
        assertThat(present).containsExactlyInAnyOrderElementsOf(ATTACK_CLASSES);
    }
}
