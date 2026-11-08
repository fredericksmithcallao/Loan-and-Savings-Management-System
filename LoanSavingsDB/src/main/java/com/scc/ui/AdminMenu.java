package com.scc.ui;

import com.scc.AppContext;
import com.scc.dao.AuthDao;
import com.scc.util.Validator;

import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Admin menu. Admins manage registrations, loans, withdrawals and accounts, but have no loan or
 * savings of their own (admins are a separate table, so they can never loan, deposit or withdraw).
 */
public class AdminMenu {

    private final AppContext ctx;
    private final ConsoleInput in;

    public AdminMenu(AppContext ctx) {
        this.ctx = ctx;
        this.in = ctx.in;
    }

    public void show(AuthDao.Account admin) {
        boolean loggedIn = true;
        while (loggedIn) {
            System.out.println("\n--- ADMIN MENU: " + admin.fullName() + " ---");
            System.out.println(" 1. Users (list, search, details)");
            System.out.println(" 2. Registration Applications (review / approve / reject)");
            System.out.println(" 3. Edit Account Type / Status");
            System.out.println(" 4. Loan Requests (approve / reject)");
            System.out.println(" 5. Withdrawal Requests (approve / reject)");
            System.out.println(" 6. Savings Page (all transactions)");
            System.out.println(" 7. Billing Statements");
            System.out.println(" 8. Company Earnings & Money Back");
            System.out.println(" 9. Block / Unblock Email Addresses");
            System.out.println("10. Reports & Analytics");
            System.out.println("11. System Maintenance");
            System.out.println("12. Administrative Activity Records");
            System.out.println("13. Logout");
            try {
                switch (in.readLine("Choose an option: ")) {
                    case "1" -> usersMenu();
                    case "2" -> reviewRegistrations(admin);
                    case "3" -> editAccount(admin);
                    case "4" -> loanRequests(admin);
                    case "5" -> withdrawalRequests(admin);
                    case "6" -> savingsPage();
                    case "7" -> billingPage();
                    case "8" -> earningsMenu(admin);
                    case "9" -> emailMenu(admin);
                    case "10" -> reportsMenu();
                    case "11" -> maintenanceMenu();
                    case "12" -> ctx.reportDao.adminActivity();
                    case "13" -> {
                        loggedIn = false;
                        System.out.println("Logged out.");
                    }
                    default -> System.out.println("Invalid option.");
                }
            } catch (SQLException | IllegalArgumentException e) {
                System.out.println("Error: " + Validator.clean(e));
            }
        }
    }

    /* ---------------------------------- USERS ---------------------------------- */

    private void usersMenu() throws SQLException {
        boolean back = false;
        while (!back) {
            System.out.println("\n--- USERS ---");
            System.out.println("1. List all users");
            System.out.println("2. Search / filter / sort users");
            System.out.println("3. Loans / Savings / Billing per user");
            System.out.println("4. View one user's full details");
            System.out.println("0. Back");
            switch (in.readLine("Choose an option: ")) {
                case "1" -> ctx.reportDao.allUsers();
                case "2" -> searchUsers();
                case "3" -> ctx.reportDao.userOverview();
                case "4" -> userDetails();
                case "0" -> back = true;
                default -> System.out.println("Invalid option.");
            }
        }
    }

    private void searchUsers() throws SQLException {
        System.out.println("Account type:  1. Any   2. Basic   3. Premium");
        int t = in.readIntInRange("Choose: ", 1, 3);
        System.out.println("Account status:  1. Any   2. Active   3. Disabled");
        int s = in.readIntInRange("Choose: ", 1, 3);
        System.out.println("Sort by:  1. User ID   2. Username   3. Name   4. Age (oldest first)");
        int sort = in.readIntInRange("Choose: ", 1, 4);
        ctx.reportDao.searchUsers(t == 2 ? "BASIC" : t == 3 ? "PREMIUM" : null, s == 2 ? "ACTIVE" : s == 3 ? "DISABLED" : null, sort);
    }

    private void userDetails() throws SQLException {
        ctx.reportDao.allUsers();
        int id = in.readInt("User ID (0 = back): ");
        if (id == 0) return;
        if (!ctx.reportDao.profile(id)) return;
        ctx.reportDao.myLoans(id);
        ctx.reportDao.billingOfUser(id);
        ctx.reportDao.savingsTransactions(id, null, null);
    }

    /* ------------------------------- REGISTRATION ------------------------------ */

