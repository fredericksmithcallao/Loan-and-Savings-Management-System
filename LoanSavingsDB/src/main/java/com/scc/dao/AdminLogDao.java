package com.scc.dao;

import java.sql.SQLException;

/** Administrative activity records. */
public class AdminLogDao extends BaseDao {

    public void log(int adminId, String actionType, String targetTable, int targetId, String description) throws SQLException {
        update("INSERT INTO admin_activity_logs (admin_id, action_type, target_table, target_id, description) VALUES (?, ?, ?, ?, ?)",
                adminId, actionType, targetTable, targetId, description);
    }
}
