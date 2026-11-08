package com.scc.dao;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

/** Login lookups and the "is this username / email / TIN already used" checks used by registration. */
public class AuthDao extends BaseDao {

    /** Who is logged in. Admins have no account type. registrationStatus is PENDING / APPROVED / REJECTED for members. */
    public record Account(int id, String username, String fullName, boolean admin,
                          String accountType, String accountStatus, String registrationStatus) {
    }

    private static final String USER_SQL =
            "SELECT u.user_id, u.username, p.full_name, u.account_type, u.account_status, "
                    + "(SELECT a.status FROM registration_applications a WHERE a.user_id = u.user_id ORDER BY a.application_id DESC LIMIT 1) "
                    + "FROM users u JOIN user_profiles p ON p.user_id = u.user_id ";

    /** Returns the account when username and password hash match (admins first, then members), otherwise null. */
    public Account authenticate(String username, String passwordHash) throws SQLException {
        try (PreparedStatement ps = DatabaseConnection.getConnection().prepareStatement(
                "SELECT admin_id, username, full_name FROM admins WHERE username = ? AND password_hash = ?")) {
            bind(ps, username, passwordHash);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return new Account(rs.getInt(1), rs.getString(2), rs.getString(3), true, null, "ACTIVE", "APPROVED");
            }
        }
        try (PreparedStatement ps = DatabaseConnection.getConnection().prepareStatement(
                USER_SQL + "WHERE u.username = ? AND u.password_hash = ?")) {
            bind(ps, username, passwordHash);
            return readUser(ps);
        }
    }

    /** Reloads a member (account type or status may have been changed by the admin). */
    public Account findUser(int userId) throws SQLException {
        try (PreparedStatement ps = DatabaseConnection.getConnection().prepareStatement(USER_SQL + "WHERE u.user_id = ?")) {
            bind(ps, userId);
            return readUser(ps);
        }
    }

    private Account readUser(PreparedStatement ps) throws SQLException {
        try (ResultSet rs = ps.executeQuery()) {
            if (!rs.next()) return null;
            return new Account(rs.getInt(1), rs.getString(2), rs.getString(3), false, rs.getString(4), rs.getString(5), rs.getString(6));
        }
    }

    public boolean usernameTaken(String username) throws SQLException {
        return scalar("SELECT (SELECT COUNT(*) FROM users WHERE username = ?) + (SELECT COUNT(*) FROM admins WHERE username = ?)",
                username, username) > 0;
    }

    public boolean emailRegistered(String email) throws SQLException {
        return scalar("SELECT COUNT(*) FROM user_profiles WHERE email = ?", email) > 0;
    }

    public boolean emailBlocked(String email) throws SQLException {
        return scalar("SELECT COUNT(*) FROM blocked_emails WHERE email = ?", email) > 0;
    }

    public boolean tinTaken(String tin) throws SQLException {
        return scalar("SELECT COUNT(*) FROM user_profiles WHERE tin_number = ?", tin) > 0;
    }

    public int premiumCount() throws SQLException {
        return (int) scalar("SELECT COUNT(*) FROM users WHERE account_type = 'PREMIUM'");
    }
}
