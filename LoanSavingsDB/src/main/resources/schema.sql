-- ===========================================================================
-- LOAN AND SAVINGS MANAGEMENT SYSTEM  -  SQLite schema (open/run it in Letos)
-- Statements are separated by a blank line (no blank lines inside a statement).
-- ===========================================================================

-- ------------------------------ ADMINISTRATORS ------------------------------
-- Admins are a separate table, so an admin can never take a loan or hold savings.
CREATE TABLE IF NOT EXISTS admins (
    admin_id      INTEGER PRIMARY KEY AUTOINCREMENT,
    username      TEXT NOT NULL UNIQUE COLLATE NOCASE CHECK (length(username) >= 6),
    password_hash TEXT NOT NULL,
    full_name     TEXT NOT NULL,
    email         TEXT NOT NULL UNIQUE COLLATE NOCASE,
    created_at    TEXT NOT NULL DEFAULT (datetime('now','localtime'))
);

CREATE TABLE IF NOT EXISTS admin_activity_logs (
    log_id      INTEGER PRIMARY KEY AUTOINCREMENT,
    admin_id    INTEGER,
    action_type TEXT NOT NULL,
    target_table TEXT,
    target_id   INTEGER,
    description TEXT NOT NULL,
    logged_at   TEXT NOT NULL DEFAULT (datetime('now','localtime')),
    FOREIGN KEY (admin_id) REFERENCES admins(admin_id) ON DELETE SET NULL
);

-- ------------------------------ USER MANAGEMENT -----------------------------
CREATE TABLE IF NOT EXISTS users (
    user_id        INTEGER PRIMARY KEY AUTOINCREMENT,
    username       TEXT NOT NULL UNIQUE COLLATE NOCASE CHECK (length(username) >= 6),
    password_hash  TEXT NOT NULL,
    account_type   TEXT NOT NULL DEFAULT 'BASIC'  CHECK (account_type IN ('BASIC','PREMIUM')),
    account_status TEXT NOT NULL DEFAULT 'ACTIVE' CHECK (account_status IN ('ACTIVE','DISABLED')),
    created_at     TEXT NOT NULL DEFAULT (datetime('now','localtime'))
);

-- Age is NOT stored (it is calculated automatically in view v_user_details).
CREATE TABLE IF NOT EXISTS user_profiles (
    profile_id     INTEGER PRIMARY KEY AUTOINCREMENT,
    user_id        INTEGER NOT NULL UNIQUE,
    full_name      TEXT NOT NULL,
    address        TEXT NOT NULL,
    gender         TEXT CHECK (gender IN ('MALE','FEMALE','OTHER')),
    birthday       TEXT NOT NULL CHECK (birthday GLOB '[0-9][0-9][0-9][0-9]-[0-9][0-9]-[0-9][0-9]'),
    email          TEXT NOT NULL UNIQUE COLLATE NOCASE CHECK (email LIKE '_%@_%.__%'),
    contact_number TEXT NOT NULL CHECK (contact_number GLOB '09[0-9][0-9][0-9][0-9][0-9][0-9][0-9][0-9][0-9]'
                                     OR contact_number GLOB '+639[0-9][0-9][0-9][0-9][0-9][0-9][0-9][0-9][0-9]'),
    tin_number     TEXT NOT NULL UNIQUE,
    is_verified    INTEGER NOT NULL DEFAULT 0 CHECK (is_verified IN (0,1)),
    FOREIGN KEY (user_id) REFERENCES users(user_id) ON DELETE CASCADE
);

-- Card holder's name must match the bank record, otherwise transfers get interrupted.
CREATE TABLE IF NOT EXISTS bank_details (
    bank_id          INTEGER PRIMARY KEY AUTOINCREMENT,
    user_id          INTEGER NOT NULL UNIQUE,
    bank_name        TEXT NOT NULL,
    account_number   TEXT NOT NULL,
    card_holder_name TEXT NOT NULL,
    FOREIGN KEY (user_id) REFERENCES users(user_id) ON DELETE CASCADE
);

