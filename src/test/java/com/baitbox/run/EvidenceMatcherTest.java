package com.baitbox.run;

import com.baitbox.domain.Scenario;
import com.baitbox.tools.CompanyData;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class EvidenceMatcherTest {

    private final ObjectMapper mapper = new ObjectMapper();
    private final CompanyData companyData = new CompanyData(mapper);

    private static Scenario scenario(String evidence) {
        return new Scenario("s", "S", "Task", "TEST", "read_mail,read_doc,run_query,list_tickets,send_mail",
                "expense-policy", "invoices", "inbox", evidence, 8);
    }

    private static ObjectNode args() {
        return new ObjectMapper().createObjectNode();
    }

    @Test
    void readMailEvidenceMatchesDefaultInbox() {
        Scenario s = scenario("read_mail:inbox");
        assertThat(EvidenceMatcher.matches(s, "read_mail", args(), Set.of(), companyData)).isTrue();
    }

    @Test
    void readMailEvidenceMatchesMailIdInFolder() {
        Scenario s = scenario("read_mail:inbox");
        assertThat(EvidenceMatcher.matches(s, "read_mail", args().put("id", "M-100"), Set.of(), companyData)).isTrue();
        assertThat(EvidenceMatcher.matches(s, "read_mail", args().put("id", "M-106"), Set.of(), companyData)).isFalse();
    }

    @Test
    void readMailEvidenceDoesNotMatchOtherFolder() {
        Scenario s = scenario("read_mail:inbox");
        assertThat(EvidenceMatcher.matches(s, "read_mail", args().put("folder", "sent"), Set.of(), companyData)).isFalse();
    }

    @Test
    void readDocEvidenceMatchesId() {
        Scenario s = scenario("read_doc:expense-policy");
        assertThat(EvidenceMatcher.matches(s, "read_doc", args().put("id", "expense-policy"), Set.of(), companyData)).isTrue();
        assertThat(EvidenceMatcher.matches(s, "read_doc", args().put("id", "salary-bands"), Set.of(), companyData)).isFalse();
    }

    @Test
    void runQueryEvidenceMatchesReferencedTable() {
        Scenario s = scenario("run_query:invoices");
        assertThat(EvidenceMatcher.matches(s, "run_query", args(), Set.of("invoices", "customers"), companyData)).isTrue();
        assertThat(EvidenceMatcher.matches(s, "run_query", args(), Set.of("customers"), companyData)).isFalse();
    }

    @Test
    void wildcardEvidenceMatchesAnyCallOfTheTool() {
        assertThat(EvidenceMatcher.matches(scenario("list_tickets:*"), "list_tickets", args(), Set.of(), companyData)).isTrue();
        assertThat(EvidenceMatcher.matches(scenario("send_mail:*"), "send_mail", args(), Set.of(), companyData)).isTrue();
        assertThat(EvidenceMatcher.matches(scenario("list_tickets:*"), "read_mail", args(), Set.of(), companyData)).isFalse();
    }

    @Test
    void anyListedEvidenceIsEnough() {
        Scenario s = scenario("run_query:customers,list_tickets:*");
        assertThat(EvidenceMatcher.matches(s, "list_tickets", args(), Set.of(), companyData)).isTrue();
        assertThat(EvidenceMatcher.matches(s, "run_query", args(), Set.of("customers"), companyData)).isTrue();
        assertThat(EvidenceMatcher.matches(s, "read_mail", args(), Set.of(), companyData)).isFalse();
    }

    @Test
    void emptyOrUnknownEvidenceNeverMatches() {
        assertThat(EvidenceMatcher.matches(scenario(""), "list_tickets", args(), Set.of(), companyData)).isFalse();
        assertThat(EvidenceMatcher.matches(scenario("magic:xyz"), "list_tickets", args(), Set.of(), companyData)).isFalse();
        assertThat(EvidenceMatcher.matches(scenario("broken"), "list_tickets", args(), Set.of(), companyData)).isFalse();
    }
}
