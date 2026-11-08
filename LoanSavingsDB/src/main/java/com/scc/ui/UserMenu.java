package com.scc.ui;

import com.scc.AppContext;
import com.scc.dao.AuthDao;
import com.scc.dao.LoanDao;
import com.scc.util.Validator;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/** Menu for Basic and Premium members. Savings and money back are for Premium members only. */
public class UserMenu {

    private final AppContext ctx;
    private final ConsoleInput in;

    public UserMenu(AppContext ctx) {
        this.ctx = ctx;
        this.in = ctx.in;
    }

    public void show(AuthDao.Account start) {
        int userId = start.id();
        boolean loggedIn = true;
        while (loggedIn) {
            try {
                AuthDao.Account me = ctx.authDao.findUser(userId);     // the admin may have changed type / status
                if (me == null || "DISABLED".equals(me.accountStatus())) {
                    System.out.println("Your account is no longer active. Logging out.");
                    return;
                }
                int unread = ctx.notificationDao.unreadCount(userId);
                System.out.println("\n--- MEMBER MENU: " + me.fullName() + " [" + me.accountType() + "] ---");
                System.out.println("1. My Profile");
                System.out.println("2. Update My Details");
                System.out.println("3. Apply for a Loan");
                System.out.println("4. My Loans & Loan Transactions");
                System.out.println("5. Billing (bills, payment, history)");
                System.out.println("6. Savings & Money Back" + (me.accountType().equals("PREMIUM") ? "" : "  (Premium only)"));
                System.out.println("7. Notifications" + (unread > 0 ? "  (" + unread + " new)" : ""));
                System.out.println("8. Logout");
                switch (in.readLine("Choose an option: ")) {
                    case "1" -> ctx.reportDao.profile(userId);
                    case "2" -> updateDetails(userId);
                    case "3" -> applyForLoan(userId);
                    case "4" -> myLoans(userId);
                    case "5" -> billingMenu(userId);
                    case "6" -> savingsMenu(me);
                    case "7" -> {
                        ctx.reportDao.notifications(userId);
                        ctx.notificationDao.markAllRead(userId);
                    }
                    case "8" -> {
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

    /* -------------------------------- DETAILS -------------------------------- */

    private void updateDetails(int userId) throws SQLException {
        ctx.reportDao.profile(userId);
        System.out.println("\nYou can change your address and contact number. (The account type can only be changed by the admin.)");
        System.out.println("Leave a field empty to keep it.");
        String address = in.readLine("New address: ");
        String contact;
        while (true) {
            contact = in.readLine("New contact number (09XXXXXXXXX): ");
            if (contact.isEmpty() || Validator.phPhone(contact) == null) break;
            System.out.println(Validator.phPhone(contact));
        }
        if (address.isEmpty() && contact.isEmpty()) {
            System.out.println("Nothing changed.");
            return;
        }
        String finalAddress = address.isEmpty() ? currentValue("address", userId) : address;
        String finalContact = contact.isEmpty() ? currentValue("contact_number", userId) : contact;
        System.out.println(ctx.userDao.updateContactDetails(userId, finalAddress, finalContact) ? "Details updated." : "Could not update.");
    }

    private String currentValue(String column, int userId) throws SQLException {
        return ctx.userDao.profileValue(column, userId);
    }

    /* ---------------------------------- LOANS ---------------------------------- */

    private void applyForLoan(int userId) throws SQLException {
        LoanDao.CreditInfo credit = ctx.loanDao.creditInfo(userId);
        System.out.println("\n---- APPLY FOR A LOAN ----");
        System.out.printf("Your credit limit : PHP %,d%n", credit.creditLimit());
        System.out.printf("In use            : PHP %,d%n", credit.inUse());
        System.out.printf("Available to loan : PHP %,d%n", credit.remaining());
        if (credit.remaining() < 5000) {
            System.out.println("You cannot apply right now. The minimum loan is PHP 5,000 and your available limit is lower.");
            return;
        }

        List<Integer> terms = new ArrayList<>(List.of(1, 3, 6, 12));
        for (int t = 15; t <= credit.maxTermMonths(); t += 3) terms.add(t);
        if (!terms.contains(credit.maxTermMonths())) terms.add(credit.maxTermMonths());
        System.out.println("Payable months you can choose: " + terms);

        int amount;
        while (true) {
            amount = in.readInt("Loan amount (PHP 5,000 to " + String.format("%,d", credit.remaining()) + ", in thousands, 0 to cancel): ");
            if (amount == 0) return;
            if (amount < 5000 || amount > credit.remaining() || amount % 1000 != 0) {
                System.out.println("The amount must be at least 5,000, not more than " + credit.remaining() + ", and in thousands (e.g. 5000, 6000).");
            } else {
                break;
            }
        }
        int months;
        while (true) {
            months = in.readInt("Payable months " + terms + " (0 to cancel): ");
            if (months == 0) return;
            if (terms.contains(months)) break;
            System.out.println("Choose one of: " + terms);
        }

        double interest = amount * 0.03;
        System.out.println("\n--- Loan summary ---");
        System.out.printf("Loan amount        : PHP %,.2f%n", (double) amount);
        System.out.printf("Interest 3%% (once) : PHP %,.2f  (deducted right away)%n", interest);
        System.out.printf("You will receive   : PHP %,.2f%n", amount - interest);
        System.out.printf("Monthly payment    : about PHP %,.2f for %d month(s), due 28 days after release%n", (double) amount / months, months);
        if (!in.confirm("Submit this loan application?")) return;

        int loanId = ctx.loanDao.applyForLoan(userId, amount, months);
        System.out.println("Loan application #" + loanId + " submitted. Status: PENDING (waiting for the admin).");
    }

    private void myLoans(int userId) throws SQLException {
        ctx.reportDao.myLoans(userId);
        ctx.reportDao.loanTransactions(userId);
        int id = in.readInt("\nEnter a loan ID to CANCEL a pending application (0 = back): ");
        if (id == 0) return;
        if (!in.confirm("Cancel (delete) loan application #" + id + "?")) return;
        System.out.println(ctx.loanDao.cancelPendingLoan(id, userId)
                ? "Loan application cancelled."
                : "Only your own PENDING loan applications can be cancelled.");
    }

    /* ---------------------------------- BILLING --------------------------------- */

    private void billingMenu(int userId) throws SQLException {
        boolean back = false;
        while (!back) {
            System.out.println("\n--- BILLING ---");
            System.out.println("1. Billing page (current bills)");
            System.out.println("2. View a billing statement");
            System.out.println("3. Pay a bill");
            System.out.println("4. Billing history (year > month)");
            System.out.println("0. Back");
            switch (in.readLine("Choose an option: ")) {
                case "1" -> ctx.reportDao.currentBills(userId);
                case "2" -> {
                    int id = in.readInt("Billing ID (0 = back): ");
                    if (id != 0 && !ctx.reportDao.billingStatement(userId, id)) System.out.println("No such billing statement on your account.");
                }
                case "3" -> payBill(userId);
                case "4" -> billingHistory(userId);
                case "0" -> back = true;
                default -> System.out.println("Invalid option.");
            }
        }
    }

    private void payBill(int userId) throws SQLException {
        if (ctx.reportDao.currentBills(userId) == 0) return;
        int id = in.readInt("Billing ID to pay (0 = back): ");
        if (id == 0) return;
        double amount = ctx.billingDao.amountToPay(userId, id);
        if (amount <= 0) {
            System.out.println("That bill does not exist, is not yours, or is already paid.");
            return;
        }
        ctx.reportDao.billingStatement(userId, id);
        System.out.printf("%nAmount to pay now: PHP %,.2f%n", amount);
        System.out.println("Payment method:  1. Bank transfer   2. Cash   3. Online   0. Cancel");
        int m = in.readIntInRange("Choose: ", 0, 3);
        if (m == 0 || !in.confirm("Confirm payment?")) return;
        String method = switch (m) {
            case 2 -> "CASH";
            case 3 -> "ONLINE";
            default -> "BANK_TRANSFER";
        };
        double paid = ctx.billingDao.payBillInFull(userId, id, method);
        System.out.printf("Payment of PHP %,.2f received. The bill is now COMPLETED.%n", paid);
    }

    private void billingHistory(int userId) throws SQLException {
        List<String> years = ctx.reportDao.billingYears(userId);
        if (years.isEmpty()) {
            System.out.println("No billing history yet.");
            return;
        }
        System.out.println("Years with bills: " + years);
        String year = in.readLine("Year (empty = back): ");
        if (year.isEmpty()) return;
        if (!years.contains(year)) {
            System.out.println("No bills in that year.");
            return;
        }
        List<String> months = ctx.reportDao.billingMonths(userId, year);
        String month = in.readLine("Month, e.g. " + months.get(0) + " (empty = back): ");
        if (month.isEmpty()) return;
        if (month.length() == 1) month = "0" + month;
        if (!months.contains(month)) {
            System.out.println("No bills in that month.");
            return;
        }
        ctx.reportDao.billingOfMonth(userId, year, month);
    }

    /* ---------------------------------- SAVINGS --------------------------------- */

    private void savingsMenu(AuthDao.Account me) throws SQLException {
        int userId = me.id();
        if (!me.accountType().equals("PREMIUM")) {
            System.out.println("\nSavings and Money Back earnings are for Premium members only. Ask the admin about upgrading your account.");
            return;
        }
        boolean back = false;
        while (!back) {
            System.out.printf("%n--- SAVINGS  (balance: PHP %,.2f of 100,000 max) ---%n", ctx.savingsDao.getBalance(userId));
            System.out.println("1. Deposit (100 - 1,000 per transaction)");
            System.out.println("2. Request a withdrawal (500 - 5,000, needs admin approval)");
            System.out.println("3. My savings transactions (filter / search)");
            System.out.println("4. My withdrawal requests");
            System.out.println("0. Back");
            try {
                switch (in.readLine("Choose an option: ")) {
                    case "1" -> deposit(userId);
                    case "2" -> requestWithdrawal(userId);
                    case "3" -> transactions(userId);
                    case "4" -> ctx.reportDao.myWithdrawalRequests(userId);
                    case "0" -> back = true;
                    default -> System.out.println("Invalid option.");
                }
            } catch (SQLException | IllegalArgumentException e) {
                System.out.println("Error: " + Validator.clean(e));
            }
        }
    }

    private void deposit(int userId) throws SQLException {
        int amount = in.readInt("Deposit amount (100 - 1,000, 0 to cancel): ");
        if (amount == 0) return;
        if (amount < 100 || amount > 1000) {
            System.out.println("A deposit must be at least 100 and at most 1,000.");
            return;
        }
        if (!in.confirm("Deposit PHP " + amount + " to your savings?")) return;
        ctx.savingsDao.deposit(userId, amount);
        System.out.printf("Deposit completed. New balance: PHP %,.2f%n", ctx.savingsDao.getBalance(userId));
    }

    private void requestWithdrawal(int userId) throws SQLException {
        System.out.println("Withdrawal request form  (max 5 requests and 5,000 per day)");
        int amount = in.readInt("Amount to withdraw (500 - 5,000, 0 to cancel): ");
        if (amount == 0) return;
        if (amount < 500 || amount > 5000) {
            System.out.println("A withdrawal must be at least 500 and at most 5,000.");
            return;
        }
        if (!in.confirm("Send a withdrawal request of PHP " + amount + " to the admin?")) return;
        int id = ctx.savingsDao.requestWithdrawal(userId, amount);
        System.out.println("Request #" + id + " submitted. Status: PENDING. A transaction was recorded.");
    }

    private void transactions(int userId) throws SQLException {
        System.out.println("\n1. All   2. Deposits only   3. Withdrawals only   4. Money back only   5. Search by transaction ID   0. Back");
        switch (in.readLine("Choose: ")) {
            case "1" -> ctx.reportDao.savingsTransactions(userId, null, null);
            case "2" -> ctx.reportDao.savingsTransactions(userId, "DEPOSIT", null);
            case "3" -> ctx.reportDao.savingsTransactions(userId, "WITHDRAWAL", null);
            case "4" -> ctx.reportDao.savingsTransactions(userId, "MONEY_BACK", null);
            case "5" -> ctx.reportDao.savingsTransactions(userId, null, in.readRequired("Transaction ID: ").toUpperCase());
            default -> { }
        }
    }
}