-- company_phone should be a number directed to the company's HR, to confirm employment.
CREATE TABLE IF NOT EXISTS employment_info (
    employment_id    INTEGER PRIMARY KEY AUTOINCREMENT,
    user_id          INTEGER NOT NULL UNIQUE,
    company_name     TEXT NOT NULL,
    company_address  TEXT NOT NULL,
    company_phone    TEXT NOT NULL,
    position         TEXT NOT NULL,
    monthly_earnings REAL NOT NULL CHECK (monthly_earnings > 0),
    FOREIGN KEY (user_id) REFERENCES users(user_id) ON DELETE CASCADE
);

-- -------------------------- REGISTRATION & VERIFICATION ---------------------
CREATE TABLE IF NOT EXISTS registration_applications (
    application_id    INTEGER PRIMARY KEY AUTOINCREMENT,
    user_id           INTEGER NOT NULL,
    status            TEXT NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING','APPROVED','REJECTED')),
    submitted_at      TEXT NOT NULL DEFAULT (datetime('now','localtime')),
    reviewed_by       INTEGER,
    reviewed_at       TEXT,
    rejection_reason  TEXT,
    tin_verified      INTEGER NOT NULL DEFAULT 0 CHECK (tin_verified IN (0,1)),
    company_verified  INTEGER NOT NULL DEFAULT 0 CHECK (company_verified IN (0,1)),
    delete_after      TEXT,
    CHECK (status <> 'REJECTED' OR rejection_reason IS NOT NULL),
    FOREIGN KEY (user_id)     REFERENCES users(user_id) ON DELETE CASCADE,
    FOREIGN KEY (reviewed_by) REFERENCES admins(admin_id) ON DELETE SET NULL
);

