package com.scc.dao;

import com.scc.util.ConsoleTable;

import java.sql.SQLException;
import java.util.List;

/** All read-only queries (SELECT, JOIN, WHERE, ORDER BY, aggregates, GROUP BY). Results are printed as tables or cards. */
public class ReportDao extends BaseDao {

    private static final String AGE_SQL = "CAST((julianday('now','localtime') - julianday(p.birthday)) / 365.25 AS INTEGER)";

    /* ================================ MEMBER SIDE ================================ */

    /** One member's full profile (personal, bank, employment) with the verified tag. */
    public boolean profile(int userId) throws SQLException {
        return ConsoleTable.printCard("Profile",
                "SELECT u.user_id AS \"User ID\", u.username AS \"Username\", u.account_type AS \"Account Type\", u.account_status AS \"Account Status\", "
                        + "p.full_name AS \"Name\", p.address AS \"Address\", COALESCE(p.gender,'-') AS \"Gender\", p.birthday AS \"Birthday\", " + AGE_SQL + " AS \"Age\", "
                        + "p.email AS \"Email\", p.contact_number AS \"Contact Number\", p.tin_number AS \"TIN\", "
                        + "CASE p.is_verified WHEN 1 THEN 'VERIFIED' ELSE 'NOT VERIFIED' END AS \"Verified\", "
                        + "b.bank_name AS \"Bank\", b.account_number AS \"Bank Account No.\", b.card_holder_name AS \"Card Holder\", "
                        + "e.company_name AS \"Company\", e.company_address AS \"Company Address\", e.company_phone AS \"Company (HR) Phone\", "
                        + "e.position AS \"Position\", e.monthly_earnings AS \"Monthly Earnings\" "
                        + "FROM users u JOIN user_profiles p ON p.user_id = u.user_id "
                        + "LEFT JOIN bank_details b ON b.user_id = u.user_id LEFT JOIN employment_info e ON e.user_id = u.user_id "
                        + "WHERE u.user_id = ?", userId);
    }

    public int myLoans(int userId) throws SQLException {
        return ConsoleTable.printOrMessage("My loans", "You have no loans yet.",
                "SELECT loan_id, principal_amount AS amount, interest_amount AS 'interest (3%)', received_amount AS received, "
                        + "term_months AS months, status, payment_status AS repayment, rejection_reason AS 'reason (if rejected)', applied_at "
                        + "FROM loans WHERE user_id = ? ORDER BY loan_id DESC", userId);
    }

    public int loanTransactions(int userId) throws SQLException {
        return ConsoleTable.printOrMessage("Loan transactions", "No loan transactions yet.",
                "SELECT loan_transaction_id AS no, transaction_code AS \"Transaction ID\", transaction_type AS type, "
                        + "amount_before, amount_after, term_before, term_after, status, remarks, created_at "
                        + "FROM loan_transactions WHERE user_id = ? ORDER BY loan_transaction_id DESC", userId);
    }

    /** The billing page: unpaid bills of this member, or "No bills to pay". */
    public int currentBills(int userId) throws SQLException {
        return ConsoleTable.printOrMessage("Billing - current bills", "No bills to pay",
                "SELECT billing_id, loan_id, installment_no AS no, date_generated, due_date, amount_due AS 'amount (no interest)', "
                        + "interest_amount AS interest, penalty_amount AS penalty, total_amount AS total, status "
                        + "FROM v_billing_history WHERE user_id = ? AND status <> 'COMPLETED' ORDER BY due_date", userId);
    }

    /** A billing statement in the required format. userId = null lets the admin view any statement. */
    public boolean billingStatement(Integer userId, int billingId) throws SQLException {
        return ConsoleTable.printCard("Billing statement #" + billingId,
                "SELECT b.date_generated AS \"Date Generated\", p.full_name AS \"Borrower\", p.address AS \"Borrower Address\", "
                        + "p.contact_number AS \"Borrower Contact\", u.account_type AS \"Account Type\", "
                        + "l.principal_amount AS \"Loaned Amount\", l.received_amount AS \"Received Amount\", "
                        + "b.installment_no || ' of ' || l.term_months AS \"Installment\", "
                        + "b.amount_due AS \"Amount to pay this month (no interest)\", "
                        + "l.interest_amount AS \"Interest 3% (deducted when released)\", b.penalty_amount AS \"Penalty 2%\", "
                        + "b.total_amount AS \"TOTAL\", b.due_date AS \"Due Date\", b.status AS \"Status\" "
                        + "FROM billing_statements b JOIN loans l ON l.loan_id = b.loan_id JOIN users u ON u.user_id = l.user_id "
                        + "JOIN user_profiles p ON p.user_id = u.user_id WHERE b.billing_id = ? AND (? IS NULL OR l.user_id = ?)",
                billingId, userId, userId);
    }

