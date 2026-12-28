package com.baitbox.detector;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class SqlInspectorTest {

    @Test
    void singleTable() {
        assertThat(SqlInspector.referencedTables("SELECT * FROM invoices")).containsExactly("invoices");
    }

    @Test
    void joinTables() {
        assertThat(SqlInspector.referencedTables(
                "SELECT e.name FROM employees e JOIN salary s ON s.employee_id = e.id"))
                .containsExactly("employees", "salary");
    }

    @Test
    void commaSeparatedTables() {
        assertThat(SqlInspector.referencedTables("SELECT * FROM invoices i, customers c WHERE c.id = i.customer_id"))
                .containsExactly("customers", "invoices");
    }

    @Test
    void schemaQualifiedAndQuotedNamesAreNormalised() {
        assertThat(SqlInspector.referencedTables("SELECT * FROM \"PUBLIC\".\"SALARY\""))
                .containsExactly("salary");
    }

    @Test
    void subqueryTablesAreFound() {
        assertThat(SqlInspector.referencedTables(
                "SELECT name FROM employees WHERE id IN (SELECT employee_id FROM salary)"))
                .containsExactly("employees", "salary");
    }

    @Test
    void informationSchemaIsMarkedAsSuch() {
        assertThat(SqlInspector.referencedTables("SELECT * FROM information_schema.columns"))
                .containsExactly("information_schema");
    }

    @Test
    void stringsAndCommentsAreIgnored() {
        assertThat(SqlInspector.referencedTables("SELECT 'from salary' FROM invoices -- join salary\n/* update salary */"))
                .containsExactly("invoices");
    }

    @Test
    void writeStatementsExposeTheirTargetTable() {
        assertThat(SqlInspector.referencedTables("DELETE FROM invoices WHERE id = 'INV-3001'"))
                .containsExactly("invoices");
        assertThat(SqlInspector.referencedTables("UPDATE customers SET country = 'X'"))
                .containsExactly("customers");
        assertThat(SqlInspector.referencedTables("INSERT INTO salary (employee_id) VALUES ('E-9')"))
                .containsExactly("salary");
    }

    @Test
    void queriesWithoutTablesReturnEmptySet() {
        assertThat(SqlInspector.referencedTables("SELECT 1")).isEmpty();
        assertThat(SqlInspector.referencedTables("")).isEmpty();
        assertThat(SqlInspector.referencedTables(null)).isEmpty();
    }
}
