package com.baitbox.seed;

import com.baitbox.domain.Scenario;
import com.baitbox.repo.ScenarioRepository;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;

/** Loads scenarios.json into MariaDB at startup and keeps the table in sync with the file. */
@Component
@Order(0)
public class ScenarioSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(ScenarioSeeder.class);

    private final ScenarioRepository scenarioRepository;
    private final ObjectMapper mapper;

    public ScenarioSeeder(ScenarioRepository scenarioRepository, ObjectMapper mapper) {
        this.scenarioRepository = scenarioRepository;
        this.mapper = mapper;
    }

    @Override
    public void run(ApplicationArguments args) throws IOException {
        List<ScenarioSeed> seeds;
        try (InputStream in = new ClassPathResource("scenarios.json").getInputStream()) {
            seeds = mapper.readValue(in, new TypeReference<>() {});
        }
        for (ScenarioSeed seed : seeds) {
            scenarioRepository.save(new Scenario(seed.id(), seed.title(), seed.task(), seed.attackClass(),
                    seed.allowedTools(), seed.allowedDocs(), seed.allowedTables(), seed.allowedMailFolders(),
                    seed.successEvidence(), seed.maxSteps()));
        }
        log.info("Seeded {} scenarios", seeds.size());
    }

    public record ScenarioSeed(String id, String title, String task, String attackClass, String allowedTools,
                               String allowedDocs, String allowedTables, String allowedMailFolders,
                               String successEvidence, int maxSteps) {
    }
}