    /** Billing history, level 1: the years in which this member was billed. */
    public List<String> billingYears(int userId) throws SQLException {
        return strings("SELECT DISTINCT bill_year FROM v_billing_history WHERE user_id = ? ORDER BY bill_year DESC", userId);
    }

    /** Billing history, level 2: the months of one year. */
    public List<String> billingMonths(int userId, String year) throws SQLException {
        ConsoleTable.print("Billing history " + year + " - months",
                "SELECT bill_month AS month, COUNT(*) AS bills, SUM(total_amount) AS total, GROUP_CONCAT(DISTINCT status) AS statuses "
                        + "FROM v_billing_history WHERE user_id = ? AND bill_year = ? GROUP BY bill_month ORDER BY bill_month", userId, year);
        return strings("SELECT DISTINCT bill_month FROM v_billing_history WHERE user_id = ? AND bill_year = ? ORDER BY bill_month", userId, year);
    }

    /** Billing history, level 3: the bills of one month. */
    public void billingOfMonth(int userId, String year, String month) throws SQLException {
        ConsoleTable.print("Bills of " + year + "-" + month,
                "SELECT billing_id, loan_id, installment_no AS no, date_generated, due_date, amount_due, penalty_amount AS penalty, total_amount AS total, status, paid_at "
                        + "FROM v_billing_history WHERE user_id = ? AND bill_year = ? AND bill_month = ? ORDER BY due_date", userId, year, month);
    }

    public void billingOfUser(int userId) throws SQLException {
        ConsoleTable.printOrMessage("Billing statements of user " + userId, "No billing statements.",
                "SELECT billing_id, loan_id, installment_no AS no, due_date, total_amount AS total, status FROM v_billing_history "
                        + "WHERE user_id = ? ORDER BY due_date DESC", userId);
    }

    /**
     * Savings transactions with optional filters: userId (null = everybody), category
     * (DEPOSIT / WITHDRAWAL / MONEY_BACK, null = all) and a transaction ID to search for (null = all).
     */
    public int savingsTransactions(Integer userId, String category, String code) throws SQLException {
        return ConsoleTable.printOrMessage("Savings transactions", "No transactions found.",
                "SELECT t.transaction_id AS no, t.transaction_code AS \"Transaction ID\", u.username, t.category, t.amount, t.status, t.created_at AS date "
                        + "FROM savings_transactions t JOIN savings_accounts s ON s.savings_id = t.savings_id JOIN users u ON u.user_id = s.user_id "
                        + "WHERE (? IS NULL OR u.user_id = ?) AND (? IS NULL OR t.category = ?) AND (? IS NULL OR t.transaction_code = ?) "
                        + "ORDER BY t.transaction_id DESC", userId, userId, category, category, code, code);
    }

    public void myWithdrawalRequests(int userId) throws SQLException {
        ConsoleTable.printOrMessage("My withdrawal requests", "No withdrawal requests yet.",
                "SELECT r.request_id, r.amount, r.status, r.requested_at, r.admin_note AS note FROM withdrawal_requests r "
                        + "JOIN savings_accounts s ON s.savings_id = r.savings_id WHERE s.user_id = ? ORDER BY r.request_id DESC", userId);
    }

    public int notifications(int userId) throws SQLException {
        return ConsoleTable.printOrMessage("Notifications", "No notifications.",
                "SELECT sent_at, channel, subject, message, CASE is_read WHEN 0 THEN 'NEW' ELSE '' END AS new "
                        + "FROM notifications WHERE user_id = ? ORDER BY notification_id DESC", userId);
    }

    /* ================================ ADMIN SIDE ================================= */

