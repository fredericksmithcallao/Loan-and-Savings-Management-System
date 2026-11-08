package com.scc.dao;

import java.sql.SQLException;

/** Messages sent to members (email / in-system). */
public class NotificationDao extends BaseDao {

    public void send(int userId, Integer adminId, String channel, String subject, String message) throws SQLException {
        update("INSERT INTO notifications (user_id, sent_by, channel, subject, message) VALUES (?, ?, ?, ?, ?)",
                userId, adminId, channel, subject, message);
    }

    public int unreadCount(int userId) throws SQLException {
        return (int) scalar("SELECT COUNT(*) FROM notifications WHERE user_id = ? AND is_read = 0", userId);
    }

    public void markAllRead(int userId) throws SQLException {
        update("UPDATE notifications SET is_read = 1 WHERE user_id = ? AND is_read = 0", userId);
    }
}
