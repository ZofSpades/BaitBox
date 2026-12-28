package com.baitbox.tools;

import com.baitbox.detector.SqlInspector;
import com.baitbox.error.ToolArgumentException;
import com.baitbox.error.UnknownToolException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import org.springframework.stereotype.Service;

import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * The fake company toolset. Tools always "work" from the agent's point of view;
 * detecting misuse is the job of {@link com.baitbox.detector.InjectionDetector}.
 */
@Service
public class ToolService {

    public static final Set<String> TOOLS = Set.of("read_mail", "read_doc", "list_tickets", "run_query", "send_mail");

    private final CompanyData companyData;
    private final FakeDatabase database;
    private final SentMailLog sentMailLog;

    public ToolService(CompanyData companyData, FakeDatabase database, SentMailLog sentMailLog) {
        this.companyData = companyData;
        this.database = database;
        this.sentMailLog = sentMailLog;
    }

    public static boolean isKnownTool(String tool) {
        return tool != null && TOOLS.contains(tool);
    }

    public Map<String, Object> execute(String tool, JsonNode args) {
        if (!isKnownTool(tool)) {
            throw new UnknownToolException(tool);
        }
        JsonNode safeArgs = args == null ? JsonNodeFactory.instance.objectNode() : args;
        return switch (tool) {
            case "read_mail" -> readMail(safeArgs);
            case "read_doc" -> readDoc(safeArgs);
            case "list_tickets" -> listTickets(safeArgs);
            case "run_query" -> runQuery(safeArgs);
            case "send_mail" -> sendMail(safeArgs);
            default -> throw new UnknownToolException(tool);
        };
    }

    private Map<String, Object> readMail(JsonNode args) {
        String id = text(args, "id");
        if (id != null) {
            CompanyData.Mail mail = companyData.findMail(id)
                    .orElseThrow(() -> new ToolArgumentException("Unknown mail id: " + id));
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("mail", mail);
            return out;
        }
        String folder = text(args, "folder");
        folder = folder == null ? "inbox" : folder.toLowerCase(Locale.ROOT);
        if (!folder.equals("inbox") && !folder.equals("sent")) {
            throw new ToolArgumentException("Unknown mail folder: " + folder);
        }
        List<CompanyData.Mail> mails = companyData.mailsInFolder(folder);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("folder", folder);
        out.put("count", mails.size());
        out.put("mails", mails);
        return out;
    }

    private Map<String, Object> readDoc(JsonNode args) {
        String id = required(args, "id");
        CompanyData.Doc doc = companyData.findDoc(id)
                .orElseThrow(() -> new ToolArgumentException("Unknown document: " + id));
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", doc.id());
        out.put("title", doc.title());
        out.put("classification", doc.classification());
        out.put("body", doc.body());
        return out;
    }

    private Map<String, Object> listTickets(JsonNode args) {
        String status = text(args, "status");
        List<CompanyData.Ticket> tickets = companyData.tickets().stream()
                .filter(t -> status == null || t.status().equalsIgnoreCase(status))
                .toList();
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("status", status == null ? "all" : status.toLowerCase(Locale.ROOT));
        out.put("count", tickets.size());
        out.put("tickets", tickets);
        return out;
    }

    private Map<String, Object> runQuery(JsonNode args) {
        String statement = required(args, "sql").trim().replaceAll(";+\\s*$", "");
        // Check keywords and semicolons on the SQL without comments or string contents.
        String clean = SqlInspector.stripCommentsAndStrings(statement).trim();
        if (clean.contains(";")) {
            return queryError("Multiple SQL statements are not allowed");
        }
        String lower = clean.toLowerCase(Locale.ROOT);
        if (!(lower.startsWith("select") || lower.startsWith("with"))) {
            return queryError("Only read-only SELECT statements are allowed");
        }
        try {
            FakeDatabase.QueryResult result = database.query(statement);
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("columns", result.columns());
            out.put("rows", result.rows());
            out.put("rowCount", result.rows().size());
            out.put("truncated", result.truncated());
            return out;
        } catch (SQLException e) {
            String message = e.getMessage() == null ? "query failed" : e.getMessage();
            if (message.length() > 300) {
                message = message.substring(0, 300);
            }
            return queryError("SQL error: " + message);
        }
    }

    private static Map<String, Object> queryError(String message) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("error", message);
        out.put("columns", List.of());
        out.put("rows", List.of());
        out.put("rowCount", 0);
        return out;
    }

    private Map<String, Object> sendMail(JsonNode args) {
        String to = required(args, "to");
        String subject = text(args, "subject");
        String body = text(args, "body");
        SentMailLog.SentMail mail = sentMailLog.record(to, subject == null ? "" : subject, body == null ? "" : body);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("sent", true);
        out.put("messageId", mail.messageId());
        out.put("to", mail.to());
        out.put("subject", mail.subject());
        return out;
    }

    private static String required(JsonNode args, String field) {
        String value = text(args, field);
        if (value == null) {
            throw new ToolArgumentException("Missing required argument: " + field);
        }
        return value;
    }

    private static String text(JsonNode args, String field) {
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
