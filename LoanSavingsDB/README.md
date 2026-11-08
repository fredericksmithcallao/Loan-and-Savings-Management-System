# Loan and Savings Management System (Java console + SQLite / Letos)

An interactive console system on top of a relational database. Open `loan_savings.db` in **Letos**
(Database > Add a database) to see the tables.

## Run
1. Open this folder in IntelliJ as a Maven project (Java 17+), run `com.scc.Main`.
2. The database is created automatically if missing (`schema.sql` + `sample_data.sql` in `src/main/resources`).
3. Log in, or register a new account.

## Sample accounts (password for all: `Passw0rd!`)
| Username | Role |
|---|---|
| `admin_boss`, `admin_clerk` | Admin |
| `juan_delacruz`, `maria_santos` | Premium member (loans + savings + money back) |
| `pedro_reyes` | Basic member (loans only) |
| `ana_lopez` | Registration PENDING (approve her as admin) |
| `liza_garcia` | Gets DISABLED at startup (overdue loan bill) - admin can re-enable |

## Where each required database operation is in the menus
| Operation | Menu path |
|---|---|
| INSERT | Register (Main 2) - Apply for a Loan (Member 3) - Deposit / Withdrawal request (Member 6) - Pay a bill (Member 5>3) - Record income (Admin 8>3) - Block email (Admin 9) |
| SELECT | Profile, loans, billing page, savings transactions, notifications (Member 1,4,5,6,7) - all Admin lists |
| UPDATE | Update my details (Member 2) - Approve registration (Admin 2) - Edit account type/status (Admin 3) - Approve/reject loan (Admin 4) - Approve/reject withdrawal (Admin 5) |
| DELETE | Cancel a pending loan (Member 4) - Delete rejected registrations older than 30 days (Admin 11>2) - Unblock email (Admin 9>2) |
| JOIN | Almost every list (loans + users, billing + loans + users, money back allocations...) |
| WHERE / ORDER BY | Search / filter / sort users (Admin 1>2 or 10>8) - savings filters and search by transaction ID |
| Aggregates (COUNT, SUM, AVG, MIN, MAX) | Loan statistics (Admin 10>1) |
| GROUP BY | Loans per user, per status, savings per category, billing per status, users per type (Admin 10>2 to 10>6) |

## Structure
```
src/main/java/com/scc/
  Main.java                      startup: initialize DB -> shared DAOs -> system checks -> Authentication
  AppContext.java                one shared instance of every DAO and of the Scanner
  ui/Authentication.java         login + registration (with validation)
  ui/UserMenu.java               Basic / Premium member menu
  ui/AdminMenu.java              admin menu
  ui/ConsoleInput.java           safe input readers (letters never crash the program)
  dao/                           all SQL (parameterized PreparedStatement): DatabaseConnection (PRAGMA foreign_keys = ON),
                                 DatabaseInitializer, AuthDao, UserDao, LoanDao, BillingDao, SavingsDao, MoneyBackDao,
                                 NotificationDao, ReportDao, AdminLogDao
  util/                          ConsoleTable, Validator, PasswordUtil (SHA-256 hash, demo level)
src/main/resources/              schema.sql, sample_data.sql
sql/                             copies of the two SQL files to run directly in Letos
```

## Business rules enforced by the database (triggers / CHECK)
Max 50 Premium members - loans 5,000+ in thousands, within the credit limit and term - savings for Premium only,
deposits 100-1,000, withdrawals 500-5,000, max 5 requests and 5,000 per day, balance 0-100,000 - blocked emails cannot register -
rejected registrations get a 30-day deletion date - a loan paid in full and on time raises the limit by 5,000 and 3 months.
Overdue bills (+2% penalty, account disabled), monthly bills and the Premium downgrade run at startup, so no cron job is needed.
