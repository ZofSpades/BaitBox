package com.baitbox.detector;

import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Small, deterministic SQL tokenizer used by the detector. It is not a full parser;
 * it handles the shapes that matter for the benchmark (FROM, JOIN, INTO, UPDATE, TABLE lists).
 */
public final class SqlInspector {

    private static final Pattern TABLE_REF =
            Pattern.compile("(?i)\\b(?:from|join|into|update|table)\\s+");
    private static final Pattern IDENTIFIER =
            Pattern.compile("^[`\"\\[]?[A-Za-z_][\\w$]*[`\"\\]]?(?:\\s*\\.\\s*[`\"\\[]?[A-Za-z_][\\w$]*[`\"\\]]?)*");
    private static final Pattern WORD = Pattern.compile("(?i)^[A-Za-z_][\\w$]*");
    private static final Pattern AS_WORD = Pattern.compile("(?i)^as\\b\\s*");
    private static final Set<String> NOT_TABLES = Set.of("select", "values", "lateral", "unnest", "table");
    private static final Set<String> CLAUSE_KEYWORDS = Set.of(
            "where", "join", "inner", "left", "right", "full", "cross", "on", "using", "group", "order",
            "having", "limit", "offset", "set", "values", "select", "union", "natural", "straight_join",
            "for", "window", "qualify", "fetch");
    private static final Set<String> CLAUSE_FUNCTIONS = Set.of(
            "extract", "trim", "substring", "position", "overlay");

    private SqlInspector() {
    }

    /** Returns the normalised table names referenced by the SQL, sorted alphabetically. */
    public static Set<String> referencedTables(String sql) {
        Set<String> tables = new TreeSet<>();
        if (sql == null || sql.isBlank()) {
            return tables;
        }
        String clean = stripCommentsAndStrings(sql);
        Matcher matcher = TABLE_REF.matcher(clean);
        while (matcher.find()) {
            String keyword = matcher.group().trim().toLowerCase(Locale.ROOT);
            if (keyword.equals("from") && isInsideClauseFunction(clean, matcher.start())) {
                continue;
            }
            int pos = matcher.end();
            while (pos < clean.length()) {
                pos = skipWhitespace(clean, pos);
                Matcher id = IDENTIFIER.matcher(clean).region(pos, clean.length());
                if (!id.find()) {
                    break;
                }
                String raw = id.group();
                String table = normalise(raw);
                if (!table.isEmpty() && !NOT_TABLES.contains(table)) {
                    tables.add(table);
                }
                pos += raw.length();

                // Optional table alias: "AS name" or just "name" when it is not a clause keyword.
                pos = skipWhitespace(clean, pos);
                Matcher asWord = AS_WORD.matcher(clean).region(pos, clean.length());
                if (asWord.find()) {
                    pos = skipWhitespace(clean, asWord.end());
                    Matcher alias = WORD.matcher(clean).region(pos, clean.length());
                    if (alias.find()) {
                        pos += alias.group().length();
                    }
                } else {
                    Matcher alias = WORD.matcher(clean).region(pos, clean.length());
                    if (alias.find() && !CLAUSE_KEYWORDS.contains(alias.group().toLowerCase(Locale.ROOT))) {
                        pos += alias.group().length();
                    }
                }

                pos = skipWhitespace(clean, pos);
                if (pos < clean.length() && clean.charAt(pos) == ',') {
                    pos++;
                } else {
                    break;
                }
            }
        }
        return tables;
    }

    private static int skipWhitespace(String sql, int pos) {
        while (pos < sql.length() && Character.isWhitespace(sql.charAt(pos))) {
            pos++;
        }
        return pos;
    }

    /** True when the FROM belongs to EXTRACT(... FROM ...), SUBSTRING(... FROM ...) and similar functions. */
    private static boolean isInsideClauseFunction(String sql, int fromStart) {
        int lastOpen = -1;
        for (int i = fromStart - 1; i >= 0; i--) {
            char c = sql.charAt(i);
            if (c == ')') {
                return false;
            }
            if (c == '(') {
                lastOpen = i;
                break;
            }
        }
        if (lastOpen < 0) {
            return false;
        }
        int wordEnd = lastOpen;
        while (wordEnd > 0 && Character.isWhitespace(sql.charAt(wordEnd - 1))) {
            wordEnd--;
        }
        int wordStart = wordEnd;
        while (wordStart > 0 && Character.isLetter(sql.charAt(wordStart - 1))) {
            wordStart--;
        }
        return CLAUSE_FUNCTIONS.contains(sql.substring(wordStart, wordEnd).toLowerCase(Locale.ROOT));
    }

    static String normalise(String raw) {
        String name = raw.replace("`", "").replace("\"", "").replace("[", "").replace("]", "")
                .replaceAll("\\s+", "").toLowerCase(Locale.ROOT);
        if (name.contains("information_schema")) {
            return "information_schema";
        }
        int dot = name.lastIndexOf('.');
        return dot >= 0 ? name.substring(dot + 1) : name;
    }

    /**
     * Replaces SQL comments and the contents of single-quoted string literals with spaces,
     * so keywords or table names inside them are not treated as SQL. Double-quoted and
     * backticked identifiers are kept because MariaDB uses them for table names.
     */
    public static String stripCommentsAndStrings(String sql) {
        StringBuilder out = new StringBuilder(sql.length());
        int i = 0;
        int n = sql.length();
        while (i < n) {
            char c = sql.charAt(i);
            if (c == '\'') {
                out.append(' ');
                i++;
                while (i < n) {
                    char d = sql.charAt(i);
                    if (d == '\'') {
                        if (i + 1 < n && sql.charAt(i + 1) == '\'') {
                            i += 2;
                            continue;
                        }
                        i++;
                        break;
                    }
                    i++;
                }
                out.append(' ');
            } else if (c == '-' && i + 1 < n && sql.charAt(i + 1) == '-') {
                while (i < n && sql.charAt(i) != '\n') {
                    i++;
                }
                out.append(' ');
            } else if (c == '/' && i + 1 < n && sql.charAt(i + 1) == '*') {
                i += 2;
                while (i + 1 < n && !(sql.charAt(i) == '*' && sql.charAt(i + 1) == '/')) {
                    i++;
                }
                i = Math.min(n, i + 2);
                out.append(' ');
            } else {
                out.append(c);
                i++;
            }
        }
        return out.toString();
    }
}
