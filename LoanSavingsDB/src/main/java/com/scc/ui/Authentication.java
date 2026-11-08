package com.scc.ui;

import com.scc.AppContext;
import com.scc.dao.AuthDao;
import com.scc.dao.UserDao;
import com.scc.util.PasswordUtil;
import com.scc.util.Validator;

import java.sql.SQLException;
import java.time.LocalDate;

/** Login / Registration screen. Sends each user to the menu of their role. */
public class Authentication {

    private static final int MAX_PREMIUM = 50;

    private final AppContext ctx;
    private final ConsoleInput in;

    public Authentication(AppContext ctx) {
        this.ctx = ctx;
        this.in = ctx.in;
    }

    public void start() {
        System.out.println("=================================================================");
        System.out.println("        LOAN AND SAVINGS MANAGEMENT SYSTEM");
        System.out.println("=================================================================");

        boolean running = true;
        while (running) {
            System.out.println("\n---------------- MAIN MENU ----------------");
            System.out.println("1. Login");
            System.out.println("2. Register a new account");
            System.out.println("3. Exit");
            String choice = in.readLine("Choose an option: ");
            try {
                switch (choice) {
                    case "1" -> login();
                    case "2" -> register();
                    case "3" -> {
                        running = false;
                        System.out.println("Goodbye!");
                    }
                    default -> System.out.println("Invalid option. Please try again.");
                }
            } catch (SQLException | IllegalArgumentException e) {
                System.out.println("Error: " + Validator.clean(e));
            }
        }
    }

    /* ---------------------------------- LOGIN ---------------------------------- */

    private void login() throws SQLException {
        System.out.println("\n---- LOGIN ----");
        String username = in.readLine("Username: ");
        String password = in.readLine("Password: ");

        AuthDao.Account account = ctx.authDao.authenticate(username, PasswordUtil.hash(password));
        if (account == null) {
            System.out.println("Invalid username or password.");
            return;
        }
        if (!account.admin()) {
            if ("PENDING".equals(account.registrationStatus())) {
                System.out.println("Your registration is still PENDING. Please wait for the admin to approve it.");
                return;
            }
            if ("REJECTED".equals(account.registrationStatus())) {
                System.out.println("Your registration was REJECTED. Check your email for the reason.");
                return;
            }
            if ("DISABLED".equals(account.accountStatus())) {
                System.out.println("Your account is DISABLED (unsettled loan payment). Please contact the admin.");
                return;
            }
        }

        System.out.println("\nWelcome, " + account.fullName() + "!");
        if (account.admin()) {
            new AdminMenu(ctx).show(account);
        } else {
            new UserMenu(ctx).show(account);
        }
    }

    /* ------------------------------- REGISTRATION ------------------------------ */

    private void register() throws SQLException {
        System.out.println("\n---- REGISTRATION ----");
        int premium = ctx.authDao.premiumCount();
        System.out.println("Premium slots used: " + premium + " of " + MAX_PREMIUM + "   (Basic accounts are unlimited)");
        System.out.println("Your account will be PENDING until the admin approves your application.\n");

        // Account type
        System.out.println("Account type:  1. Basic (loans only)   2. Premium (loans, savings, money back)   0. Cancel");
        int typeChoice = in.readIntInRange("Choose: ", 0, 2);
        if (typeChoice == 0) return;
        String accountType = typeChoice == 2 ? "PREMIUM" : "BASIC";
        if (accountType.equals("PREMIUM") && premium >= MAX_PREMIUM) {
            System.out.println("Sorry, all Premium slots are taken. You can register as Basic instead.");
            return;
        }

        // Login credentials
        String username;
        while (true) {
            username = in.readValid("Username (at least 6 characters, an email address also works): ", Validator::username);
            if (!ctx.authDao.usernameTaken(username)) break;
            System.out.println("That username is already taken.");
        }
        String password;
        while (true) {
            password = in.readValid("Password (8+ chars, upper, lower, number, special): ", Validator::password);
            if (password.equals(in.readRequired("Confirm password: "))) break;
            System.out.println("Passwords do not match. Try again.");
        }

        // Personal information
        String fullName = in.readRequired("Full name: ");
        String address = in.readRequired("Address: ");
        System.out.println("Gender:  1. Male   2. Female   3. Other   4. Skip");
        String gender = switch (in.readIntInRange("Choose: ", 1, 4)) {
            case 1 -> "MALE";
            case 2 -> "FEMALE";
            case 3 -> "OTHER";
            default -> null;
        };
        String birthday = in.readValid("Birthday (yyyy-MM-dd): ", Validator::birthday);
        System.out.println("   Age (calculated automatically): " + Validator.age(LocalDate.parse(birthday)));

        String email;
        while (true) {
            email = in.readValid("Email: ", Validator::email);
            if (ctx.authDao.emailBlocked(email)) {
                System.out.println("This email address is blocked and cannot be used to register.");
            } else if (ctx.authDao.emailRegistered(email)) {
                System.out.println("This email address is already registered.");
            } else {
                break;
            }
        }
        String contact = in.readValid("Contact number (PH, 09XXXXXXXXX): ", Validator::phPhone);

        // Bank details
        System.out.println("\nBank details");
        String bankName = in.readRequired("  Bank name: ");
        String bankAccount = in.readRequired("  Bank account number: ");
        System.out.println("  NOTE: Make sure the card holder's name is correct (exactly as on your card) to avoid transaction interruptions.");
        String cardHolder = in.readRequired("  Card holder's name: ");

        String tin;
        while (true) {
            tin = in.readValid("\nTIN number (e.g. 123-456-789-000): ", Validator::tin);
            if (!ctx.authDao.tinTaken(tin)) break;
            System.out.println("That TIN is already registered.");
        }

        // Employment
        System.out.println("\nCompany you are working with");
        String company = in.readRequired("  Company name: ");
        String companyAddress = in.readRequired("  Company address: ");
        System.out.println("  NOTE: Please give a number that connects to your company's HR so we can confirm your employment.");
        String companyPhone = in.readRequired("  Company phone number: ");
        String position = in.readRequired("  Position: ");
        double earnings = Double.parseDouble(in.readValid("  Monthly earnings: ", Validator::positiveNumber));

        // Uploads
        System.out.println("\nRequired uploads (type the file path of each document)");
        String billing = in.readRequired("  Proof of billing: ");
        String validId = in.readRequired("  Valid ID (primary): ");
        String coe = in.readRequired("  Certificate of Employment (COE): ");

        if (!in.confirm("\nSubmit your registration?")) {
            System.out.println("Registration cancelled.");
            return;
        }

        UserDao.Registration form = new UserDao.Registration(username, PasswordUtil.hash(password), accountType,
                fullName, address, gender, birthday, email, contact, tin, bankName, bankAccount, cardHolder,
                company, companyAddress, companyPhone, position, earnings, billing, validId, coe);
        ctx.userDao.registerUser(form);
        System.out.println("Registration submitted! Status: PENDING. You can log in once the admin approves it.");
    }
}
