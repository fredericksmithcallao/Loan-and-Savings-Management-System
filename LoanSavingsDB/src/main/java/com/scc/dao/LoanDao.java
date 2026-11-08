package com.scc.dao;

import java.sql.SQLException;

/** Loan applications, approval / rejection and loan transactions. */
public class LoanDao extends BaseDao {

    private static final double INTEREST_RATE = 0.03;   // charged once, deducted from the amount received

    private final BillingDao billingDao = new BillingDao();
    private final AdminLogDao adminLog = new AdminLogDao();
    private final NotificationDao notifications = new NotificationDao();

    /** What a member may still borrow: credit limit, amount in use by unfinished loans, and the longest payable term. */
    public record CreditInfo(int creditLimit, int inUse, int maxTermMonths) {
        public int remaining() {
            return creditLimit - inUse;
        }
    }

    /** The user id of the borrower of a loan (0 when the loan does not exist). */
    public int borrowerOf(int loanId) throws SQLException {
        return (int) scalar("SELECT user_id FROM loans WHERE loan_id = ?", loanId);
    }

    public CreditInfo creditInfo(int userId) throws SQLException {
        int limit = (int) scalar("SELECT COALESCE((SELECT credit_limit FROM loan_limits WHERE user_id = ?), 10000)", userId);
        int term = (int) scalar("SELECT COALESCE((SELECT max_term_months FROM loan_limits WHERE user_id = ?), 12)", userId);
        int used = (int) scalar("SELECT COALESCE(SUM(principal_amount), 0) FROM loans "
                + "WHERE user_id = ? AND status IN ('PENDING','APPROVED') AND payment_status = 'ONGOING'", userId);
        return new CreditInfo(limit, used, term);
    }

    /**
     * INSERT: a member applies for a loan (5,000 and up, in thousands). CHECK constraints and trigger
     * trg_loan_rules reject invalid amounts, terms and limits.
     */
    public int applyForLoan(int userId, int principal, int termMonths) throws SQLException {
        double interest = principal * INTEREST_RATE;
        double received = principal - interest;
        return DatabaseConnection.inTransaction(c -> {
            int loanId = insert("INSERT INTO loans (user_id, principal_amount, interest_rate, interest_amount, received_amount, term_months) "
                    + "VALUES (?, ?, ?, ?, ?, ?)", userId, principal, INTEREST_RATE, interest, received, termMonths);
            update("INSERT INTO loan_transactions (user_id, loan_id, transaction_type, amount_after, term_after) "
                    + "VALUES (?, ?, 'LOAN_REQUEST', ?, ?)", userId, loanId, principal, termMonths);
            return loanId;
        });
    }

    /** UPDATE: admin approves the loan, the money is released, the first billing statement is generated and the borrower is notified. */
    public boolean approveLoan(int loanId, int adminId) throws SQLException {
        return DatabaseConnection.inTransaction(c -> {
            int rows = update("UPDATE loans SET status = 'APPROVED', reviewed_by = ?, reviewed_at = datetime('now','localtime'), "
                    + "released_at = date('now','localtime') WHERE loan_id = ? AND status = 'PENDING'", adminId, loanId);
            if (rows == 0) return false;
            update("UPDATE loan_transactions SET status = 'APPROVED', reviewed_by = ? "
                    + "WHERE loan_id = ? AND transaction_type = 'LOAN_REQUEST'", adminId, loanId);
            billingDao.generateNextStatement(loanId);
            int userId = (int) scalar("SELECT user_id FROM loans WHERE loan_id = ?", loanId);
            double received = scalar("SELECT received_amount FROM loans WHERE loan_id = ?", loanId);
            notifications.send(userId, adminId, "EMAIL", "Loan approved",
                    String.format("Your loan #%d was approved. PHP %,.2f will be sent to your bank account by bank transfer.", loanId, received));
            adminLog.log(adminId, "LOAN_APPROVED", "loans", loanId, "Approved loan #" + loanId);
            return true;
        });
    }

    /** UPDATE: admin rejects the loan and must give a reason (the borrower is notified). */
    public boolean rejectLoan(int loanId, int adminId, String reason) throws SQLException {
        return DatabaseConnection.inTransaction(c -> {
            int rows = update("UPDATE loans SET status = 'REJECTED', rejection_reason = ?, reviewed_by = ?, "
                    + "reviewed_at = datetime('now','localtime') WHERE loan_id = ? AND status = 'PENDING'", reason, adminId, loanId);
            if (rows == 0) return false;
            update("UPDATE loan_transactions SET status = 'REJECTED', remarks = ?, reviewed_by = ? "
                    + "WHERE loan_id = ? AND transaction_type = 'LOAN_REQUEST'", reason, adminId, loanId);
            int userId = (int) scalar("SELECT user_id FROM loans WHERE loan_id = ?", loanId);
            notifications.send(userId, adminId, "EMAIL", "Loan rejected", "Your loan #" + loanId + " was rejected: " + reason);
            adminLog.log(adminId, "LOAN_REJECTED", "loans", loanId, "Rejected loan #" + loanId + ": " + reason);
            return true;
        });
    }

    /** DELETE: a member withdraws one of their own loan applications that is still PENDING. */
    public boolean cancelPendingLoan(int loanId, int userId) throws SQLException {
        return DatabaseConnection.inTransaction(c -> {
            update("DELETE FROM loan_transactions WHERE loan_id = ? AND status = 'PENDING' AND user_id = ?", loanId, userId);
            return update("DELETE FROM loans WHERE loan_id = ? AND status = 'PENDING' AND user_id = ?", loanId, userId) > 0;
        });
    }
}
