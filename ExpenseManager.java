import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedList;
import java.util.Vector;


public class ExpenseManager {

    private final Connection con;
    private final ArrayList<DataObserver> observers = new ArrayList<DataObserver>();

    public ExpenseManager() throws SQLException {
        con = DatabaseConnection.getInstance().getConnection();
        createTables();
    }

    // =========================================================
    // STATIC NESTED CLASS: total spent in one category
    // =========================================================

    public static class CategoryTotal {
        private final String category;
        private final double total;

        public CategoryTotal(String category, double total) {
            this.category = category;
            this.total = total;
        }

        public String getCategory() { return category; }
        public double getTotal()    { return total; }
    }

    // =========================================================
    // OBSERVER PATTERN (Subject side)
    // =========================================================

    /** attach(): a screen registers itself to be told about changes. */
    public void addObserver(DataObserver observer) {
        observers.add(observer);
    }

    /** notify(): tell every registered screen that the data changed. */
    private void notifyObservers() {
        Iterator<DataObserver> it = observers.iterator();
        while (it.hasNext()) {
            it.next().dataChanged();
        }
    }

    // =========================================================
    // SMALL HELPERS
    // =========================================================

    /** Closes a statement without crashing if something goes wrong. */
    private void close(Statement st) {
        if (st != null) {
            try {
                st.close();
            } catch (SQLException e) {
                System.out.println("Could not close statement: " + e.getMessage());
            }
        }
    }

    /** Rounds money to 2 decimal places, e.g. 10.005 -> 10.01 */
    public static double round(double value) {
        return Math.round(value * 100) / 100.0;
    }

    private static String clean(String text) {
        return (text == null) ? "" : text.trim();
    }

    // =========================================================
    // CREATE TABLES (same tables as the old version, so old data still works)
    // =========================================================

    private void createTables() throws SQLException {
        Statement st = null;
        try {
            st = con.createStatement();

            st.executeUpdate("CREATE TABLE IF NOT EXISTS expenses ("
                    + " id INT AUTO_INCREMENT PRIMARY KEY,"
                    + " title VARCHAR(150) DEFAULT '',"
                    + " amount DECIMAL(12,2) NOT NULL,"
                    + " category VARCHAR(100) NOT NULL,"
                    + " paid_by VARCHAR(100) DEFAULT '',"
                    + " expense_date DATE NOT NULL,"
                    + " notes TEXT,"
                    + " payment_method VARCHAR(60) DEFAULT '',"
                    + " recurring BOOLEAN DEFAULT FALSE,"
                    + " created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP)");

            st.executeUpdate("CREATE TABLE IF NOT EXISTS categories ("
                    + " id INT AUTO_INCREMENT PRIMARY KEY,"
                    + " name VARCHAR(100) NOT NULL UNIQUE,"
                    + " created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP)");

            st.executeUpdate("CREATE TABLE IF NOT EXISTS incomes ("
                    + " id INT AUTO_INCREMENT PRIMARY KEY,"
                    + " title VARCHAR(150) NOT NULL,"
                    + " amount DECIMAL(12,2) NOT NULL,"
                    + " source VARCHAR(150) DEFAULT '',"
                    + " recurrence VARCHAR(20) NOT NULL DEFAULT 'NONE',"
                    + " start_date DATE NOT NULL,"
                    + " created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP)");

            st.executeUpdate("CREATE TABLE IF NOT EXISTS savings_goals ("
                    + " id INT AUTO_INCREMENT PRIMARY KEY,"
                    + " category VARCHAR(100) NOT NULL UNIQUE,"
                    + " target_amount DECIMAL(12,2) NOT NULL DEFAULT 0,"
                    + " reserved_amount DECIMAL(12,2) NOT NULL DEFAULT 0,"
                    + " created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP)");

            st.executeUpdate("CREATE TABLE IF NOT EXISTS savings_contributions ("
                    + " id INT AUTO_INCREMENT PRIMARY KEY,"
                    + " goal_id INT NOT NULL,"
                    + " amount DECIMAL(12,2) NOT NULL,"
                    + " contribution_date DATE NOT NULL,"
                    + " note VARCHAR(255) DEFAULT '',"
                    + " created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,"
                    + " FOREIGN KEY (goal_id) REFERENCES savings_goals(id) ON DELETE CASCADE)");

            st.executeUpdate("CREATE TABLE IF NOT EXISTS app_settings ("
                    + " setting_key VARCHAR(100) PRIMARY KEY,"
                    + " setting_value VARCHAR(255) NOT NULL)");

            st.executeUpdate("INSERT IGNORE INTO app_settings(setting_key, setting_value)"
                    + " VALUES ('budget_limit', '2000.00')");

            st.executeUpdate("INSERT IGNORE INTO categories(name)"
                    + " VALUES ('Food'), ('Transport'), ('Utilities'), ('Supplies'), ('Other')");
        } finally {
            close(st);
        }
    }

