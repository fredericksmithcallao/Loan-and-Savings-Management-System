package com.scc.dao;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/**
 * Makes sure every table, trigger and view exists BEFORE the program runs.
 * The structure lives in src/main/resources/schema.sql and the demo records in sample_data.sql,
 * so the very same files can also be run directly inside Letos.
 */
public class DatabaseInitializer {

    /** Creates anything that is missing and loads the sample data only when the database is empty. */
    public void initialize() throws SQLException {
        runScript("/schema.sql");
        try (Statement st = DatabaseConnection.getConnection().createStatement();
             ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM users")) {
            if (rs.next() && rs.getInt(1) == 0) {
                runScript("/sample_data.sql");
            }
        }
    }

    /** Drops every table, trigger and view and rebuilds them with fresh sample data. */
    public void reset() throws SQLException {
        Connection c = DatabaseConnection.getConnection();
        try (Statement st = c.createStatement()) {
            st.execute("PRAGMA foreign_keys = OFF");
            for (String type : new String[]{"view", "trigger", "table"}) {
                List<String> names = new ArrayList<>();
                try (ResultSet rs = st.executeQuery(
                        "SELECT name FROM sqlite_master WHERE type = '" + type + "' AND name NOT LIKE 'sqlite_%'")) {
                    while (rs.next()) names.add(rs.getString(1));
                }
                for (String name : names) {
                    st.execute("DROP " + type.toUpperCase() + " IF EXISTS \"" + name + "\"");
                }
            }
            st.execute("PRAGMA foreign_keys = ON");
        }
        initialize();
    }

    /** Runs a .sql file from the classpath. Statements are separated by blank lines. */
    private void runScript(String resource) throws SQLException {
        List<String> statements = new ArrayList<>();
        try (InputStream in = DatabaseInitializer.class.getResourceAsStream(resource)) {
            if (in == null) throw new SQLException("Missing resource: " + resource);
            BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            StringBuilder current = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.isBlank()) {
                    flush(current, statements);
                } else if (!line.trim().startsWith("--")) {
                    current.append(line).append('\n');
                }
            }
            flush(current, statements);
        } catch (IOException e) {
            throw new SQLException("Could not read " + resource, e);
        }

        try (Statement st = DatabaseConnection.getConnection().createStatement()) {
            for (String sql : statements) st.execute(sql);
        }
    }

    private void flush(StringBuilder current, List<String> statements) {
        String sql = current.toString().trim();
        if (!sql.isEmpty()) statements.add(sql);
        current.setLength(0);
    }
}