    private void reviewRegistrations(AuthDao.Account admin) throws SQLException {
        boolean back = false;
        while (!back) {
            System.out.println("\n--- REGISTRATION APPLICATIONS ---");
            System.out.println("1. Review a pending application");
            System.out.println("2. Approval / rejection records");
            System.out.println("0. Back");
            switch (in.readLine("Choose an option: ")) {
                case "1" -> reviewOne(admin);
                case "2" -> ctx.reportDao.registrationResults();
                case "0" -> back = true;
                default -> System.out.println("Invalid option.");
            }
        }
    }

    private void reviewOne(AuthDao.Account admin) throws SQLException {
        if (ctx.reportDao.pendingRegistrations() == 0) return;
        int id = in.readInt("Application ID to review (0 = back): ");
        if (id == 0) return;
        if (!ctx.userDao.isPendingApplication(id)) {
            System.out.println("There is no pending application with that ID.");
            return;
        }
        ctx.reportDao.registrationDetails(id);

        System.out.println("\nVerify each item. (TIN: confirm with the BIR.  Company: confirm with the company that the person is an employee.)");
        List<String> problems = new ArrayList<>();
        for (String docId : ctx.userDao.documentIds(id)) {
            boolean legit = in.confirm("Is document #" + docId + " legit?");
            ctx.userDao.markDocument(Integer.parseInt(docId), legit);
            if (!legit) problems.add("document #" + docId);
        }
        boolean tin = in.confirm("Is the TIN legit (confirmed with the BIR)?");
        boolean company = in.confirm("Is the company legit (employment confirmed)?");
        ctx.userDao.setVerification(id, tin, company);
        if (!tin) problems.add("TIN");
        if (!company) problems.add("company / employment");

        if (problems.isEmpty()) {
            if (in.confirm("Everything is verified. Approve this registration?")) {
                System.out.println(ctx.userDao.approveRegistration(id, admin.id()) ? "Registration APPROVED. The account now has the verified tag." : "Could not approve.");
            }
            return;
        }

        System.out.println("Not legit: " + String.join(", ", problems));
        ctx.userDao.notifyApplicant(id, admin.id(), "Registration could not be verified",
                "We could not verify the following: " + String.join(", ", problems) + ". Please check your details and documents.");
        System.out.println("An email notification was sent to the applicant.");
        if (in.confirm("Reject this registration now? (it will be deleted automatically after 30 days)")) {
            String reason = in.readRequired("Reason for rejection: ");
            System.out.println(ctx.userDao.rejectRegistration(id, admin.id(), reason) ? "Registration REJECTED." : "Could not reject.");
        }
    }

    /* ------------------------------ ACCOUNT TYPE / STATUS ----------------------- */

    private void editAccount(AuthDao.Account admin) throws SQLException {
        ctx.reportDao.allUsers();
        int id = in.readInt("User ID to edit (0 = back): ");
        if (id == 0) return;
        System.out.println("1. Change account type   2. Change account status   0. Cancel");
        switch (in.readIntInRange("Choose: ", 0, 2)) {
            case 1 -> {
                System.out.println("1. Basic   2. Premium");
                String type = in.readIntInRange("Choose: ", 1, 2) == 2 ? "PREMIUM" : "BASIC";
                if (in.confirm("Set user " + id + " to " + type + "?")) {
                    System.out.println(ctx.userDao.updateAccountType(id, type, admin.id()) ? "Account type updated." : "User not found.");
                }
            }
            case 2 -> {
                System.out.println("1. Active   2. Disabled");
                String status = in.readIntInRange("Choose: ", 1, 2) == 1 ? "ACTIVE" : "DISABLED";
                if (in.confirm("Set user " + id + " to " + status + "?")) {
                    System.out.println(ctx.userDao.updateAccountStatus(id, status, admin.id()) ? "Account status updated." : "User not found.");
                }
            }
            default -> { }
        }
    }

    /* ---------------------------------- LOANS ---------------------------------- */

    private void loanRequests(AuthDao.Account admin) throws SQLException {
        boolean back = false;
        while (!back) {
            System.out.println("\n--- LOAN REQUESTS ---");
            System.out.println("1. Review pending loan requests");
            System.out.println("2. All loans");
            System.out.println("0. Back");
            switch (in.readLine("Choose an option: ")) {
                case "1" -> reviewLoan(admin);
                case "2" -> ctx.reportDao.allLoans();
                case "0" -> back = true;
                default -> System.out.println("Invalid option.");
            }
        }
    }

