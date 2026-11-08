package com.scc.dao;

import java.sql.SQLException;
import java.util.UUID;

/** Billing statements, payments and overdue handling. */
public class BillingDao extends BaseDao {

    private static final double PENALTY_RATE = 0.02;   // charged only on the month that was paid late

    /**
     * INSERT: creates the next monthly statement of an approved loan. Due date = today + 28 days.
     * Returns the billing id, or -1 when every installment already has a statement.
     */
    public int generateNextStatement(int loanId) throws SQLException {
        return DatabaseConnection.inTransaction(c -> {
            int next = (int) scalar("SELECT COALESCE(MAX(installment_no), 0) + 1 FROM billing_statements WHERE loan_id = ?", loanId);
            int term = (int) scalar("SELECT term_months FROM loans WHERE loan_id = ? AND status = 'APPROVED'", loanId);
            if (term == 0 || next > term) return -1;
            double principal = scalar("SELECT principal_amount FROM loans WHERE loan_id = ?", loanId);
            double monthly = Math.round(principal / term * 100.0) / 100.0;
            return insert("INSERT INTO billing_statements (loan_id, installment_no, due_date, amount_due, total_amount) "
                    + "VALUES (?, ?, date('now','localtime','+28 days'), ?, ?)", loanId, next, monthly, monthly);
        });
    }

    /** INSERT: the next monthly statement for every ongoing loan whose latest bill has reached its due date. */
    public int generateDueStatements() throws SQLException {
        return update("INSERT INTO billing_statements (loan_id, installment_no, date_generated, due_date, amount_due, total_amount) "
                + "SELECT l.loan_id, b.max_no + 1, b.last_due, date(b.last_due, '+28 days'), "
                + "round(l.principal_amount * 1.0 / l.term_months, 2), round(l.principal_amount * 1.0 / l.term_months, 2) "
                + "FROM loans l JOIN (SELECT loan_id, MAX(installment_no) AS max_no, MAX(due_date) AS last_due "
                + "FROM billing_statements GROUP BY loan_id) b ON b.loan_id = l.loan_id "
                + "WHERE l.status = 'APPROVED' AND l.payment_status = 'ONGOING' AND b.max_no < l.term_months "
                + "AND b.last_due <= date('now','localtime')");
    }

    /** How much is still unpaid on this member's bill (0 when it does not exist, is not theirs, or is already paid). */
    public double amountToPay(int userId, int billingId) throws SQLException {
        return scalar("SELECT round(b.total_amount - COALESCE((SELECT SUM(p.amount_paid) FROM loan_payments p WHERE p.billing_id = b.billing_id), 0), 2) "
                + "FROM billing_statements b JOIN loans l ON l.loan_id = b.loan_id "
                + "WHERE b.billing_id = ? AND l.user_id = ? AND b.status <> 'COMPLETED'", billingId, userId);
    }

    /** INSERT: pays the whole unpaid amount of a bill; the trigger marks it COMPLETED. Returns the amount paid. */
    public double payBillInFull(int userId, int billingId, String method) throws SQLException {
        double amount = amountToPay(userId, billingId);
        if (amount <= 0) throw new IllegalArgumentException("That bill does not exist, is not yours, or is already paid.");
        insert("INSERT INTO loan_payments (billing_id, amount_paid, payment_method, reference_no) VALUES (?, ?, ?, ?)",
                billingId, amount, method, "PAY-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        return amount;
    }

    /**
     * UPDATE: unpaid bills past their due date become OVERDUE with a 2% penalty, and the borrowers of
     * those bills are DISABLED. Runs when the program starts, so no cron job is needed.
     */
    public int refreshOverdueBills() throws SQLException {
        return DatabaseConnection.inTransaction(c -> {
            int overdue = update("UPDATE billing_statements SET status = 'OVERDUE', "
                    + "penalty_amount = round(amount_due * ?, 2), "
                    + "total_amount = round(amount_due + interest_amount + round(amount_due * ?, 2), 2) "
                    + "WHERE status = 'PENDING' AND due_date < date('now','localtime')", PENALTY_RATE, PENALTY_RATE);
            update("UPDATE users SET account_status = 'DISABLED' WHERE account_status = 'ACTIVE' AND user_id IN "
                    + "(SELECT l.user_id FROM billing_statements b JOIN loans l ON l.loan_id = b.loan_id WHERE b.status = 'OVERDUE')");
            return overdue;
        });
    }
}