    // =========================================================
    // CATEGORIES
    // =========================================================

    public Vector<String> getCategories() throws SQLException {
        Vector<String> list = new Vector<String>();
        Statement st = null;
        try {
            st = con.createStatement();
            ResultSet rs = st.executeQuery("SELECT name FROM categories ORDER BY name");
            while (rs.next()) {
                list.addElement(rs.getString("name"));
            }
        } finally {
            close(st);
        }
        return list;
    }

    public void addCategory(String name) throws SQLException, InvalidInputException {
        insertCategory(name);
        notifyObservers();
    }

    private void insertCategory(String name) throws SQLException, InvalidInputException {
        name = clean(name);
        if (name.isEmpty() || name.length() > 100) {
            throw new InvalidInputException("Enter a category name (maximum 100 characters).");
        }
        PreparedStatement ps = null;
        try {
            ps = con.prepareStatement("INSERT IGNORE INTO categories(name) VALUES (?)");
            ps.setString(1, name);
            ps.executeUpdate();
        } finally {
            close(ps);
        }
    }

    // =========================================================
    // BUDGET LIMIT (stored in app_settings)
    // =========================================================

    public double getBudgetLimit() throws SQLException {
        PreparedStatement ps = null;
        try {
            ps = con.prepareStatement(
                    "SELECT setting_value FROM app_settings WHERE setting_key = ?");
            ps.setString(1, "budget_limit");
            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                return Double.parseDouble(rs.getString(1));
            }
            return 2000.00;
        } finally {
            close(ps);
        }
    }

    public void setBudgetLimit(double limit) throws SQLException, InvalidInputException {
        if (limit <= 0) {
            throw new InvalidInputException("Budget limit must be greater than zero.");
        }
        PreparedStatement ps = null;
        try {
            ps = con.prepareStatement("INSERT INTO app_settings(setting_key, setting_value)"
                    + " VALUES ('budget_limit', ?)"
                    + " ON DUPLICATE KEY UPDATE setting_value = VALUES(setting_value)");
            ps.setString(1, String.format("%.2f", limit));
            ps.executeUpdate();
        } finally {
            close(ps);
        }
        notifyObservers();
    }

    // =========================================================
    // EXPENSES
    // =========================================================

    private void checkExpense(Expense e) throws InvalidInputException {
        if (clean(e.getTitle()).isEmpty()) {
            throw new InvalidInputException("Please enter an expense title.");
        }
        if (e.getAmount() <= 0) {
            throw new InvalidInputException("Amount must be greater than zero.");
        }
        if (clean(e.getCategory()).isEmpty()) {
            throw new InvalidInputException("Please choose a category.");
        }
    }

    public void addExpense(Expense e)
            throws SQLException, InvalidInputException, InsufficientBalanceException {
        checkExpense(e);
        if (e.getAmount() > getAmountLeftToSpend()) {
            throw new InsufficientBalanceException("Insufficient balance. This expense is more than "
                    + "your amount left to spend (AED " + String.format("%.2f", getAmountLeftToSpend()) + ").");
        }
        insertCategory(e.getCategory());

        PreparedStatement ps = null;
        try {
            ps = con.prepareStatement("INSERT INTO expenses"
                    + " (title, amount, category, expense_date, notes, payment_method)"
                    + " VALUES (?, ?, ?, ?, ?, ?)");
            ps.setString(1, clean(e.getTitle()));
            ps.setDouble(2, round(e.getAmount()));
            ps.setString(3, clean(e.getCategory()));
            ps.setString(4, e.getDate().toString());
            ps.setString(5, e.getNote());
            ps.setString(6, e.getPaymentMethod());
            ps.executeUpdate();
        } finally {
            close(ps);
        }
        notifyObservers();
    }

    public void updateExpense(Expense e)
            throws SQLException, InvalidInputException, InsufficientBalanceException {
        checkExpense(e);
        Expense old = getExpenseById(e.getId());
        if (old == null) {
            throw new InvalidInputException("Expense #" + e.getId() + " was not found.");
        }
        // the old amount is given back before checking the new amount
        double available = getAmountLeftToSpend() + old.getAmount();
        if (e.getAmount() > available + 0.001) {
            throw new InsufficientBalanceException(
                    "Insufficient balance for this updated expense (maximum AED "
                    + String.format("%.2f", available) + ").");
        }
        insertCategory(e.getCategory());

        PreparedStatement ps = null;
        try {
            ps = con.prepareStatement("UPDATE expenses SET title = ?, amount = ?, category = ?,"
                    + " expense_date = ?, notes = ?, payment_method = ? WHERE id = ?");
            ps.setString(1, clean(e.getTitle()));
            ps.setDouble(2, round(e.getAmount()));
            ps.setString(3, clean(e.getCategory()));
            ps.setString(4, e.getDate().toString());
            ps.setString(5, e.getNote());
            ps.setString(6, e.getPaymentMethod());
            ps.setInt(7, e.getId());
            ps.executeUpdate();
        } finally {
            close(ps);
        }
        notifyObservers();
    }

    public void deleteExpense(int id) throws SQLException, InvalidInputException {
        if (getExpenseById(id) == null) {
            throw new InvalidInputException("Expense #" + id + " was not found.");
        }
        PreparedStatement ps = null;
        try {
            ps = con.prepareStatement("DELETE FROM expenses WHERE id = ?");
            ps.setInt(1, id);
            ps.executeUpdate();
        } finally {
            close(ps);
        }
        notifyObservers();
    }

    private Expense readExpense(ResultSet rs) throws SQLException {
        SimpleDate date;
        try {
            date = SimpleDate.parse(rs.getString("expense_date"));
        } catch (InvalidInputException ex) {
            throw new SQLException("Bad date stored in the database: " + ex.getMessage());
        }
        return new Expense(rs.getInt("id"), rs.getString("title"), rs.getDouble("amount"),
                rs.getString("category"), date,
                rs.getString("payment_method"), rs.getString("notes"));
    }

    public Expense getExpenseById(int id) throws SQLException {
        PreparedStatement ps = null;
        try {
            ps = con.prepareStatement("SELECT * FROM expenses WHERE id = ?");
            ps.setInt(1, id);
            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                return readExpense(rs);
            }
            return null;
        } finally {
            close(ps);
        }
    }

    public ArrayList<Expense> getExpenses(SimpleDate from, SimpleDate to) throws SQLException {
        ArrayList<Expense> list = new ArrayList<Expense>();
        PreparedStatement ps = null;
        try {
            ps = con.prepareStatement("SELECT * FROM expenses"
                    + " WHERE expense_date BETWEEN ? AND ?");
            ps.setString(1, from.toString());
            ps.setString(2, to.toString());
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                list.add(readExpense(rs));
            }
        } finally {
            close(ps);
        }
        Collections.sort(list);      // uses Transaction.compareTo -> newest first
        return list;
    }

    /** Adds up a list of expenses using an Iterator. */
    public static double total(ArrayList<Expense> expenses) {
        double sum = 0;
        Iterator<Expense> it = expenses.iterator();
        while (it.hasNext()) {
            sum += it.next().getAmount();
        }
        return round(sum);
    }

    public double getMonthlyExpenseTotal(SimpleDate anyDayInMonth) throws SQLException {
        return total(getExpenses(anyDayInMonth.firstDayOfMonth(), anyDayInMonth.lastDayOfMonth()));
    }

    public boolean isBudgetExceeded(SimpleDate anyDayInMonth) throws SQLException {
        return getMonthlyExpenseTotal(anyDayInMonth) > getBudgetLimit();
    }

    public ArrayList<CategoryTotal> getCategoryTotals(SimpleDate anyDayInMonth) throws SQLException {
        ArrayList<CategoryTotal> list = new ArrayList<CategoryTotal>();
        PreparedStatement ps = null;
        try {
            ps = con.prepareStatement("SELECT category, SUM(amount) AS total FROM expenses"
                    + " WHERE expense_date BETWEEN ? AND ?"
                    + " GROUP BY category ORDER BY total DESC");
            ps.setString(1, anyDayInMonth.firstDayOfMonth().toString());
            ps.setString(2, anyDayInMonth.lastDayOfMonth().toString());
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                list.add(new CategoryTotal(rs.getString("category"), rs.getDouble("total")));
            }
        } finally {
            close(ps);
        }
        return list;
    }

    // =========================================================
    // INCOME
    // =========================================================

    public void addIncome(Income income) throws SQLException, InvalidInputException {
        if (clean(income.getTitle()).isEmpty()) {
            throw new InvalidInputException("Please enter a name for the income.");
        }
        if (income.getAmount() <= 0) {
            throw new InvalidInputException("Amount must be greater than zero.");
        }
        if (!Income.isValidRecurrence(income.getRecurrence())) {
            throw new InvalidInputException("Invalid income recurrence.");
        }
        PreparedStatement ps = null;
        try {
            ps = con.prepareStatement("INSERT INTO incomes"
                    + " (title, amount, source, recurrence, start_date) VALUES (?, ?, ?, ?, ?)");
            ps.setString(1, clean(income.getTitle()));
            ps.setDouble(2, round(income.getAmount()));
            ps.setString(3, clean(income.getSource()));
            ps.setString(4, income.getRecurrence());
            ps.setString(5, income.getStartDate().toString());
            ps.executeUpdate();
        } finally {
            close(ps);
        }
        notifyObservers();
    }

    public ArrayList<Income> getIncomeSchedules() throws SQLException {
        ArrayList<Income> list = new ArrayList<Income>();
        Statement st = null;
        try {
            st = con.createStatement();
            ResultSet rs = st.executeQuery("SELECT * FROM incomes");
            while (rs.next()) {
                SimpleDate start;
                try {
                    start = SimpleDate.parse(rs.getString("start_date"));
                } catch (InvalidInputException ex) {
                    throw new SQLException("Bad date stored in the database: " + ex.getMessage());
                }
                list.add(new Income(rs.getInt("id"), rs.getString("title"), rs.getDouble("amount"),
                        rs.getString("source"), rs.getString("recurrence"), start));
            }
        } finally {
            close(st);
        }
        Collections.sort(list);
        return list;
    }

    public ArrayList<Income> getIncomePayments(SimpleDate from, SimpleDate to) throws SQLException {
        ArrayList<Income> payments = new ArrayList<Income>();
        SimpleDate today = SimpleDate.today();
        for (Income schedule : getIncomeSchedules()) {
            LinkedList<Income> found = schedule.getPaymentsBetween(from, to, today);
            payments.addAll(found);
        }
        Collections.sort(payments);
        return payments;
    }

    public static double totalIncome(ArrayList<Income> payments) {
        double sum = 0;
        for (Income payment : payments) {
            sum += payment.getAmount();
        }
        return round(sum);
    }

    // =========================================================
    // SAVINGS GOALS
    // =========================================================

    private SavingsGoal readGoal(ResultSet rs) throws SQLException {
        return new SavingsGoal(rs.getInt("id"), rs.getString("category"),
                rs.getDouble("target_amount"), rs.getDouble("reserved_amount"));
    }

    public ArrayList<SavingsGoal> getGoals() throws SQLException {
        ArrayList<SavingsGoal> list = new ArrayList<SavingsGoal>();
        Statement st = null;
        try {
            st = con.createStatement();
            ResultSet rs = st.executeQuery("SELECT * FROM savings_goals ORDER BY category");
            while (rs.next()) {
                list.add(readGoal(rs));
            }
        } finally {
            close(st);
        }
        return list;
    }

    public SavingsGoal getGoalById(int id) throws SQLException {
        PreparedStatement ps = null;
        try {
            ps = con.prepareStatement("SELECT * FROM savings_goals WHERE id = ?");
            ps.setInt(1, id);
            ResultSet rs = ps.executeQuery();
            return rs.next() ? readGoal(rs) : null;
        } finally {
            close(ps);
        }
    }

    public SavingsGoal getGoalByName(String name) throws SQLException {
        PreparedStatement ps = null;
        try {
            ps = con.prepareStatement("SELECT * FROM savings_goals WHERE category = ?");
            ps.setString(1, clean(name));
            ResultSet rs = ps.executeQuery();
            return rs.next() ? readGoal(rs) : null;
        } finally {
            close(ps);
        }
    }

    public void saveGoal(String name, double target, double reserved)
            throws SQLException, InvalidInputException, InsufficientBalanceException {
        name = clean(name);
        if (name.isEmpty()) {
            throw new InvalidInputException("Please enter a name for the savings goal.");
        }
        if (target < 0 || reserved < 0) {
            throw new InvalidInputException("Amounts cannot be negative.");
        }
        if (target > 0 && reserved > target) {
            throw new InvalidInputException("Reserved amount cannot be more than the savings target.");
        }
        SavingsGoal existing = getGoalByName(name);
        double oldReserved = (existing == null) ? 0 : existing.getReserved();
        double increase = reserved - oldReserved;
        if (increase > getAmountLeftToSpend() + 0.001) {
            throw new InsufficientBalanceException(
                    "Insufficient balance to reserve that amount for savings.");
        }
        insertCategory(name);

        PreparedStatement ps = null;
        try {
            ps = con.prepareStatement("INSERT INTO savings_goals(category, target_amount, reserved_amount)"
                    + " VALUES (?, ?, ?) ON DUPLICATE KEY UPDATE"
                    + " target_amount = VALUES(target_amount), reserved_amount = VALUES(reserved_amount)");
            ps.setString(1, name);
            ps.setDouble(2, round(target));
            ps.setDouble(3, round(reserved));
            ps.executeUpdate();
        } finally {
            close(ps);
        }
        notifyObservers();
    }

    public void addContribution(int goalId, double amount, SimpleDate date, String note)
            throws SQLException, InvalidInputException, InsufficientBalanceException {
        if (amount <= 0) {
            throw new InvalidInputException("Amount must be greater than zero.");
        }
        SavingsGoal goal = getGoalById(goalId);
        if (goal == null) {
            throw new InvalidInputException("Savings goal not found.");
        }
        if (amount > getAmountLeftToSpend()) {
            throw new InsufficientBalanceException(
                    "Insufficient balance. This contribution is more than your amount left to spend.");
        }
        changeReserved(goal, goal.getReserved() + amount);
        insertSavingsRecord(goalId, amount, date, clean(note));
        notifyObservers();
    }

    public void withdrawSavings(int goalId, double amount, SimpleDate date, String note)
            throws SQLException, InvalidInputException {
        if (amount <= 0) {
            throw new InvalidInputException("Amount must be greater than zero.");
        }
        SavingsGoal goal = getGoalById(goalId);
        if (goal == null) {
            throw new InvalidInputException("Savings goal not found.");
        }
        if (amount > goal.getReserved() + 0.001) {
            throw new InvalidInputException("You cannot withdraw more than the AED "
                    + String.format("%.2f", goal.getReserved()) + " reserved in this goal.");
        }
        note = clean(note);
        changeReserved(goal, goal.getReserved() - amount);
        insertSavingsRecord(goalId, -amount, date,
                note.isEmpty() ? "Savings withdrawal" : "Withdrawal: " + note);
        notifyObservers();
    }

    private void changeReserved(SavingsGoal goal, double newReserved) throws SQLException {
        PreparedStatement ps = null;
        try {
            ps = con.prepareStatement("UPDATE savings_goals SET reserved_amount = ? WHERE id = ?");
            ps.setDouble(1, round(newReserved));
            ps.setInt(2, goal.getId());
            ps.executeUpdate();
        } finally {
            close(ps);
        }
    }

    private void insertSavingsRecord(int goalId, double amount, SimpleDate date, String note)
            throws SQLException {
        PreparedStatement ps = null;
        try {
            ps = con.prepareStatement("INSERT INTO savings_contributions"
                    + " (goal_id, amount, contribution_date, note) VALUES (?, ?, ?, ?)");
            ps.setInt(1, goalId);
            ps.setDouble(2, round(amount));
            ps.setString(3, date.toString());
            ps.setString(4, note);
            ps.executeUpdate();
        } finally {
            close(ps);
        }
    }

    public ArrayList<SavingsRecord> getSavingsHistory() throws SQLException {
        ArrayList<SavingsRecord> list = new ArrayList<SavingsRecord>();
        Statement st = null;
        try {
            st = con.createStatement();
            ResultSet rs = st.executeQuery("SELECT c.id, g.category, c.amount, c.contribution_date, c.note"
                    + " FROM savings_contributions c JOIN savings_goals g ON c.goal_id = g.id");
            while (rs.next()) {
                SimpleDate date;
                try {
                    date = SimpleDate.parse(rs.getString("contribution_date"));
                } catch (InvalidInputException ex) {
                    throw new SQLException("Bad date stored in the database: " + ex.getMessage());
                }
                list.add(new SavingsRecord(rs.getInt("id"), rs.getString("category"),
                        rs.getDouble("amount"), date, rs.getString("note")));
            }
        } finally {
            close(st);
        }
        Collections.sort(list);
        return list;
    }

    // =========================================================
    // SUMMARY NUMBERS
    // =========================================================

    public double getTotalIncome() throws SQLException {
        return totalIncome(getIncomePayments(SimpleDate.today().plusYears(-300), SimpleDate.today()));
    }

    public double getTotalExpenses() throws SQLException {
        Statement st = null;
        try {
            st = con.createStatement();
            ResultSet rs = st.executeQuery("SELECT COALESCE(SUM(amount), 0) FROM expenses");
            return rs.next() ? round(rs.getDouble(1)) : 0;
        } finally {
            close(st);
        }
    }

    public double getTotalReserved() throws SQLException {
        Statement st = null;
        try {
            st = con.createStatement();
            ResultSet rs = st.executeQuery("SELECT COALESCE(SUM(reserved_amount), 0) FROM savings_goals");
            return rs.next() ? round(rs.getDouble(1)) : 0;
        } finally {
            close(st);
        }
    }

    public double getAvailableBalance() throws SQLException {
        return round(getTotalIncome() - getTotalExpenses());
    }

    public double getAmountLeftToSpend() throws SQLException {
        return round(getAvailableBalance() - getTotalReserved());
    }

    public double getMonthIncome(SimpleDate anyDayInMonth) throws SQLException {
        return totalIncome(getIncomePayments(anyDayInMonth.firstDayOfMonth(),
                anyDayInMonth.lastDayOfMonth()));
    }
}