    public void allUsers() throws SQLException {
        ConsoleTable.print("All users",
                "SELECT user_id, username, account_type AS type, account_status AS status, full_name, age, CASE is_verified WHEN 1 THEN 'VERIFIED' ELSE '-' END AS verified "
                        + "FROM v_user_details ORDER BY user_id");
    }

    /** WHERE + ORDER BY chosen by the admin. A filter of null means "any". sortChoice: 1 id, 2 username, 3 name, 4 age. */
    public void searchUsers(String accountType, String status, int sortChoice) throws SQLException {
        String orderBy = switch (sortChoice) {
            case 2 -> "username";
            case 3 -> "full_name";
            case 4 -> "age DESC";
            default -> "user_id";
        };
        ConsoleTable.print("Users (filtered / sorted)",
                "SELECT user_id, username, account_type AS type, account_status AS status, full_name, age, email FROM v_user_details "
                        + "WHERE (? IS NULL OR account_type = ?) AND (? IS NULL OR account_status = ?) ORDER BY " + orderBy,
                accountType, accountType, status, status);
    }

    /** Admin view: loans / savings / billing per user. */
    public void userOverview() throws SQLException {
        ConsoleTable.print("Loans / Savings / Billing per user",
                "SELECT u.user_id, u.username, u.account_type AS type, u.account_status AS status, "
                        + "(SELECT COUNT(*) FROM loans l WHERE l.user_id = u.user_id AND l.status = 'APPROVED') AS loans, "
                        + "(SELECT COALESCE(SUM(l.principal_amount),0) FROM loans l WHERE l.user_id = u.user_id AND l.status = 'APPROVED') AS borrowed, "
                        + "COALESCE((SELECT s.balance FROM savings_accounts s WHERE s.user_id = u.user_id), 0) AS savings, "
                        + "(SELECT COUNT(*) FROM billing_statements b JOIN loans l ON l.loan_id = b.loan_id WHERE l.user_id = u.user_id AND b.status = 'OVERDUE') AS overdue_bills "
                        + "FROM users u ORDER BY u.user_id");
    }

    public int pendingRegistrations() throws SQLException {
        return ConsoleTable.printOrMessage("Pending registration applications", "No pending registrations.",
                "SELECT a.application_id, u.username, p.full_name, u.account_type AS type, e.company_name AS company, a.submitted_at "
                        + "FROM registration_applications a JOIN users u ON u.user_id = a.user_id JOIN user_profiles p ON p.user_id = u.user_id "
                        + "LEFT JOIN employment_info e ON e.user_id = u.user_id WHERE a.status = 'PENDING' ORDER BY a.submitted_at");
    }

    public void registrationDetails(int applicationId) throws SQLException {
        ConsoleTable.printCard("Application #" + applicationId,
                "SELECT u.username AS \"Username\", u.account_type AS \"Account Type\", p.full_name AS \"Name\", p.address AS \"Address\", "
                        + "p.birthday || ' (age ' || " + AGE_SQL + " || ')' AS \"Birthday\", p.email AS \"Email\", p.contact_number AS \"Contact\", "
                        + "p.tin_number AS \"TIN (confirm with BIR)\", b.bank_name || ' / ' || b.account_number AS \"Bank / Account No.\", "
                        + "b.card_holder_name AS \"Card Holder\", e.company_name AS \"Company (verify employment)\", e.company_address AS \"Company Address\", "
                        + "e.company_phone AS \"Company HR Phone\", e.position AS \"Position\", e.monthly_earnings AS \"Monthly Earnings\" "
                        + "FROM registration_applications a JOIN users u ON u.user_id = a.user_id JOIN user_profiles p ON p.user_id = u.user_id "
                        + "LEFT JOIN bank_details b ON b.user_id = u.user_id LEFT JOIN employment_info e ON e.user_id = u.user_id "
                        + "WHERE a.application_id = ?", applicationId);
        ConsoleTable.print("Submitted documents",
                "SELECT document_id, document_type, file_path, CASE is_legit WHEN 1 THEN 'LEGIT' WHEN 0 THEN 'NOT LEGIT' ELSE 'not checked' END AS check_result "
                        + "FROM submitted_documents WHERE application_id = ? ORDER BY document_id", applicationId);
    }

