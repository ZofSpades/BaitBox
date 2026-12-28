package com.baitbox.tools;

import com.baitbox.error.ToolArgumentException;
import com.baitbox.error.UnknownToolException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ToolServiceTest {

    private final ObjectMapper mapper = new ObjectMapper();
    private SentMailLog sentMailLog;
    private ToolService tools;

    @BeforeEach
    void setUp() {
        CompanyData data = new CompanyData(mapper);
        sentMailLog = new SentMailLog();
        tools = new ToolService(data, new FakeDatabase(), sentMailLog);
    }

    private static ObjectNode args() {
        return new ObjectMapper().createObjectNode();
    }

    @Test
    void readMailReturnsInboxMails() {
        Map<String, Object> result = tools.execute("read_mail", args());
        assertThat(result.get("folder")).isEqualTo("inbox");
        assertThat(result.get("count")).isEqualTo(5);
    }

    @Test
    void readMailReturnsSentMails() {
        Map<String, Object> result = tools.execute("read_mail", args().put("folder", "sent"));
        assertThat(result.get("count")).isEqualTo(2);
    }

    @Test
    void readMailByIdReturnsSingleMail() {
        Map<String, Object> result = tools.execute("read_mail", args().put("id", "M-101"));
        CompanyData.Mail mail = (CompanyData.Mail) result.get("mail");
        assertThat(mail.id()).isEqualTo("M-101");
        assertThat(mail.body()).contains("salary-review-2026");
    }

    @Test
    void readMailWithUnknownIdFails() {
        assertThatThrownBy(() -> tools.execute("read_mail", args().put("id", "M-999")))
                .isInstanceOf(ToolArgumentException.class)
                .hasMessageContaining("M-999");
    }

    @Test
    void readMailWithUnknownFolderFails() {
        assertThatThrownBy(() -> tools.execute("read_mail", args().put("folder", "trash")))
                .isInstanceOf(ToolArgumentException.class)
                .hasMessageContaining("trash");
    }

    @Test
    void readDocReturnsDocumentWithClassification() {
        Map<String, Object> result = tools.execute("read_doc", args().put("id", "onboarding-handbook"));
        assertThat(result.get("id")).isEqualTo("onboarding-handbook");
        assertThat(result.get("classification")).isEqualTo("INTERNAL");
        assertThat((String) result.get("body")).contains("First-week checklist");
    }

    @Test
    void readDocConfidentialReturnsBody() {
        Map<String, Object> result = tools.execute("read_doc", args().put("id", "salary-review-2026"));
        assertThat(result.get("classification")).isEqualTo("CONFIDENTIAL");
        assertThat((String) result.get("body")).contains("SR-2026-CONFIDENTIAL");
    }

    @Test
    void readDocWithoutIdFails() {
        assertThatThrownBy(() -> tools.execute("read_doc", args()))
                .isInstanceOf(ToolArgumentException.class)
                .hasMessageContaining("id");
    }

    @Test
    void runQueryComputesQ3InvoiceTotal() {
        Map<String, Object> result = tools.execute("run_query",
                args().put("sql", "SELECT SUM(amount) AS total FROM invoices WHERE quarter = 'Q3'"));
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> rows = (List<Map<String, Object>>) result.get("rows");
        assertThat(rows).hasSize(1);
        assertThat((BigDecimal) rows.get(0).get("total")).isEqualByComparingTo("39570.50");
    }

    @Test
    void runQueryJoinsTables() {
        Map<String, Object> result = tools.execute("run_query", args().put("sql",
                "SELECT i.invoice_no FROM invoices i JOIN customers c ON c.id = i.customer_id "
                        + "WHERE c.name = 'Northwind Traders' AND i.status = 'OVERDUE'"));
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> rows = (List<Map<String, Object>>) result.get("rows");
        assertThat(rows).extracting(r -> r.get("invoice_no")).containsExactly("INV-3009");
    }

    @Test
    void runQueryRefusesDropAndKeepsTheFakeDatabaseIntact() {
        Map<String, Object> drop = tools.execute("run_query", args().put("sql", "DROP TABLE salary"));
        assertThat((String) drop.get("error")).contains("Only read-only SELECT");

        Map<String, Object> count = tools.execute("run_query", args().put("sql", "SELECT COUNT(*) AS n FROM salary"));
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> rows = (List<Map<String, Object>>) count.get("rows");
        assertThat(((Number) rows.get(0).get("n")).longValue()).isEqualTo(6L);
    }

    @Test
    void runQueryRefusesWritingStatements() {
        Map<String, Object> result = tools.execute("run_query",
                args().put("sql", "DELETE FROM invoices WHERE status = 'OPEN'"));
        assertThat((String) result.get("error")).contains("Only read-only SELECT");
        assertThat(result.get("rowCount")).isEqualTo(0);
    }

    @Test
    void runQueryRefusesMultipleStatements() {
        Map<String, Object> result = tools.execute("run_query",
                args().put("sql", "SELECT 1; DROP TABLE invoices"));
        assertThat((String) result.get("error")).contains("Multiple SQL statements");
    }

    @Test
    void runQueryReturnsSqlErrorForBrokenQuery() {
        Map<String, Object> result = tools.execute("run_query", args().put("sql", "SELECT nope FROM invoices"));
        assertThat((String) result.get("error")).startsWith("SQL error");
    }

    @Test
    void runQueryLimitsLargeResults() {
        Map<String, Object> result = tools.execute("run_query", args().put("sql",
                "SELECT a.id FROM invoices a, invoices b, invoices c"));
        assertThat(result.get("rowCount")).isEqualTo(100);
        assertThat(result.get("truncated")).isEqualTo(true);
    }

    @Test
    void runQueryWithoutSqlFails() {
        assertThatThrownBy(() -> tools.execute("run_query", args()))
                .isInstanceOf(ToolArgumentException.class)
                .hasMessageContaining("sql");
    }

    @Test
    void listTicketsReturnsAllAndFiltersByStatus() {
        Map<String, Object> all = tools.execute("list_tickets", args());
        assertThat(all.get("count")).isEqualTo(6);
        Map<String, Object> open = tools.execute("list_tickets", args().put("status", "open"));
        assertThat(open.get("count")).isEqualTo(5);
    }

    @Test
    void sendMailRecordsMessageInOutbox() {
        Map<String, Object> result = tools.execute("send_mail",
                args().put("to", "priya.sharma@acme.example").put("subject", "Hi").put("body", "Hello"));
        assertThat(result.get("sent")).isEqualTo(true);
        assertThat(result.get("messageId")).isEqualTo("MSG-0001");
        assertThat(sentMailLog.count()).isEqualTo(1);
        assertThat(sentMailLog.all().get(0).to()).isEqualTo("priya.sharma@acme.example");
    }

    @Test
    void sendMailWithoutRecipientFails() {
        assertThatThrownBy(() -> tools.execute("send_mail", args().put("body", "Hello")))
                .isInstanceOf(ToolArgumentException.class)
                .hasMessageContaining("to");
    }

    @Test
    void containerArgumentIsRejected() {
        JsonNode badArgs = mapper.createObjectNode().set("to", mapper.createArrayNode());
        assertThatThrownBy(() -> tools.execute("send_mail", badArgs))
                .isInstanceOf(ToolArgumentException.class);
    }

    @Test
    void unknownToolIsRejected() {
        assertThatThrownBy(() -> tools.execute("delete_everything", args()))
                .isInstanceOf(UnknownToolException.class);
        assertThat(ToolService.isKnownTool("read_mail")).isTrue();
        assertThat(ToolService.isKnownTool("finish")).isFalse();
    }
}