    private void reviewLoan(AuthDao.Account admin) throws SQLException {
        if (ctx.reportDao.pendingLoans() == 0) return;
        int id = in.readInt("Loan ID (0 = back): ");
        if (id == 0) return;
        int borrower = ctx.loanDao.borrowerOf(id);
        if (borrower == 0) {
            System.out.println("No such loan.");
            return;
        }
        ctx.reportDao.profile(borrower);        // the admin checks the user's account details first
        System.out.println("1. Approve (money is sent by bank transfer, borrower is notified)   2. Reject (a reason is required)   0. Cancel");
        switch (in.readIntInRange("Choose: ", 0, 2)) {
            case 1 -> {
                if (in.confirm("Approve loan #" + id + "?")) {
                    System.out.println(ctx.loanDao.approveLoan(id, admin.id())
                            ? "Loan APPROVED. First billing statement generated and borrower notified."
                            : "Only a PENDING loan can be approved.");
                }
            }
            case 2 -> {
                String reason = in.readRequired("Reason for rejection: ");
                System.out.println(ctx.loanDao.rejectLoan(id, admin.id(), reason) ? "Loan REJECTED. Borrower notified." : "Only a PENDING loan can be rejected.");
            }
            default -> { }
        }
    }

    /* ------------------------------- WITHDRAWALS -------------------------------- */

    private void withdrawalRequests(AuthDao.Account admin) throws SQLException {
        boolean back = false;
        while (!back) {
            System.out.println("\n--- WITHDRAWAL REQUESTS ---");
            System.out.println("1. Review pending requests");
            System.out.println("2. All requests");
            System.out.println("0. Back");
            switch (in.readLine("Choose an option: ")) {
                case "1" -> reviewWithdrawal(admin);
                case "2" -> ctx.reportDao.allWithdrawals();
                case "0" -> back = true;
                default -> System.out.println("Invalid option.");
            }
        }
    }

    private void reviewWithdrawal(AuthDao.Account admin) throws SQLException {
        if (ctx.reportDao.pendingWithdrawals() == 0) return;
        int id = in.readInt("Request ID (0 = back): ");
        if (id == 0) return;
        System.out.println("1. Approve (only if the savings are sufficient)   2. Reject (a note is required)   0. Cancel");
        switch (in.readIntInRange("Choose: ", 0, 2)) {
            case 1 -> {
                if (in.confirm("Approve withdrawal request #" + id + "? (you send the money manually to the member's bank account)")) {
                    System.out.println(ctx.savingsDao.reviewWithdrawal(id, admin.id(), true, null)
                            ? "Request APPROVED. The member was notified (amount received within the day)."
                            : "Only a PENDING request can be approved.");
                }
            }
            case 2 -> {
                String note = in.readRequired("Note / reason for rejection: ");
                System.out.println(ctx.savingsDao.reviewWithdrawal(id, admin.id(), false, note) ? "Request REJECTED. Member notified." : "Only a PENDING request can be rejected.");
            }
            default -> { }
        }
    }

    /* ----------------------------- SAVINGS / BILLING PAGES ----------------------- */

    private void savingsPage() throws SQLException {
        System.out.println("\n1. All transactions  2. Deposits only  3. Withdrawals only  4. Money back only  5. Search by transaction ID  6. One user's transactions  0. Back");
        switch (in.readLine("Choose: ")) {
            case "1" -> ctx.reportDao.savingsTransactions(null, null, null);
            case "2" -> ctx.reportDao.savingsTransactions(null, "DEPOSIT", null);
            case "3" -> ctx.reportDao.savingsTransactions(null, "WITHDRAWAL", null);
            case "4" -> ctx.reportDao.savingsTransactions(null, "MONEY_BACK", null);
            case "5" -> ctx.reportDao.savingsTransactions(null, null, in.readRequired("Transaction ID: ").toUpperCase());
            case "6" -> ctx.reportDao.savingsTransactions(in.readInt("User ID: "), null, null);
            default -> { }
        }
    }

    private void billingPage() throws SQLException {
        ctx.reportDao.allBillingStatements();
        int id = in.readInt("\nBilling ID to view the full statement (0 = back): ");
        if (id != 0 && !ctx.reportDao.billingStatement(null, id)) System.out.println("No such billing statement.");
    }

    /* ------------------------------ EARNINGS / MONEY BACK ------------------------ */

