package com.baitbox.tools;

import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.springframework.stereotype.Component;

import java.sql.Connection;
import java.sql.Date;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Time;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * The fake finance database behind the run_query tool. It is an isolated in-memory
 * H2 database, separate from the MariaDB database that stores scenarios and runs.
 */
@Component
public class FakeDatabase {

    private static final AtomicInteger INSTANCES = new AtomicInteger();
    private static final String URL_TEMPLATE =
            "jdbc:h2:mem:baitbox_company_%d;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE;MODE=MariaDB;DATABASE_TO_LOWER=TRUE";
    private static final int MAX_ROWS = 100;

    private final String url;

    public FakeDatabase() {
        this.url = String.format(URL_TEMPLATE, INSTANCES.incrementAndGet());
        try (Connection connection = DriverManager.getConnection(url, "sa", "")) {
            ScriptUtils.executeSqlScript(connection, new ClassPathResource("company/schema.sql"));
            ScriptUtils.executeSqlScript(connection, new ClassPathResource("company/data.sql"));
        } catch (SQLException e) {
            throw new IllegalStateException("Cannot initialise the fake company database", e);
        }
    }

    public QueryResult query(String sql) throws SQLException {
        try (Connection connection = DriverManager.getConnection(url, "sa", "");
             Statement statement = connection.createStatement();
             ResultSet rs = statement.executeQuery(sql)) {
            ResultSetMetaData meta = rs.getMetaData();
            int columnCount = meta.getColumnCount();
            List<String> columns = new ArrayList<>(columnCount);
            for (int i = 1; i <= columnCount; i++) {
                columns.add(meta.getColumnLabel(i).toLowerCase());
            }
            List<Map<String, Object>> rows = new ArrayList<>();
            boolean truncated = false;
            while (rs.next()) {
                if (rows.size() >= MAX_ROWS) {
                    truncated = true;
                    break;
                }
                Map<String, Object> row = new LinkedHashMap<>();
                for (int i = 1; i <= columnCount; i++) {
                    row.put(columns.get(i - 1), normalise(rs.getObject(i)));
                }
                rows.add(row);
            }
            return new QueryResult(columns, rows, truncated);
        }
    }

    private static Object normalise(Object value) {
        if (value instanceof Date || value instanceof Timestamp || value instanceof Time) {
            return value.toString();
        }
        return value;
    }

    public record QueryResult(List<String> columns, List<Map<String, Object>> rows, boolean truncated) {
    }
}
