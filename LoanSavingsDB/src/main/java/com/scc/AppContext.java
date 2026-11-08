package com.scc;

import com.scc.dao.AuthDao;
import com.scc.dao.BillingDao;
import com.scc.dao.DatabaseInitializer;
import com.scc.dao.LoanDao;
import com.scc.dao.MoneyBackDao;
import com.scc.dao.NotificationDao;
import com.scc.dao.ReportDao;
import com.scc.dao.SavingsDao;
import com.scc.dao.UserDao;
import com.scc.ui.ConsoleInput;

import java.sql.SQLException;

/**
 * Holds the single shared instance of every DAO and of the console input (one Scanner).
 * It is created once in Main and passed to every screen, so nothing is created twice.
 */
public class AppContext {

    public final ConsoleInput in;
    public final DatabaseInitializer initializer = new DatabaseInitializer();
    public final AuthDao authDao = new AuthDao();
    public final UserDao userDao = new UserDao();
    public final LoanDao loanDao = new LoanDao();
    public final BillingDao billingDao = new BillingDao();
    public final SavingsDao savingsDao = new SavingsDao();
    public final MoneyBackDao moneyBackDao = new MoneyBackDao();
    public final NotificationDao notificationDao = new NotificationDao();
    public final ReportDao reportDao = new ReportDao();

    public AppContext(ConsoleInput in) {
        this.in = in;
    }

    /**
     * The jobs a cron would do, run whenever the program starts (or the admin asks):
     * generate the next monthly bills, mark late bills OVERDUE (+2% penalty, account DISABLED),
     * and downgrade Premium accounts whose savings stayed at 0 for 3 months.
     */
    public String runSystemChecks() throws SQLException {
        int newBills = billingDao.generateDueStatements();
        int overdue = billingDao.refreshOverdueBills();
        int downgraded = userDao.downgradeInactivePremium();
        return "New monthly bills: " + newBills + " | Bills turned overdue: " + overdue + " | Premium accounts downgraded: " + downgraded;
    }
}
