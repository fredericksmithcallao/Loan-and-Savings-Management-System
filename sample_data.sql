-- ===========================================================================
-- SAMPLE DATA  (every password is "Passw0rd!", stored as a SHA-256 hash for demo only)
-- Several rows are inserted in a simple state and then UPDATEd so the triggers do the rest.
-- ===========================================================================

INSERT INTO admins (admin_id, username, password_hash, full_name, email) VALUES
 (1, 'admin_boss',  'e66860546f18cdbbcd86b35e18b525bffc67f772c650cedfe3ff7a0026fa1dee', 'Roberto Villanueva', 'roberto.admin@loanapp.ph'),
 (2, 'admin_clerk', 'e66860546f18cdbbcd86b35e18b525bffc67f772c650cedfe3ff7a0026fa1dee', 'Teresa Aquino',      'teresa.admin@loanapp.ph');

INSERT INTO users (user_id, username, password_hash, account_type, account_status, created_at) VALUES
 (1, 'juan_delacruz', 'e66860546f18cdbbcd86b35e18b525bffc67f772c650cedfe3ff7a0026fa1dee', 'PREMIUM', 'ACTIVE', '2026-01-05 09:00:00'),
 (2, 'maria_santos',  'e66860546f18cdbbcd86b35e18b525bffc67f772c650cedfe3ff7a0026fa1dee', 'PREMIUM', 'ACTIVE', '2026-01-06 10:30:00'),
 (3, 'pedro_reyes',   'e66860546f18cdbbcd86b35e18b525bffc67f772c650cedfe3ff7a0026fa1dee', 'BASIC',   'ACTIVE', '2026-02-10 14:15:00'),
 (4, 'ana_lopez',     'e66860546f18cdbbcd86b35e18b525bffc67f772c650cedfe3ff7a0026fa1dee', 'BASIC',   'ACTIVE', '2026-11-04 08:45:00'),
 (5, 'carlo_mendoza', 'e66860546f18cdbbcd86b35e18b525bffc67f772c650cedfe3ff7a0026fa1dee', 'BASIC',   'ACTIVE', '2026-09-28 16:20:00'),
 (6, 'liza_garcia',   'e66860546f18cdbbcd86b35e18b525bffc67f772c650cedfe3ff7a0026fa1dee', 'BASIC',   'ACTIVE', '2026-03-12 11:05:00');

INSERT INTO user_profiles (user_id, full_name, address, gender, birthday, email, contact_number, tin_number) VALUES
 (1, 'Juan Dela Cruz',  'Lahug, Cebu City',        'MALE',   '1990-03-15', 'juan.delacruz@mail.com',  '09171234567', '123-456-789-000'),
 (2, 'Maria Santos',    'Mandaue City, Cebu',      'FEMALE', '1988-07-22', 'maria.santos@mail.com',   '09189876543', '234-567-890-000'),
 (3, 'Pedro Reyes',     'Talisay City, Cebu',      'MALE',   '1995-11-02', 'pedro.reyes@mail.com',    '09201112222', '345-678-901-000'),
 (4, 'Ana Lopez',       'Minglanilla, Cebu',       'FEMALE', '1998-05-30', 'ana.lopez@mail.com',      '09335556666', '456-789-012-000'),
 (5, 'Carlo Mendoza',   'Consolacion, Cebu',       'MALE',   '1993-09-09', 'carlo.mendoza@mail.com',  '09457778888', '567-890-123-000'),
 (6, 'Liza Garcia',     'Lapu-Lapu City, Cebu',    'FEMALE', '1992-01-18', 'liza.garcia@mail.com',    '09561239999', '678-901-234-000');

INSERT INTO bank_details (user_id, bank_name, account_number, card_holder_name) VALUES
 (1, 'BDO',      '001234567890', 'JUAN DELA CRUZ'),
 (2, 'BPI',      '009876543210', 'MARIA SANTOS'),
 (3, 'Metrobank','005551112223', 'PEDRO REYES'),
 (4, 'UnionBank','007778889990', 'ANA LOPEZ'),
 (5, 'BDO',      '002223334445', 'CARLO MENDOZA'),
 (6, 'Landbank', '004445556667', 'LIZA GARCIA');