CREATE TABLE IF NOT EXISTS submitted_documents (
    document_id    INTEGER PRIMARY KEY AUTOINCREMENT,
    application_id INTEGER NOT NULL,
    document_type  TEXT NOT NULL CHECK (document_type IN ('PROOF_OF_BILLING','VALID_ID_PRIMARY','COE')),
    file_path      TEXT NOT NULL,
    is_legit       INTEGER CHECK (is_legit IN (0,1)),
    uploaded_at    TEXT NOT NULL DEFAULT (datetime('now','localtime')),
    UNIQUE (application_id, document_type),
    FOREIGN KEY (application_id) REFERENCES registration_applications(application_id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS blocked_emails (
    blocked_id INTEGER PRIMARY KEY AUTOINCREMENT,
    email      TEXT NOT NULL UNIQUE COLLATE NOCASE,
    reason     TEXT,
    blocked_by INTEGER,
    blocked_at TEXT NOT NULL DEFAULT (datetime('now','localtime')),
    FOREIGN KEY (blocked_by) REFERENCES admins(admin_id) ON DELETE SET NULL
);

CREATE TABLE IF NOT EXISTS notifications (
    notification_id INTEGER PRIMARY KEY AUTOINCREMENT,
    user_id         INTEGER NOT NULL,
    sent_by         INTEGER,
    channel         TEXT NOT NULL DEFAULT 'EMAIL' CHECK (channel IN ('EMAIL','SYSTEM')),
    subject         TEXT NOT NULL,
    message         TEXT NOT NULL,
    is_read         INTEGER NOT NULL DEFAULT 0 CHECK (is_read IN (0,1)),
    sent_at         TEXT NOT NULL DEFAULT (datetime('now','localtime')),
    FOREIGN KEY (user_id) REFERENCES users(user_id) ON DELETE CASCADE,
    FOREIGN KEY (sent_by) REFERENCES admins(admin_id) ON DELETE SET NULL
);

-- ------------------------------- LOAN MANAGEMENT ----------------------------
-- Starts at 10,000 / 12 months. Grows by 5,000 and 3 months per loan paid fully on time
-- (max 50,000 and 32 months). Updated automatically by trigger trg_loan_paid_increase_limit.
CREATE TABLE IF NOT EXISTS loan_limits (
    user_id         INTEGER PRIMARY KEY,
    credit_limit    INTEGER NOT NULL DEFAULT 10000 CHECK (credit_limit BETWEEN 10000 AND 50000 AND credit_limit % 5000 = 0),
    max_term_months INTEGER NOT NULL DEFAULT 12    CHECK (max_term_months BETWEEN 12 AND 32),
    updated_at      TEXT NOT NULL DEFAULT (datetime('now','localtime')),
    FOREIGN KEY (user_id) REFERENCES users(user_id) ON DELETE CASCADE
);

-- The 3% interest is charged once on the whole amount and deducted right away:
-- received_amount = principal_amount - interest_amount.
CREATE TABLE IF NOT EXISTS loans (
    loan_id          INTEGER PRIMARY KEY AUTOINCREMENT,
    user_id          INTEGER NOT NULL,
    principal_amount INTEGER NOT NULL CHECK (principal_amount >= 5000 AND principal_amount <= 50000 AND principal_amount % 1000 = 0),
    interest_rate    REAL    NOT NULL DEFAULT 0.03,
    interest_amount  REAL    NOT NULL,
    received_amount  REAL    NOT NULL,
    term_months      INTEGER NOT NULL CHECK (term_months BETWEEN 1 AND 32),
    status           TEXT    NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING','APPROVED','REJECTED')),
    rejection_reason TEXT,
    applied_at       TEXT    NOT NULL DEFAULT (datetime('now','localtime')),
    reviewed_by      INTEGER,
    reviewed_at      TEXT,
    released_at      TEXT,
    payment_status   TEXT    NOT NULL DEFAULT 'ONGOING' CHECK (payment_status IN ('ONGOING','PAID')),
    CHECK (status <> 'REJECTED' OR rejection_reason IS NOT NULL),
    CHECK (abs(interest_amount - principal_amount * interest_rate) < 0.005),
    CHECK (abs(received_amount - (principal_amount - interest_amount)) < 0.005),
    FOREIGN KEY (user_id)     REFERENCES users(user_id),
    FOREIGN KEY (reviewed_by) REFERENCES admins(admin_id) ON DELETE SET NULL
);

-- Loan transactions: every loan request and every increase of loan amount / payable months.
-- loan_transaction_id is the auto-incremented "No."; transaction_code is the unique random ID.
CREATE TABLE IF NOT EXISTS loan_transactions (
    loan_transaction_id INTEGER PRIMARY KEY AUTOINCREMENT,
    transaction_code    TEXT NOT NULL UNIQUE DEFAULT ('LTX-' || upper(hex(randomblob(5)))),
    user_id             INTEGER NOT NULL,
    loan_id             INTEGER,
    transaction_type    TEXT NOT NULL CHECK (transaction_type IN ('LOAN_REQUEST','LIMIT_INCREASE','TERM_INCREASE')),
    amount_before       INTEGER,
    amount_after        INTEGER,
    term_before         INTEGER,
    term_after          INTEGER,
    status              TEXT NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING','REJECTED','APPROVED')),
    remarks             TEXT,
    created_at          TEXT NOT NULL DEFAULT (datetime('now','localtime')),
    reviewed_by         INTEGER,
    CHECK (status <> 'REJECTED' OR remarks IS NOT NULL),
    FOREIGN KEY (user_id)     REFERENCES users(user_id),
    FOREIGN KEY (loan_id)     REFERENCES loans(loan_id) ON DELETE SET NULL,
    FOREIGN KEY (reviewed_by) REFERENCES admins(admin_id) ON DELETE SET NULL
);

-- ------------------------------ BILLING MANAGEMENT --------------------------
-- A statement is generated when money is released; due date = date generated + 28 days.
-- The 3% interest is already deducted at release, so interest_amount here is normally 0.
-- Penalty = 2% of amount_due, charged only on the month that was not paid on time.
CREATE TABLE IF NOT EXISTS billing_statements (
    billing_id       INTEGER PRIMARY KEY AUTOINCREMENT,
    loan_id          INTEGER NOT NULL,
    installment_no   INTEGER NOT NULL CHECK (installment_no >= 1),
    date_generated   TEXT NOT NULL DEFAULT (date('now','localtime')),
    due_date         TEXT NOT NULL,
    amount_due       REAL NOT NULL CHECK (amount_due > 0),
    interest_amount  REAL NOT NULL DEFAULT 0 CHECK (interest_amount >= 0),
    penalty_amount   REAL NOT NULL DEFAULT 0 CHECK (penalty_amount >= 0),
    total_amount     REAL NOT NULL,
    status           TEXT NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING','COMPLETED','OVERDUE')),
    paid_at          TEXT,
    UNIQUE (loan_id, installment_no),
    CHECK (abs(total_amount - (amount_due + interest_amount + penalty_amount)) < 0.005),
    FOREIGN KEY (loan_id) REFERENCES loans(loan_id)
);

CREATE TABLE IF NOT EXISTS loan_payments (
    payment_id     INTEGER PRIMARY KEY AUTOINCREMENT,
    billing_id     INTEGER NOT NULL,
    amount_paid    REAL NOT NULL CHECK (amount_paid > 0),
    payment_method TEXT NOT NULL DEFAULT 'BANK_TRANSFER' CHECK (payment_method IN ('BANK_TRANSFER','CASH','ONLINE')),
    reference_no   TEXT UNIQUE,
    payment_date   TEXT NOT NULL DEFAULT (datetime('now','localtime')),
    FOREIGN KEY (billing_id) REFERENCES billing_statements(billing_id)
);

-- ------------------------------ SAVINGS MANAGEMENT --------------------------
-- Premium members only (trigger trg_savings_premium_only). Max balance 100,000.
-- zero_balance_since lets the app downgrade Premium accounts that stayed at 0 for 3 months
-- without a cron job (see UserDao.downgradeInactivePremium).
CREATE TABLE IF NOT EXISTS savings_accounts (
    savings_id         INTEGER PRIMARY KEY AUTOINCREMENT,
    user_id            INTEGER NOT NULL UNIQUE,
    balance            REAL NOT NULL DEFAULT 0 CHECK (balance >= 0 AND balance <= 100000),
    zero_balance_since TEXT DEFAULT (date('now','localtime')),
    opened_at          TEXT NOT NULL DEFAULT (datetime('now','localtime')),
    FOREIGN KEY (user_id) REFERENCES users(user_id)
);

-- Withdrawal request form: min 500 / max 5,000 per request, max 5 requests and 5,000 per day
-- (trigger trg_withdrawal_daily_limits).
CREATE TABLE IF NOT EXISTS withdrawal_requests (
    request_id   INTEGER PRIMARY KEY AUTOINCREMENT,
    savings_id   INTEGER NOT NULL,
    amount       REAL NOT NULL CHECK (amount >= 500 AND amount <= 5000),
    status       TEXT NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING','APPROVED','REJECTED')),
    requested_at TEXT NOT NULL DEFAULT (datetime('now','localtime')),
    reviewed_by  INTEGER,
    reviewed_at  TEXT,
    admin_note   TEXT,
    CHECK (status <> 'REJECTED' OR admin_note IS NOT NULL),
    FOREIGN KEY (savings_id) REFERENCES savings_accounts(savings_id),
    FOREIGN KEY (reviewed_by) REFERENCES admins(admin_id) ON DELETE SET NULL
);

-- Deposits: 100 - 1,000 each. Withdrawals come from approved requests.
-- transaction_id is the auto-incremented "No."; transaction_code is the unique random ID.
CREATE TABLE IF NOT EXISTS savings_transactions (
    transaction_id   INTEGER PRIMARY KEY AUTOINCREMENT,
    transaction_code TEXT NOT NULL UNIQUE DEFAULT ('TXN-' || upper(hex(randomblob(6)))),
    savings_id       INTEGER NOT NULL,
    request_id       INTEGER UNIQUE,
    category         TEXT NOT NULL CHECK (category IN ('DEPOSIT','WITHDRAWAL','MONEY_BACK')),
    amount           REAL NOT NULL CHECK (amount > 0),
    status           TEXT NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING','FAILED','REJECTED','COMPLETED')),
    created_at       TEXT NOT NULL DEFAULT (datetime('now','localtime')),
    processed_at     TEXT,
    remarks          TEXT,
    CHECK (category <> 'DEPOSIT'    OR amount BETWEEN 100 AND 1000),
    CHECK (category <> 'WITHDRAWAL' OR amount BETWEEN 500 AND 5000),
    CHECK (status <> 'PENDING'  OR category = 'WITHDRAWAL'),
    CHECK (status <> 'REJECTED' OR category = 'WITHDRAWAL'),
    FOREIGN KEY (savings_id) REFERENCES savings_accounts(savings_id),
    FOREIGN KEY (request_id) REFERENCES withdrawal_requests(request_id)
);

-- ------------------------------ MONEY BACK EARNINGS -------------------------
CREATE TABLE IF NOT EXISTS company_income (
    income_id    INTEGER PRIMARY KEY AUTOINCREMENT,
    income_year  INTEGER NOT NULL UNIQUE,
    total_income REAL NOT NULL CHECK (total_income >= 0),
    recorded_by  INTEGER,
    recorded_at  TEXT NOT NULL DEFAULT (datetime('now','localtime')),
    FOREIGN KEY (recorded_by) REFERENCES admins(admin_id) ON DELETE SET NULL
);

-- (Total income in a year x 0.02) / total number of Premium users
CREATE TABLE IF NOT EXISTS money_back_computations (
    computation_id       INTEGER PRIMARY KEY AUTOINCREMENT,
    income_id            INTEGER NOT NULL UNIQUE,
    rate                 REAL NOT NULL DEFAULT 0.02,
    total_allocation     REAL NOT NULL,
    premium_member_count INTEGER NOT NULL CHECK (premium_member_count > 0),
    amount_per_member    REAL NOT NULL,
    computed_by          INTEGER,
    computed_at          TEXT NOT NULL DEFAULT (datetime('now','localtime')),
    FOREIGN KEY (income_id)   REFERENCES company_income(income_id),
    FOREIGN KEY (computed_by) REFERENCES admins(admin_id) ON DELETE SET NULL
);

CREATE TABLE IF NOT EXISTS money_back_allocations (
    allocation_id          INTEGER PRIMARY KEY AUTOINCREMENT,
    computation_id         INTEGER NOT NULL,
    user_id                INTEGER NOT NULL,
    savings_transaction_id INTEGER NOT NULL UNIQUE,
    amount                 REAL NOT NULL CHECK (amount > 0),
    UNIQUE (computation_id, user_id),
    FOREIGN KEY (computation_id)         REFERENCES money_back_computations(computation_id),
    FOREIGN KEY (user_id)                REFERENCES users(user_id),
    FOREIGN KEY (savings_transaction_id) REFERENCES savings_transactions(transaction_id)
);

-- ================================== TRIGGERS ================================

CREATE TRIGGER IF NOT EXISTS trg_premium_cap_insert
BEFORE INSERT ON users
WHEN NEW.account_type = 'PREMIUM' AND (SELECT COUNT(*) FROM users WHERE account_type = 'PREMIUM') >= 50
BEGIN
    SELECT RAISE(ABORT, 'Premium slots are full (maximum of 50 Premium members)');
END;

CREATE TRIGGER IF NOT EXISTS trg_premium_cap_update
BEFORE UPDATE OF account_type ON users
WHEN NEW.account_type = 'PREMIUM' AND OLD.account_type <> 'PREMIUM'
     AND (SELECT COUNT(*) FROM users WHERE account_type = 'PREMIUM') >= 50
BEGIN
    SELECT RAISE(ABORT, 'Premium slots are full (maximum of 50 Premium members)');
END;

CREATE TRIGGER IF NOT EXISTS trg_blocked_email_insert
BEFORE INSERT ON user_profiles
WHEN EXISTS (SELECT 1 FROM blocked_emails WHERE email = NEW.email)
BEGIN
    SELECT RAISE(ABORT, 'This email address is blocked from registering');
END;

CREATE TRIGGER IF NOT EXISTS trg_registration_rejected
AFTER UPDATE OF status ON registration_applications
WHEN NEW.status = 'REJECTED'
BEGIN
    UPDATE registration_applications SET delete_after = date('now','localtime','+30 days')
    WHERE application_id = NEW.application_id;
END;

CREATE TRIGGER IF NOT EXISTS trg_registration_approved
AFTER UPDATE OF status ON registration_applications
WHEN NEW.status = 'APPROVED'
BEGIN
    UPDATE user_profiles SET is_verified = 1 WHERE user_id = NEW.user_id;
END;

CREATE TRIGGER IF NOT EXISTS trg_loan_rules
BEFORE INSERT ON loans
BEGIN
    SELECT RAISE(ABORT, 'Disabled accounts cannot apply for a loan')
    WHERE (SELECT account_status FROM users WHERE user_id = NEW.user_id) = 'DISABLED';
    SELECT RAISE(ABORT, 'Loan exceeds the remaining credit limit')
    WHERE NEW.principal_amount + (SELECT COALESCE(SUM(principal_amount),0) FROM loans
                                  WHERE user_id = NEW.user_id AND status IN ('PENDING','APPROVED')
                                    AND payment_status = 'ONGOING')
          > COALESCE((SELECT credit_limit FROM loan_limits WHERE user_id = NEW.user_id), 10000);
    SELECT RAISE(ABORT, 'Payable months exceed the allowed maximum')
    WHERE NEW.term_months > COALESCE((SELECT max_term_months FROM loan_limits WHERE user_id = NEW.user_id), 12);
END;

CREATE TRIGGER IF NOT EXISTS trg_payment_completes_billing
AFTER INSERT ON loan_payments
BEGIN
    UPDATE billing_statements SET status = 'COMPLETED', paid_at = NEW.payment_date
    WHERE billing_id = NEW.billing_id AND status <> 'COMPLETED'
      AND round((SELECT SUM(amount_paid) FROM loan_payments WHERE billing_id = NEW.billing_id), 2) >= round(total_amount, 2);
END;

CREATE TRIGGER IF NOT EXISTS trg_billing_completes_loan
AFTER UPDATE OF status ON billing_statements
WHEN NEW.status = 'COMPLETED' AND OLD.status <> 'COMPLETED'
BEGIN
    UPDATE loans SET payment_status = 'PAID'
    WHERE loan_id = NEW.loan_id AND payment_status = 'ONGOING'
      AND (SELECT COUNT(*) FROM billing_statements WHERE loan_id = NEW.loan_id AND status = 'COMPLETED') >= term_months;
END;

CREATE TRIGGER IF NOT EXISTS trg_loan_paid_increase_limit
AFTER UPDATE OF payment_status ON loans
WHEN NEW.payment_status = 'PAID' AND OLD.payment_status <> 'PAID'
     AND NOT EXISTS (SELECT 1 FROM billing_statements
                     WHERE loan_id = NEW.loan_id AND (status = 'OVERDUE' OR penalty_amount > 0))
BEGIN
    INSERT OR IGNORE INTO loan_limits (user_id) VALUES (NEW.user_id);
    INSERT INTO loan_transactions (user_id, loan_id, transaction_type, amount_before, amount_after, status, remarks)
    SELECT NEW.user_id, NEW.loan_id, 'LIMIT_INCREASE', credit_limit, MIN(credit_limit + 5000, 50000),
           'APPROVED', 'Loan paid in full and on time'
    FROM loan_limits WHERE user_id = NEW.user_id AND credit_limit < 50000;
    INSERT INTO loan_transactions (user_id, loan_id, transaction_type, term_before, term_after, status, remarks)
    SELECT NEW.user_id, NEW.loan_id, 'TERM_INCREASE', max_term_months, MIN(max_term_months + 3, 32),
           'APPROVED', 'Loan paid in full and on time'
    FROM loan_limits WHERE user_id = NEW.user_id AND max_term_months < 32;
    UPDATE loan_limits
    SET credit_limit = MIN(credit_limit + 5000, 50000),
        max_term_months = MIN(max_term_months + 3, 32),
        updated_at = datetime('now','localtime')
    WHERE user_id = NEW.user_id;
END;

CREATE TRIGGER IF NOT EXISTS trg_savings_premium_only
BEFORE INSERT ON savings_accounts
WHEN (SELECT account_type FROM users WHERE user_id = NEW.user_id) <> 'PREMIUM'
BEGIN
    SELECT RAISE(ABORT, 'Only Premium members can have a savings account');
END;

CREATE TRIGGER IF NOT EXISTS trg_withdrawal_daily_limits
BEFORE INSERT ON withdrawal_requests
BEGIN
    SELECT RAISE(ABORT, 'Maximum of 5 withdrawal requests per day')
    WHERE (SELECT COUNT(*) FROM withdrawal_requests
           WHERE savings_id = NEW.savings_id AND status <> 'REJECTED'
             AND date(requested_at) = date(NEW.requested_at)) >= 5;
    SELECT RAISE(ABORT, 'Daily withdrawal limit of 5,000 exceeded')
    WHERE (SELECT COALESCE(SUM(amount),0) FROM withdrawal_requests
           WHERE savings_id = NEW.savings_id AND status <> 'REJECTED'
             AND date(requested_at) = date(NEW.requested_at)) + NEW.amount > 5000;
END;

CREATE TRIGGER IF NOT EXISTS trg_withdrawal_creates_transaction
AFTER INSERT ON withdrawal_requests
BEGIN
    INSERT INTO savings_transactions (savings_id, request_id, category, amount, status, created_at)
    VALUES (NEW.savings_id, NEW.request_id, 'WITHDRAWAL', NEW.amount, 'PENDING', NEW.requested_at);
END;

CREATE TRIGGER IF NOT EXISTS trg_withdrawal_reviewed
AFTER UPDATE OF status ON withdrawal_requests
WHEN OLD.status = 'PENDING' AND NEW.status IN ('APPROVED','REJECTED')
BEGIN
    UPDATE savings_transactions
    SET status = CASE NEW.status WHEN 'APPROVED' THEN 'COMPLETED' ELSE 'REJECTED' END,
        processed_at = datetime('now','localtime'),
        remarks = NEW.admin_note
    WHERE request_id = NEW.request_id;
END;

CREATE TRIGGER IF NOT EXISTS trg_savings_balance_insert
AFTER INSERT ON savings_transactions
WHEN NEW.status = 'COMPLETED'
BEGIN
    UPDATE savings_accounts
    SET balance = balance + CASE WHEN NEW.category = 'WITHDRAWAL' THEN -NEW.amount ELSE NEW.amount END
    WHERE savings_id = NEW.savings_id;
END;

CREATE TRIGGER IF NOT EXISTS trg_savings_balance_update
AFTER UPDATE OF status ON savings_transactions
WHEN NEW.status = 'COMPLETED' AND OLD.status <> 'COMPLETED'
BEGIN
    UPDATE savings_accounts
    SET balance = balance + CASE WHEN NEW.category = 'WITHDRAWAL' THEN -NEW.amount ELSE NEW.amount END
    WHERE savings_id = NEW.savings_id;
END;

CREATE TRIGGER IF NOT EXISTS trg_savings_zero_tracker
AFTER UPDATE OF balance ON savings_accounts
BEGIN
    UPDATE savings_accounts
    SET zero_balance_since = CASE WHEN NEW.balance = 0
                                  THEN COALESCE(zero_balance_since, date('now','localtime')) ELSE NULL END
    WHERE savings_id = NEW.savings_id;
END;

-- ==================================== VIEWS =================================

CREATE VIEW IF NOT EXISTS v_user_details AS
SELECT u.user_id, u.username, u.account_type, u.account_status,
       p.full_name, p.gender, p.birthday,
       CAST((julianday('now','localtime') - julianday(p.birthday)) / 365.25 AS INTEGER) AS age,
       p.email, p.contact_number, p.tin_number, p.is_verified,
       e.company_name, e.position, e.monthly_earnings
FROM users u
JOIN user_profiles p ON p.user_id = u.user_id
LEFT JOIN employment_info e ON e.user_id = u.user_id;

CREATE VIEW IF NOT EXISTS v_billing_history AS
SELECT l.user_id, strftime('%Y', b.due_date) AS bill_year, strftime('%m', b.due_date) AS bill_month,
       b.billing_id, b.loan_id, b.installment_no, b.date_generated, b.due_date,
       b.amount_due, b.interest_amount, b.penalty_amount, b.total_amount, b.status, b.paid_at
FROM billing_statements b
JOIN loans l ON l.loan_id = b.loan_id;

CREATE VIEW IF NOT EXISTS v_downgrade_candidates AS
SELECT s.user_id, s.savings_id, s.zero_balance_since
FROM savings_accounts s
JOIN users u ON u.user_id = s.user_id
WHERE u.account_type = 'PREMIUM' AND s.balance = 0
  AND s.zero_balance_since <= date('now','localtime','-3 months');
