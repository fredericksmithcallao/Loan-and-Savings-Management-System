package com.scc.dao;

import java.sql.SQLException;

/** Savings deposits, withdrawal requests and their review by the admin. */
public class SavingsDao extends BaseDao {

    private final AdminLogDao adminLog = new AdminLogDao();
    private final NotificationDao notifications = new NotificationDao();

    public boolean hasAccount(int userId) throws SQLException {
        return scalar("SELECT COUNT(*) FROM savings_accounts WHERE user_id = ?", userId) > 0;
    }

    public double getBalance(int userId) throws SQLException {
        return scalar("SELECT balance FROM savings_accounts WHERE user_id = ?", userId);
    }

    /** INSERT: deposit of 100 - 1,000. The trigger adds it to the balance (max 100,000). */
    public int deposit(int userId, double amount) throws SQLException {
        if (!hasAccount(userId)) throw new IllegalArgumentException("You do not have a savings account (Premium members only).");
        return insert("INSERT INTO savings_transactions (savings_id, category, amount, status, processed_at) "
                        + "SELECT savings_id, 'DEPOSIT', ?, 'COMPLETED', datetime('now','localtime') FROM savings_accounts WHERE user_id = ?",
                amount, userId);
    }

    /** INSERT: withdrawal request form (500 - 5,000; max 5 requests and 5,000 per day). A PENDING transaction is created by trigger. */
    public int requestWithdrawal(int userId, double amount) throws SQLException {
        if (!hasAccount(userId)) throw new IllegalArgumentException("You do not have a savings account (Premium members only).");
        return insert("INSERT INTO withdrawal_requests (savings_id, amount) "
                + "SELECT savings_id, ? FROM savings_accounts WHERE user_id = ?", amount, userId);
    }

    /** UPDATE: admin approves or rejects a withdrawal request (a rejection needs a note) and the member is notified. */
    public boolean reviewWithdrawal(int requestId, int adminId, boolean approve, String note) throws SQLException {
        String status = approve ? "APPROVED" : "REJECTED";
        return DatabaseConnection.inTransaction(c -> {
            int rows = update("UPDATE withdrawal_requests SET status = ?, reviewed_by = ?, "
                            + "reviewed_at = datetime('now','localtime'), admin_note = ? WHERE request_id = ? AND status = 'PENDING'",
                    status, adminId, note, requestId);
            if (rows == 0) return false;
            int userId = (int) scalar("SELECT s.user_id FROM withdrawal_requests r JOIN savings_accounts s ON s.savings_id = r.savings_id "
                    + "WHERE r.request_id = ?", requestId);
            double amount = scalar("SELECT amount FROM withdrawal_requests WHERE request_id = ?", requestId);
            String message = approve
                    ? String.format("Your withdrawal request of PHP %,.2f was approved. You will receive the amount within the day.", amount)
                    : "Your withdrawal request was rejected: " + note;
            notifications.send(userId, adminId, "SYSTEM", approve ? "Withdrawal approved" : "Withdrawal rejected", message);
            adminLog.log(adminId, "WITHDRAWAL_" + status, "withdrawal_requests", requestId,
                    (approve ? "Approved" : "Rejected") + " withdrawal request #" + requestId);
            return true;
        });
    }
}
