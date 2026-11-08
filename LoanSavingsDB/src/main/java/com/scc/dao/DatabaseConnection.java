package com.scc.dao;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Handles the single SQLite connection to loan_savings.db (the file can be opened in Letos)
 * and wraps multi-step work in a transaction.
 *
 * Guardrail: SQLite ignores foreign keys unless they are switched on, so
 * "PRAGMA foreign_keys = ON;" runs every time the connection is opened.
 */
public class DatabaseConnection {

    private static final String URL = "jdbc:sqlite:loan_savings.db";
    private static Connection connection;
    private static int txDepth = 0;

    /** A block of database work that can throw SQLException. */
    public interface SqlWork<T> {
        T run(Connection connection) throws SQLException;
    }

    public static Connection getConnection() throws SQLException {
        if (connection == null || connection.isClosed()) {
            connection = DriverManager.getConnection(URL);
            try (Statement st = connection.createStatement()) {
                st.execute("PRAGMA foreign_keys = ON");   // guardrail: enforce FKs on every connection
            }
        }
        return connection;
    }

    /**
     * Runs the work as one transaction: everything is saved together (commit) or nothing is
     * saved (rollback). Calls inside another transaction simply join it.
     */
    public static <T> T inTransaction(SqlWork<T> work) throws SQLException {
        Connection c = getConnection();
        if (txDepth > 0) {
            txDepth++;
            try {
                return work.run(c);
            } finally {
                txDepth--;
            }
        }
        c.setAutoCommit(false);
        txDepth = 1;
        try {
            T result = work.run(c);
            c.commit();
            return result;
        } catch (SQLException | RuntimeException e) {
            c.rollback();
            throw e;
        } finally {
            txDepth = 0;
            c.setAutoCommit(true);
        }
    }

    public static void close() {
        try {
            if (connection != null && !connection.isClosed()) connection.close();
        } catch (SQLException ignored) {
        }
    }
}