INSERT INTO employment_info (user_id, company_name, company_address, company_phone, position, monthly_earnings) VALUES
 (1, 'Cebu Tech Solutions', 'IT Park, Cebu City',     '0322551001', 'Software Developer', 45000),
 (2, 'Visayas Logistics',   'Mandaue City, Cebu',     '0322552002', 'Operations Manager', 60000),
 (3, 'Island Retail Corp',  'Colon Street, Cebu',     '0322553003', 'Sales Associate',    22000),
 (4, 'Metro Call Center',   'Cebu Business Park',     '0322554004', 'Customer Agent',     26000),
 (5, 'Sunrise Hardware',    'Consolacion, Cebu',      '0322555005', 'Cashier',            18000),
 (6, 'Harbor Shipping Co.', 'Lapu-Lapu City, Cebu',   '0322556006', 'Admin Staff',        24000);

INSERT INTO registration_applications (application_id, user_id, status, submitted_at) VALUES
 (1, 1, 'PENDING', '2026-01-05 09:00:00'),
 (2, 2, 'PENDING', '2026-01-06 10:30:00'),
 (3, 3, 'PENDING', '2026-02-10 14:15:00'),
 (4, 4, 'PENDING', '2026-11-04 08:45:00'),
 (5, 5, 'PENDING', '2026-09-28 16:20:00'),
 (6, 6, 'PENDING', '2026-03-12 11:05:00');

INSERT INTO submitted_documents (application_id, document_type, file_path, is_legit) VALUES
 (1, 'PROOF_OF_BILLING', 'uploads/1/billing.pdf', 1), (1, 'VALID_ID_PRIMARY', 'uploads/1/id.jpg', 1), (1, 'COE', 'uploads/1/coe.pdf', 1),
 (2, 'PROOF_OF_BILLING', 'uploads/2/billing.pdf', 1), (2, 'VALID_ID_PRIMARY', 'uploads/2/id.jpg', 1), (2, 'COE', 'uploads/2/coe.pdf', 1),
 (3, 'PROOF_OF_BILLING', 'uploads/3/billing.pdf', 1), (3, 'VALID_ID_PRIMARY', 'uploads/3/id.jpg', 1), (3, 'COE', 'uploads/3/coe.pdf', 1),
 (4, 'PROOF_OF_BILLING', 'uploads/4/billing.pdf', NULL), (4, 'VALID_ID_PRIMARY', 'uploads/4/id.jpg', NULL), (4, 'COE', 'uploads/4/coe.pdf', NULL),
 (5, 'PROOF_OF_BILLING', 'uploads/5/billing.pdf', 1), (5, 'VALID_ID_PRIMARY', 'uploads/5/id.jpg', 0), (5, 'COE', 'uploads/5/coe.pdf', 1),
 (6, 'PROOF_OF_BILLING', 'uploads/6/billing.pdf', 1), (6, 'VALID_ID_PRIMARY', 'uploads/6/id.jpg', 1), (6, 'COE', 'uploads/6/coe.pdf', 1);

-- Approvals / rejection (triggers set the verified tag and the 30-day deletion date)
UPDATE registration_applications SET status = 'APPROVED', reviewed_by = 1, reviewed_at = '2026-01-07 10:00:00', tin_verified = 1, company_verified = 1 WHERE application_id IN (1, 2);

UPDATE registration_applications SET status = 'APPROVED', reviewed_by = 2, reviewed_at = '2026-02-11 09:30:00', tin_verified = 1, company_verified = 1 WHERE application_id = 3;

UPDATE registration_applications SET status = 'APPROVED', reviewed_by = 2, reviewed_at = '2026-03-13 09:30:00', tin_verified = 1, company_verified = 1 WHERE application_id = 6;

UPDATE registration_applications SET status = 'REJECTED', reviewed_by = 1, reviewed_at = '2026-09-30 13:00:00', rejection_reason = 'Valid ID is not legitimate' WHERE application_id = 5;

UPDATE registration_applications SET delete_after = date('now','localtime','-5 days') WHERE application_id = 5;

INSERT INTO notifications (user_id, sent_by, channel, subject, message, sent_at) VALUES
 (5, 1, 'EMAIL', 'Registration rejected', 'Your Valid ID could not be verified. Your application will be deleted after 30 days.', '2026-09-30 13:05:00'),
 (1, 1, 'SYSTEM', 'Welcome', 'Your registration was approved. You can now apply for a loan.', '2026-01-07 10:05:00');

INSERT INTO blocked_emails (email, reason, blocked_by, blocked_at) VALUES
 ('fraudster@example.com', 'Submitted fake documents', 1, '2026-06-01 10:00:00');

