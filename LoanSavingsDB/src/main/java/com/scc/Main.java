package com.scc;

import com.scc.dao.DatabaseConnection;
import com.scc.ui.Authentication;
import com.scc.ui.ConsoleInput;

import java.sql.SQLException;
import java.util.Scanner;

/**
 * Startup entry point only.
 * Flow:  Initialize database -> create the shared DAOs & input -> run system checks -> Authentication.start()
 */
public class Main {

    public static void main(String[] args) {
        Scanner scanner = new Scanner(System.in);
        try {
            // 1. Make sure the tables, triggers and views exist (sample data is loaded only into an empty database)
            new com.scc.dao.DatabaseInitializer().initialize();

            // 2. Shared DAOs and the single Scanner
            AppContext ctx = new AppContext(new ConsoleInput(scanner));

            // 3. Overdue bills, monthly bills and Premium downgrades (no cron job needed)
            String checks = ctx.runSystemChecks();
            System.out.println("[System checks] " + checks);

            // 4. Hand control to the login / registration screen
            new Authentication(ctx).start();
        } catch (SQLException e) {
            System.out.println("Database error: " + e.getMessage());
        } catch (IllegalStateException e) {
            System.out.println("\nInput closed. Goodbye!");
        } finally {
            DatabaseConnection.close();
            scanner.close();
        }
    }
}