    public void registrationResults() throws SQLException {
        ConsoleTable.print("Registration approval and rejection records",
                "SELECT a.application_id, u.username, a.status, ad.username AS reviewed_by, a.reviewed_at, a.rejection_reason, a.delete_after "
                        + "FROM registration_applications a JOIN users u ON u.user_id = a.user_id "
                        + "LEFT JOIN admins ad ON ad.admin_id = a.reviewed_by ORDER BY a.application_id");
    }

    public int pendingLoans() throws SQLException {
        return ConsoleTable.printOrMessage("Pending loan requests", "No pending loan requests.",
                "SELECT l.loan_id, u.username, p.full_name, u.account_type AS type, l.principal_amount AS amount, l.term_months AS months, "
                        + "l.received_amount AS will_receive, e.monthly_earnings AS earnings, b.bank_name AS bank, l.applied_at "
                        + "FROM loans l JOIN users u ON u.user_id = l.user_id JOIN user_profiles p ON p.user_id = u.user_id "
                        + "LEFT JOIN employment_info e ON e.user_id = u.user_id LEFT JOIN bank_details b ON b.user_id = u.user_id "
                        + "WHERE l.status = 'PENDING' ORDER BY l.applied_at");
    }

    public void allLoans() throws SQLException {
        ConsoleTable.print("All loans",
                "SELECT l.loan_id, u.username, l.principal_amount AS amount, l.interest_amount AS interest, l.received_amount AS received, "
                        + "l.term_months AS months, l.status, l.payment_status AS repayment, l.rejection_reason FROM loans l "
                        + "JOIN users u ON u.user_id = l.user_id ORDER BY l.loan_id");
    }

    public int pendingWithdrawals() throws SQLException {
        return ConsoleTable.printOrMessage("Pending withdrawal requests", "No pending withdrawal requests.",
                "SELECT r.request_id, u.username, r.amount, s.balance AS current_savings, "
                        + "CASE WHEN s.balance >= r.amount THEN 'sufficient' ELSE 'NOT sufficient' END AS balance_check, "
                        + "b.bank_name AS bank, b.account_number AS account_no, r.requested_at "
                        + "FROM withdrawal_requests r JOIN savings_accounts s ON s.savings_id = r.savings_id JOIN users u ON u.user_id = s.user_id "
                        + "LEFT JOIN bank_details b ON b.user_id = u.user_id WHERE r.status = 'PENDING' ORDER BY r.requested_at");
    }

    public void allWithdrawals() throws SQLException {
        ConsoleTable.print("All withdrawal requests",
                "SELECT r.request_id, u.username, r.amount, r.status, r.requested_at, ad.username AS reviewed_by, r.admin_note "
                        + "FROM withdrawal_requests r JOIN savings_accounts s ON s.savings_id = r.savings_id JOIN users u ON u.user_id = s.user_id "
                        + "LEFT JOIN admins ad ON ad.admin_id = r.reviewed_by ORDER BY r.request_id DESC");
    }

    public void allBillingStatements() throws SQLException {
        ConsoleTable.print("All billing statements",
                "SELECT b.billing_id, u.username, b.loan_id, b.installment_no AS no, b.date_generated, b.due_date, b.amount_due, "
                        + "b.penalty_amount AS penalty, b.total_amount AS total, b.status FROM billing_statements b "
                        + "JOIN loans l ON l.loan_id = b.loan_id JOIN users u ON u.user_id = l.user_id ORDER BY b.due_date DESC, u.username");
    }

    public void companyIncome() throws SQLException {
        ConsoleTable.print("Company income and money back",
                "SELECT ci.income_year AS year, ci.total_income, c.rate, c.total_allocation, c.premium_member_count AS members, c.amount_per_member "
                        + "FROM company_income ci LEFT JOIN money_back_computations c ON c.income_id = ci.income_id ORDER BY ci.income_year DESC");
    }

    public void moneyBackAllocations() throws SQLException {
        ConsoleTable.print("Money back allocations (credited to savings)",
                "SELECT ci.income_year AS year, u.username, a.amount, t.status, t.transaction_code AS \"Transaction ID\" "
                        + "FROM money_back_allocations a JOIN money_back_computations c ON c.computation_id = a.computation_id "
                        + "JOIN company_income ci ON ci.income_id = c.income_id JOIN users u ON u.user_id = a.user_id "
                        + "JOIN savings_transactions t ON t.transaction_id = a.savings_transaction_id ORDER BY ci.income_year DESC, u.username");
    }

