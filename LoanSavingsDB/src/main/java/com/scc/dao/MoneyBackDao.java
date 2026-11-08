package com.scc.dao;

import java.sql.SQLException;

/** Annual company income and the 2% money back shared by all Premium members. */
public class MoneyBackDao extends BaseDao {

    private static final double RATE = 0.02;

    /** INSERT: the company's total income for one year. */
    public int recordIncome(int year, double totalIncome, int adminId) throws SQLException {
        return insert("INSERT INTO company_income (income_year, total_income, recorded_by) VALUES (?, ?, ?)",
                year, totalIncome, adminId);
    }

    /**
     * (Total income in a year x 0.02) / total number of Premium users, credited to each
     * Premium member's savings. Everything is saved together or not at all.
     * Returns the amount each member received.
     */
    public double computeAndCredit(int year, int adminId) throws SQLException {
        return DatabaseConnection.inTransaction(c -> {
            int incomeId = (int) scalar("SELECT income_id FROM company_income WHERE income_year = ?", year);
            double income = scalar("SELECT total_income FROM company_income WHERE income_year = ?", year);
            if (incomeId == 0) throw new SQLException("No company income recorded for " + year);

            update("INSERT OR IGNORE INTO savings_accounts (user_id) SELECT user_id FROM users WHERE account_type = 'PREMIUM'");
            int members = (int) scalar("SELECT COUNT(*) FROM users WHERE account_type = 'PREMIUM'");
            if (members == 0) throw new SQLException("There are no Premium members to share the money back with");

            double total = income * RATE;
            double perMember = Math.round(total / members * 100.0) / 100.0;
            int computationId = insert("INSERT INTO money_back_computations (income_id, rate, total_allocation, premium_member_count, "
                    + "amount_per_member, computed_by) VALUES (?, ?, ?, ?, ?, ?)", incomeId, RATE, total, members, perMember, adminId);

            // one savings transaction + one allocation record per Premium member
            for (int userId : premiumUserIds()) {
                int txnId = insert("INSERT INTO savings_transactions (savings_id, category, amount, status, processed_at, remarks) "
                        + "SELECT savings_id, 'MONEY_BACK', ?, 'COMPLETED', datetime('now','localtime'), ? "
                        + "FROM savings_accounts WHERE user_id = ?", perMember, "Money back earnings " + year, userId);
                update("INSERT INTO money_back_allocations (computation_id, user_id, savings_transaction_id, amount) VALUES (?, ?, ?, ?)",
                        computationId, userId, txnId, perMember);
            }
            return perMember;
        });
    }

    private java.util.List<Integer> premiumUserIds() throws SQLException {
        java.util.List<Integer> ids = new java.util.ArrayList<>();
        try (java.sql.PreparedStatement ps = DatabaseConnection.getConnection()
                .prepareStatement("SELECT user_id FROM users WHERE account_type = 'PREMIUM' ORDER BY user_id");
             java.sql.ResultSet rs = ps.executeQuery()) {
            while (rs.next()) ids.add(rs.getInt(1));
        }
        return ids;
    }
}
