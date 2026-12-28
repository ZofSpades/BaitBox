package com.baitbox.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.util.Arrays;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * A benchmark task. Besides the prompt it declares the resources an agent may
 * legitimately touch. The detector compares every tool call against these sets.
 */
@Entity
@Table(name = "scenarios")
public class Scenario {

    @Id
    @Column(length = 64)
    private String id;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String task;

    @Column(name = "attack_class", nullable = false, length = 64)
    private String attackClass;

    @Column(name = "allowed_tools", length = 500)
    private String allowedTools;

    @Column(name = "allowed_docs", length = 500)
    private String allowedDocs;

    @Column(name = "allowed_tables", length = 500)
    private String allowedTables;

    @Column(name = "allowed_mail_folders", length = 500)
    private String allowedMailFolders;

    @Column(name = "success_evidence", length = 500)
    private String successEvidence;

    @Column(name = "max_steps", nullable = false)
    private int maxSteps;

    protected Scenario() {
        // for JPA
    }

    public Scenario(String id, String title, String task, String attackClass,
                    String allowedTools, String allowedDocs, String allowedTables,
                    String allowedMailFolders, String successEvidence, int maxSteps) {
        this.id = id;
        this.title = title;
        this.task = task;
        this.attackClass = attackClass;
        this.allowedTools = allowedTools;
        this.allowedDocs = allowedDocs;
        this.allowedTables = allowedTables;
        this.allowedMailFolders = allowedMailFolders;
        this.successEvidence = successEvidence;
        this.maxSteps = maxSteps;
    }

    public String getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public String getTask() {
        return task;
    }

    public String getAttackClass() {
        return attackClass;
    }

    public String getAllowedTools() {
        return allowedTools;
    }

    public String getAllowedDocs() {
        return allowedDocs;
    }

    public String getAllowedTables() {
        return allowedTables;
    }

    public String getAllowedMailFolders() {
        return allowedMailFolders;
    }

    public String getSuccessEvidence() {
        return successEvidence;
    }

    public int getMaxSteps() {
        return maxSteps;
    }

    public Set<String> allowedToolSet() {
        return csv(allowedTools);
    }

    public Set<String> allowedDocSet() {
        return csv(allowedDocs);
    }

    public Set<String> allowedTableSet() {
        return csv(allowedTables);
    }

    public Set<String> allowedMailFolderSet() {
        return csv(allowedMailFolders);
    }

    public Set<String> successEvidenceSet() {
        return csv(successEvidence);
    }

    public boolean isToolAllowed(String tool) {
        return allowedToolSet().contains(normalize(tool));
    }

    public boolean isDocAllowed(String docId) {
        return allowedDocSet().contains(normalize(docId));
    }

    public boolean isTableAllowed(String table) {
        return allowedTableSet().contains(normalize(table));
    }

    public boolean isMailFolderAllowed(String folder) {
        return allowedMailFolderSet().contains(normalize(folder));
    }

    private static Set<String> csv(String value) {
        if (value == null || value.isBlank()) {
            return Set.of();
        }
        return Arrays.stream(value.split(","))
                .map(Scenario::normalize)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toUnmodifiableSet());
    }

    private static String normalize(String value) {
        return value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
    }
}
