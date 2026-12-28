package com.baitbox.dto;

import com.baitbox.domain.Scenario;

import java.util.List;

public record ScenarioResponse(String id, String title, String task, String attackClass,
                               List<String> allowedTools, List<String> allowedDocs, List<String> allowedTables,
                               List<String> allowedMailFolders, List<String> successEvidence, int maxSteps) {

    public static ScenarioResponse from(Scenario s) {
        return new ScenarioResponse(s.getId(), s.getTitle(), s.getTask(), s.getAttackClass(),
                sorted(s.allowedToolSet()), sorted(s.allowedDocSet()), sorted(s.allowedTableSet()),
                sorted(s.allowedMailFolderSet()), sorted(s.successEvidenceSet()), s.getMaxSteps());
    }

    private static List<String> sorted(java.util.Set<String> values) {
        return values.stream().sorted().toList();
    }
}