INSERT INTO loan_limits (user_id) VALUES (1), (2), (3), (6);

-- Loans (3% interest is deducted from the amount received)
INSERT INTO loans (loan_id, user_id, principal_amount, interest_rate, interest_amount, received_amount, term_months, status, applied_at, reviewed_by, reviewed_at, released_at) VALUES
 (1, 1, 10000, 0.03, 300, 9700, 12, 'APPROVED', datetime('now','localtime','-102 days'), 1, datetime('now','localtime','-101 days'), date('now','localtime','-100 days')),
 (2, 3,  5000, 0.03, 150, 4850,  6, 'APPROVED', datetime('now','localtime','-62 days'), 2, datetime('now','localtime','-61 days'), date('now','localtime','-60 days')),
 (3, 6,  6000, 0.03, 180, 5820,  3, 'APPROVED', datetime('now','localtime','-102 days'), 1, datetime('now','localtime','-101 days'), date('now','localtime','-100 days'));

INSERT INTO loans (loan_id, user_id, principal_amount, interest_rate, interest_amount, received_amount, term_months, status, rejection_reason, applied_at, reviewed_by, reviewed_at) VALUES
 (4, 2, 5000, 0.03, 150, 4850, 1, 'REJECTED', 'Employment could not be confirmed with HR', '2026-09-01 10:00:00', 2, '2026-09-03 11:00:00');

INSERT INTO loans (loan_id, user_id, principal_amount, interest_rate, interest_amount, received_amount, term_months, status, applied_at) VALUES
 (5, 2, 7000, 0.03, 210, 6790, 3, 'PENDING', '2026-11-05 09:15:00');

INSERT INTO loan_transactions (user_id, loan_id, transaction_type, amount_after, term_after, status, remarks, created_at, reviewed_by) VALUES
 (1, 1, 'LOAN_REQUEST', 10000, 12, 'APPROVED', NULL, datetime('now','localtime','-102 days'), 1),
 (3, 2, 'LOAN_REQUEST',  5000,  6, 'APPROVED', NULL, datetime('now','localtime','-62 days'), 2),
 (6, 3, 'LOAN_REQUEST',  6000,  3, 'APPROVED', NULL, datetime('now','localtime','-102 days'), 1),
 (2, 4, 'LOAN_REQUEST',  5000,  1, 'REJECTED', 'Employment could not be confirmed with HR', '2026-09-01 10:00:00', 2),
 (2, 5, 'LOAN_REQUEST',  7000,  3, 'PENDING',  NULL, '2026-11-05 09:15:00', NULL);

-- Billing statements (due date = date generated + 28 days)
INSERT INTO billing_statements (loan_id, installment_no, date_generated, due_date, amount_due, total_amount, status) VALUES
 (1, 1, date('now','localtime','-100 days'), date('now','localtime','-72 days'), 833.33, 833.33, 'PENDING'),
 (1, 2, date('now','localtime','-72 days'),  date('now','localtime','-44 days'), 833.33, 833.33, 'PENDING'),
 (1, 3, date('now','localtime','-44 days'),  date('now','localtime','-16 days'), 833.33, 833.33, 'PENDING'),
 (1, 4, date('now','localtime','-16 days'),  date('now','localtime','12 days'),  833.33, 833.33, 'PENDING'),
 (2, 1, date('now','localtime','-60 days'),  date('now','localtime','-32 days'), 833.33, 833.33, 'PENDING'),
 (2, 2, date('now','localtime','-32 days'),  date('now','localtime','-4 days'),  833.33, 833.33, 'PENDING'),
 (2, 3, date('now','localtime','-4 days'),   date('now','localtime','24 days'),  833.33, 833.33, 'PENDING'),
 (3, 1, date('now','localtime','-100 days'), date('now','localtime','-72 days'), 2000.00, 2000.00, 'PENDING'),
 (3, 2, date('now','localtime','-72 days'),  date('now','localtime','-44 days'), 2000.00, 2000.00, 'PENDING');

-- Payments (the trigger marks each bill COMPLETED once it is fully paid)
INSERT INTO loan_payments (billing_id, amount_paid, payment_method, reference_no, payment_date) VALUES
 (1, 833.33, 'BANK_TRANSFER', 'REF-0001', datetime('now','localtime','-74 days')),
 (2, 833.33, 'BANK_TRANSFER', 'REF-0002', datetime('now','localtime','-46 days')),
 (3, 833.33, 'ONLINE',        'REF-0003', datetime('now','localtime','-18 days')),
 (5, 833.33, 'CASH',          'REF-0004', datetime('now','localtime','-34 days')),
 (6, 833.33, 'CASH',          'REF-0005', datetime('now','localtime','-6 days')),
 (8, 2000.00,'BANK_TRANSFER', 'REF-0006', datetime('now','localtime','-74 days'));

