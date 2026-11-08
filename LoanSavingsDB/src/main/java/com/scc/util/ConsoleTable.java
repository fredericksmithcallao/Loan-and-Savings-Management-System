package com.scc.util;

import com.scc.dao.DatabaseConnection;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/** Runs a SELECT and prints the result as an aligned table, or as a one-record "card". */
public class ConsoleTable {

    /** Prints a table. Returns the number of rows found. */
    public static int print(String title, String sql, Object... params) throws SQLException {
        return printOrMessage(title, "(no records)", sql, params);
    }

    /** Same as print, but shows a custom message when there are no rows (e.g. "No bills to pay"). */
    public static int printOrMessage(String title, String emptyMessage, String sql, Object... params) throws SQLException {
        System.out.println("\n-- " + title + " --");
        List<String[]> rows = new ArrayList<>();
        String[] headers = fetch(sql, rows, params);

        if (rows.isEmpty()) {
            System.out.println(emptyMessage);
            return 0;
        }

        int[] w = new int[headers.length];
        for (int i = 0; i < w.length; i++) w[i] = headers[i].length();
        for (String[] r : rows) for (int i = 0; i < w.length; i++) w[i] = Math.max(w[i], r[i].length());

        StringBuilder border = new StringBuilder("+");
        StringBuilder fmt = new StringBuilder("|");
        for (int width : w) {
            border.append("-".repeat(width + 2)).append("+");
            fmt.append(" %-").append(width).append("s |");
        }
        fmt.append("%n");

        System.out.println(border);
        System.out.printf(fmt.toString(), (Object[]) headers);
        System.out.println(border);
        for (String[] r : rows) System.out.printf(fmt.toString(), (Object[]) r);
        System.out.println(border);
        System.out.println("Rows: " + rows.size());
        return rows.size();
    }

    /** Prints the first row of the query as "Label : value" lines. Returns false when nothing was found. */
    public static boolean printCard(String title, String sql, Object... params) throws SQLException {
        System.out.println("\n== " + title + " ==");
        List<String[]> rows = new ArrayList<>();
        String[] headers = fetch(sql, rows, params);
        if (rows.isEmpty()) {
            System.out.println("(not found)");
            return false;
        }
        int width = 0;
        for (String h : headers) width = Math.max(width, h.length());
        String[] row = rows.get(0);
        for (int i = 0; i < headers.length; i++) {
            System.out.printf("  %-" + width + "s : %s%n", headers[i], row[i]);
        }
        return true;
    }

    private static String[] fetch(String sql, List<String[]> rows, Object... params) throws SQLException {
        try (PreparedStatement ps = DatabaseConnection.getConnection().prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) ps.setObject(i + 1, params[i]);
            try (ResultSet rs = ps.executeQuery()) {
                ResultSetMetaData md = rs.getMetaData();
                int cols = md.getColumnCount();
                String[] headers = new String[cols];
                for (int i = 0; i < cols; i++) headers[i] = md.getColumnLabel(i + 1);
                while (rs.next()) {
                    String[] row = new String[cols];
                    for (int i = 0; i < cols; i++) {
                        Object v = rs.getObject(i + 1);
                        row[i] = v == null ? "-" : (v instanceof Double d ? String.format("%.2f", d) : v.toString());
                    }
                    rows.add(row);
                }
                return headers;
            }
        }
    }
}
