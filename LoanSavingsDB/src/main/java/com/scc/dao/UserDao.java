package com.scc.dao;

import java.sql.SQLException;
import java.util.List;

/** Users, registration/verification, account type & status, blocked emails. */
public class UserDao extends BaseDao {

    private final AdminLogDao adminLog = new AdminLogDao();
    private final NotificationDao notifications = new NotificationDao();

    /** Everything on the registration form. */
    public record Registration(String username, String passwordHash, String accountType,
                               String fullName, String address, String gender, String birthday,
                               String email, String contactNumber, String tinNumber,
                               String bankName, String bankAccountNumber, String cardHolderName,
                               String companyName, String companyAddress, String companyPhone,
                               String position, double monthlyEarnings,
                               String proofOfBillingPath, String validIdPath, String coePath) {
    }

    /** INSERT: saves the user, profile, bank, employment, application (PENDING) and 3 documents as one transaction. */
    public int registerUser(Registration r) throws SQLException {
        return DatabaseConnection.inTransaction(c -> {
            int userId = insert("INSERT INTO users (username, password_hash, account_type) VALUES (?, ?, ?)",
                    r.username(), r.passwordHash(), r.accountType());
            update("INSERT INTO user_profiles (user_id, full_name, address, gender, birthday, email, contact_number, tin_number) "
                            + "VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                    userId, r.fullName(), r.address(), r.gender(), r.birthday(), r.email(), r.contactNumber(), r.tinNumber());
            update("INSERT INTO bank_details (user_id, bank_name, account_number, card_holder_name) VALUES (?, ?, ?, ?)",
                    userId, r.bankName(), r.bankAccountNumber(), r.cardHolderName());
            update("INSERT INTO employment_info (user_id, company_name, company_address, company_phone, position, monthly_earnings) "
                            + "VALUES (?, ?, ?, ?, ?, ?)",
                    userId, r.companyName(), r.companyAddress(), r.companyPhone(), r.position(), r.monthlyEarnings());
            int applicationId = insert("INSERT INTO registration_applications (user_id) VALUES (?)", userId);
            String docSql = "INSERT INTO submitted_documents (application_id, document_type, file_path) VALUES (?, ?, ?)";
            update(docSql, applicationId, "PROOF_OF_BILLING", r.proofOfBillingPath());
            update(docSql, applicationId, "VALID_ID_PRIMARY", r.validIdPath());
            update(docSql, applicationId, "COE", r.coePath());
            return userId;
        });
    }

    public boolean isPendingApplication(int applicationId) throws SQLException {
        return scalar("SELECT COUNT(*) FROM registration_applications WHERE application_id = ? AND status = 'PENDING'", applicationId) > 0;
    }

    public List<String> documentIds(int applicationId) throws SQLException {
        return strings("SELECT document_id FROM submitted_documents WHERE application_id = ? ORDER BY document_id", applicationId);
    }

    /** UPDATE: admin marks a submitted document as legit (true) or not legit (false). */
    public void markDocument(int documentId, boolean legit) throws SQLException {
        update("UPDATE submitted_documents SET is_legit = ? WHERE document_id = ?", legit ? 1 : 0, documentId);
    }

    /** UPDATE: admin confirms whether the TIN (checked with BIR) and the company (checked with the employer) are legit. */
    public void setVerification(int applicationId, boolean tinLegit, boolean companyLegit) throws SQLException {
        update("UPDATE registration_applications SET tin_verified = ?, company_verified = ? WHERE application_id = ?",
                tinLegit ? 1 : 0, companyLegit ? 1 : 0, applicationId);
    }

    /** INSERT: sends an email notification to the applicant (e.g. a document is not legit). */
    public void notifyApplicant(int applicationId, int adminId, String subject, String message) throws SQLException {
        int userId = (int) scalar("SELECT user_id FROM registration_applications WHERE application_id = ?", applicationId);
        notifications.send(userId, adminId, "EMAIL", subject, message);
    }

    /**
     * UPDATE: approves a registration. Only possible when every document, the TIN and the company were
     * marked legit. The trigger adds the verified tag; Premium members also get their savings account.
     */
    public boolean approveRegistration(int applicationId, int adminId) throws SQLException {
        return DatabaseConnection.inTransaction(c -> {
            int rows = update("UPDATE registration_applications SET status = 'APPROVED', reviewed_by = ?, "
                    + "reviewed_at = datetime('now','localtime') WHERE application_id = ? AND status = 'PENDING' "
                    + "AND tin_verified = 1 AND company_verified = 1 "
                    + "AND NOT EXISTS (SELECT 1 FROM submitted_documents d WHERE d.application_id = registration_applications.application_id "
                    + "AND COALESCE(d.is_legit, 0) = 0)", adminId, applicationId);
            if (rows == 0) return false;
            update("INSERT OR IGNORE INTO savings_accounts (user_id) SELECT a.user_id FROM registration_applications a "
                    + "JOIN users u ON u.user_id = a.user_id WHERE a.application_id = ? AND u.account_type = 'PREMIUM'", applicationId);
            notifyApplicant(applicationId, adminId, "Registration approved", "Your registration was approved. You can now log in and apply for a loan.");
            adminLog.log(adminId, "REGISTRATION_APPROVED", "registration_applications", applicationId,
                    "Approved registration application #" + applicationId);
            return true;
        });
    }

    /** UPDATE: admin rejects a registration with a reason (deleted automatically after 30 days). */
    public boolean rejectRegistration(int applicationId, int adminId, String reason) throws SQLException {
        return DatabaseConnection.inTransaction(c -> {
            int rows = update("UPDATE registration_applications SET status = 'REJECTED', reviewed_by = ?, "
                    + "reviewed_at = datetime('now','localtime'), rejection_reason = ? "
                    + "WHERE application_id = ? AND status = 'PENDING'", adminId, reason, applicationId);
            if (rows == 0) return false;
            notifyApplicant(applicationId, adminId, "Registration rejected",
                    "Your registration was rejected: " + reason + ". The application will be deleted after 30 days.");
            adminLog.log(adminId, "REGISTRATION_REJECTED", "registration_applications", applicationId,
                    "Rejected registration application #" + applicationId + ": " + reason);
            return true;
        });
    }

    /** DELETE: removes rejected registrations older than 30 days (profile, bank, documents... are removed with them). */
    public int deleteExpiredRejectedRegistrations() throws SQLException {
        return update("DELETE FROM users WHERE user_id IN (SELECT user_id FROM registration_applications "
                + "WHERE status = 'REJECTED' AND delete_after <= date('now','localtime'))");
    }

    /** INSERT: blocks an email address from registering. */
    public void blockEmail(String email, int adminId, String reason) throws SQLException {
        DatabaseConnection.inTransaction(c -> {
            update("INSERT INTO blocked_emails (email, reason, blocked_by) VALUES (?, ?, ?)", email, reason, adminId);
            adminLog.log(adminId, "EMAIL_BLOCKED", "blocked_emails", 0, "Blocked email " + email);
            return null;
        });
    }

    /** DELETE: removes an email from the blocked list. */
    public boolean unblockEmail(String email, int adminId) throws SQLException {
        return DatabaseConnection.inTransaction(c -> {
            int rows = update("DELETE FROM blocked_emails WHERE email = ?", email);
            if (rows > 0) adminLog.log(adminId, "EMAIL_UNBLOCKED", "blocked_emails", 0, "Unblocked email " + email);
            return rows > 0;
        });
    }

    /** UPDATE: admin changes the account type (members cannot change it themselves). Premium gets a savings account. */
    public boolean updateAccountType(int userId, String accountType, int adminId) throws SQLException {
        return DatabaseConnection.inTransaction(c -> {
            int rows = update("UPDATE users SET account_type = ? WHERE user_id = ?", accountType, userId);
            if (rows == 0) return false;
            if (accountType.equals("PREMIUM")) {
                update("INSERT OR IGNORE INTO savings_accounts (user_id) VALUES (?)", userId);
            }
            adminLog.log(adminId, "ACCOUNT_TYPE_CHANGED", "users", userId, "Account type of user " + userId + " set to " + accountType);
            return true;
        });
    }

    /** UPDATE: admin enables / disables an account. */
    public boolean updateAccountStatus(int userId, String status, int adminId) throws SQLException {
        return DatabaseConnection.inTransaction(c -> {
            int rows = update("UPDATE users SET account_status = ? WHERE user_id = ?", status, userId);
            if (rows > 0) adminLog.log(adminId, "ACCOUNT_STATUS_CHANGED", "users", userId,
                    "Account status of user " + userId + " set to " + status);
            return rows > 0;
        });
    }

    /** Reads one text column of the member's own profile (only the two editable columns are allowed). */
    public String profileValue(String column, int userId) throws SQLException {
        String sql = switch (column) {
            case "address" -> "SELECT address FROM user_profiles WHERE user_id = ?";
            case "contact_number" -> "SELECT contact_number FROM user_profiles WHERE user_id = ?";
            default -> throw new IllegalArgumentException("Column not allowed: " + column);
        };
        List<String> values = strings(sql, userId);
        return values.isEmpty() ? "" : values.get(0);
    }

    /** UPDATE: a member manages their own details (but never the account type). */
    public boolean updateContactDetails(int userId, String address, String contactNumber) throws SQLException {
        return update("UPDATE user_profiles SET address = ?, contact_number = ? WHERE user_id = ?",
                address, contactNumber, userId) > 0;
    }

    /**
     * Premium accounts whose savings stayed at 0 for 3 months go back to Basic.
     * Runs when the program starts, so no cron job is needed.
     */
    public int downgradeInactivePremium() throws SQLException {
        return update("UPDATE users SET account_type = 'BASIC' WHERE user_id IN (SELECT user_id FROM v_downgrade_candidates)");
    }
}