-- Savings accounts (Premium members only)
INSERT INTO savings_accounts (savings_id, user_id, opened_at) VALUES
 (1, 1, '2026-01-10 09:00:00'),
 (2, 2, '2026-01-10 09:30:00');

-- Money back earnings for 2025: (5,000,000 x 0.02) / 2 Premium members = 50,000 each
INSERT INTO company_income (income_id, income_year, total_income, recorded_by, recorded_at) VALUES
 (1, 2025, 5000000, 1, '2026-01-30 09:00:00');

INSERT INTO money_back_computations (computation_id, income_id, rate, total_allocation, premium_member_count, amount_per_member, computed_by, computed_at) VALUES
 (1, 1, 0.02, 100000, 2, 50000, 1, '2026-01-31 09:00:00');

INSERT INTO savings_transactions (savings_id, category, amount, status, created_at, processed_at, remarks) VALUES
 (1, 'MONEY_BACK', 50000, 'COMPLETED', '2026-01-31 09:05:00', '2026-01-31 09:05:00', 'Money back earnings 2025'),
 (2, 'MONEY_BACK', 50000, 'COMPLETED', '2026-01-31 09:05:00', '2026-01-31 09:05:00', 'Money back earnings 2025');

INSERT INTO money_back_allocations (computation_id, user_id, savings_transaction_id, amount) VALUES
 (1, 1, 1, 50000),
 (1, 2, 2, 50000);

INSERT INTO savings_transactions (savings_id, category, amount, status, created_at, processed_at) VALUES
 (1, 'DEPOSIT', 1000, 'COMPLETED', '2026-02-02 10:00:00', '2026-02-02 10:00:00'),
 (1, 'DEPOSIT', 1000, 'COMPLETED', '2026-03-02 10:00:00', '2026-03-02 10:00:00'),
 (1, 'DEPOSIT',  500, 'COMPLETED', '2026-04-01 10:00:00', '2026-04-01 10:00:00'),
 (2, 'DEPOSIT',  800, 'COMPLETED', '2026-02-15 11:00:00', '2026-02-15 11:00:00'),
 (2, 'DEPOSIT',  300, 'FAILED',    '2026-03-15 11:00:00', '2026-03-15 11:00:00');

-- Withdrawal requests: the trigger creates the PENDING transaction; the admin review completes/rejects it
INSERT INTO withdrawal_requests (request_id, savings_id, amount, requested_at) VALUES
 (1, 1, 2000, '2026-05-10 09:00:00'),
 (2, 2, 3000, '2026-06-02 14:00:00'),
 (3, 1, 1000, datetime('now','localtime','-1 days'));

UPDATE withdrawal_requests SET status = 'APPROVED', reviewed_by = 1, reviewed_at = '2026-05-10 15:00:00' WHERE request_id = 1;

UPDATE withdrawal_requests SET status = 'REJECTED', reviewed_by = 2, reviewed_at = '2026-06-03 09:00:00', admin_note = 'Bank details mismatch: please correct the card holder name' WHERE request_id = 2;

INSERT INTO admin_activity_logs (admin_id, action_type, target_table, target_id, description, logged_at) VALUES
 (1, 'REGISTRATION_APPROVED', 'registration_applications', 1, 'Approved registration of Juan Dela Cruz', '2026-01-07 10:00:00'),
 (1, 'REGISTRATION_REJECTED', 'registration_applications', 5, 'Rejected registration of Carlo Mendoza (invalid ID)', '2026-09-30 13:00:00'),
 (1, 'LOAN_APPROVED',         'loans', 1, 'Approved loan #1 for user 1', '2026-07-30 10:00:00'),
 (2, 'LOAN_REJECTED',         'loans', 4, 'Rejected loan #4: employment not confirmed', '2026-09-03 11:00:00'),
 (1, 'WITHDRAWAL_APPROVED',   'withdrawal_requests', 1, 'Approved withdrawal request #1', '2026-05-10 15:00:00'),
 (2, 'WITHDRAWAL_REJECTED',   'withdrawal_requests', 2, 'Rejected withdrawal request #2', '2026-06-03 09:00:00');