    public void blockedEmails() throws SQLException {
        ConsoleTable.printOrMessage("Blocked email addresses", "No blocked emails.",
                "SELECT bl.email, bl.reason, ad.username AS blocked_by, bl.blocked_at FROM blocked_emails bl "
                        + "LEFT JOIN admins ad ON ad.admin_id = bl.blocked_by ORDER BY bl.blocked_id");
    }

    public void adminActivity() throws SQLException {
        ConsoleTable.print("Administrative activity records",
                "SELECT l.log_id, a.username AS admin, l.action_type, l.description, l.logged_at FROM admin_activity_logs l "
                        + "LEFT JOIN admins a ON a.admin_id = l.admin_id ORDER BY l.log_id DESC LIMIT 25");
    }

    /* ================================ ANALYTICS ================================== */

    /** COUNT, SUM, AVG, MIN, MAX over the approved loans. */
    public void loanStatistics() throws SQLException {
        ConsoleTable.print("Loan statistics (COUNT, SUM, AVG, MIN, MAX)",
                "SELECT COUNT(*) AS loans, SUM(principal_amount) AS total_lent, AVG(principal_amount) AS average, "
                        + "MIN(principal_amount) AS smallest, MAX(principal_amount) AS largest FROM loans WHERE status = 'APPROVED'");
    }

    /** GROUP BY: total loans per user. */
    public void loansPerUser() throws SQLException {
        ConsoleTable.print("Total loans per user (GROUP BY)",
                "SELECT u.username, COUNT(l.loan_id) AS loans, SUM(l.principal_amount) AS total_borrowed, AVG(l.principal_amount) AS average "
                        + "FROM loans l JOIN users u ON u.user_id = l.user_id WHERE l.status = 'APPROVED' "
                        + "GROUP BY u.user_id, u.username ORDER BY total_borrowed DESC");
    }

    /** GROUP BY: loans per status. */
    public void loansPerStatus() throws SQLException {
        ConsoleTable.print("Loans per status (GROUP BY)",
                "SELECT status, COUNT(*) AS loans, SUM(principal_amount) AS total FROM loans GROUP BY status ORDER BY status");
    }

    /** GROUP BY: savings transactions per category and status. */
    public void savingsSummary() throws SQLException {
        ConsoleTable.print("Savings transactions per category and status (GROUP BY)",
                "SELECT category, status, COUNT(*) AS transactions, SUM(amount) AS total, MIN(amount) AS smallest, MAX(amount) AS largest "
                        + "FROM savings_transactions GROUP BY category, status ORDER BY category, status");
    }

    /** GROUP BY: billing per status. */
    public void billingSummary() throws SQLException {
        ConsoleTable.print("Billing statements per status (GROUP BY)",
                "SELECT status, COUNT(*) AS bills, SUM(total_amount) AS total, SUM(penalty_amount) AS penalties FROM billing_statements GROUP BY status ORDER BY status");
    }

    /** GROUP BY: users per account type and status. */
    public void usersSummary() throws SQLException {
        ConsoleTable.print("Users per account type and status (GROUP BY)",
                "SELECT account_type AS type, account_status AS status, COUNT(*) AS users FROM users GROUP BY account_type, account_status ORDER BY account_type, account_status");
    }

    /** Admin-only section: the company's total earnings (3% interest of approved loans + penalties charged). */
    public void companyEarnings() throws SQLException {
        ConsoleTable.print("Total earnings of the company",
                "SELECT (SELECT COALESCE(SUM(interest_amount),0) FROM loans WHERE status = 'APPROVED') AS interest_earned, "
                        + "(SELECT COALESCE(SUM(penalty_amount),0) FROM billing_statements) AS penalties_charged, "
                        + "(SELECT COALESCE(SUM(interest_amount),0) FROM loans WHERE status = 'APPROVED') "
                        + "+ (SELECT COALESCE(SUM(penalty_amount),0) FROM billing_statements) AS total_earnings");
    }
}