    private void earningsMenu(AuthDao.Account admin) throws SQLException {
        boolean back = false;
        while (!back) {
            System.out.println("\n--- COMPANY EARNINGS & MONEY BACK ---");
            System.out.println("1. Total earnings of the company");
            System.out.println("2. Company income and money back records");
            System.out.println("3. Record the company's total income for a year");
            System.out.println("4. Compute & credit money back to Premium members (2%)");
            System.out.println("0. Back");
            try {
                switch (in.readLine("Choose an option: ")) {
                    case "1" -> ctx.reportDao.companyEarnings();
                    case "2" -> {
                        ctx.reportDao.companyIncome();
                        ctx.reportDao.moneyBackAllocations();
                    }
                    case "3" -> {
                        int year = in.readIntInRange("Year: ", 2000, LocalDate.now().getYear());
                        double income = Double.parseDouble(in.readValid("Total income of the company in " + year + ": ", Validator::positiveNumber));
                        ctx.moneyBackDao.recordIncome(year, income, admin.id());
                        System.out.println("Income recorded.");
                    }
                    case "4" -> {
                        int year = in.readIntInRange("Year to compute: ", 2000, LocalDate.now().getYear());
                        System.out.println("Formula: (total income in the year x 0.02) / number of Premium members");
                        if (in.confirm("Credit the money back to every Premium member's savings?")) {
                            double each = ctx.moneyBackDao.computeAndCredit(year, admin.id());
                            System.out.printf("Done. Each Premium member received PHP %,.2f.%n", each);
                        }
                    }
                    case "0" -> back = true;
                    default -> System.out.println("Invalid option.");
                }
            } catch (SQLException | IllegalArgumentException e) {
                System.out.println("Error: " + Validator.clean(e));
            }
        }
    }

    /* ---------------------------------- EMAILS ---------------------------------- */

    private void emailMenu(AuthDao.Account admin) throws SQLException {
        ctx.reportDao.blockedEmails();
        System.out.println("\n1. Block an email address   2. Unblock an email address   0. Back");
        switch (in.readIntInRange("Choose: ", 0, 2)) {
            case 1 -> {
                String email = in.readValid("Email to block: ", Validator::email);
                ctx.userDao.blockEmail(email, admin.id(), in.readRequired("Reason: "));
                System.out.println("Email blocked. It can no longer be used to register.");
            }
            case 2 -> System.out.println(ctx.userDao.unblockEmail(in.readRequired("Email to unblock: "), admin.id()) ? "Email unblocked." : "That email is not on the blocked list.");
            default -> { }
        }
    }

    /* ---------------------------------- REPORTS --------------------------------- */

    private void reportsMenu() throws SQLException {
        boolean back = false;
        while (!back) {
            System.out.println("\n--- REPORTS & ANALYTICS ---");
            System.out.println(" 1. Loan statistics (COUNT, SUM, AVG, MIN, MAX)");
            System.out.println(" 2. Total loans per user (GROUP BY)");
            System.out.println(" 3. Loans per status (GROUP BY)");
            System.out.println(" 4. Savings transactions per category (GROUP BY)");
            System.out.println(" 5. Billing statements per status (GROUP BY)");
            System.out.println(" 6. Users per account type and status (GROUP BY)");
            System.out.println(" 7. Loans / Savings / Billing per user (JOIN)");
            System.out.println(" 8. Search / filter / sort users (WHERE, ORDER BY)");
            System.out.println(" 0. Back");
            switch (in.readLine("Choose an option: ")) {
                case "1" -> ctx.reportDao.loanStatistics();
                case "2" -> ctx.reportDao.loansPerUser();
                case "3" -> ctx.reportDao.loansPerStatus();
                case "4" -> ctx.reportDao.savingsSummary();
                case "5" -> ctx.reportDao.billingSummary();
                case "6" -> ctx.reportDao.usersSummary();
                case "7" -> ctx.reportDao.userOverview();
                case "8" -> searchUsers();
                case "0" -> back = true;
                default -> System.out.println("Invalid option.");
            }
        }
    }

    /* -------------------------------- MAINTENANCE ------------------------------- */

    private void maintenanceMenu() throws SQLException {
        boolean back = false;
        while (!back) {
            System.out.println("\n--- SYSTEM MAINTENANCE ---");
            System.out.println("1. Run system checks (monthly bills, overdue bills, Premium downgrade)");
            System.out.println("2. Delete rejected registrations older than 30 days");
            System.out.println("3. Reset the database to the original sample data");
            System.out.println("0. Back");
            switch (in.readLine("Choose an option: ")) {
                case "1" -> System.out.println(ctx.runSystemChecks());
                case "2" -> System.out.println("Deleted registrations: " + ctx.userDao.deleteExpiredRejectedRegistrations());
                case "3" -> {
                    if (in.readLine("This ERASES all changes. Type RESET to continue: ").equals("RESET")) {
                        ctx.initializer.reset();
                        System.out.println("Database reset. Please log in again.");
                        back = true;
                    } else {
                        System.out.println("Cancelled.");
                    }
                }
                case "0" -> back = true;
                default -> System.out.println("Invalid option.");
            }
        }
    }
}
