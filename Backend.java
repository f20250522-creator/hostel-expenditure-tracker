
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.*;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.sql.*;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.*;

public class Backend {

    private static final int PORT = 8080;
    private static final String DB_URL =
            "jdbc:mysql://localhost:3306/hostel_expenses?createDatabaseIfNotExist=true&serverTimezone=UTC";

    private static String dbPassword;
    private static final String dbUser = "root";

    public static void main(String[] args) throws Exception {
        System.out.println("======================================");
        System.out.println("     HOSTEL EXPENDITURE MANAGER");
        System.out.println("======================================");

        Console console = System.console();

        if (console != null) {
            char[] password = console.readPassword("Enter MySQL root password: ");
            dbPassword = new String(password);
            Arrays.fill(password, ' ');
        } else {
            System.out.print("Enter MySQL root password: ");
            Scanner scanner = new Scanner(System.in);
            dbPassword = scanner.nextLine();
        }

        Class.forName("com.mysql.cj.jdbc.Driver");

        Database.initialize();

        HttpServer server = HttpServer.create(
                new InetSocketAddress(PORT), 0
        );

        server.createContext("/", new ApplicationHandler());
        server.setExecutor(null);
        server.start();

        System.out.println();
        System.out.println("Database connected successfully.");
        System.out.println("Application running at http://localhost:" + PORT);
        System.out.println("Keep this terminal open while using the application.");
    }

    static Connection getConnection() throws SQLException {
        return DriverManager.getConnection(DB_URL, dbUser, dbPassword);
    }

    // =========================================================
    // DATABASE INITIALIZATION
    // =========================================================

    static class Database {

        static void initialize() throws SQLException {
            try (Connection con = getConnection();
                 Statement st = con.createStatement()) {

                st.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS expenses (
                        id INT AUTO_INCREMENT PRIMARY KEY,
                        title VARCHAR(150) DEFAULT '',
                        amount DECIMAL(12,2) NOT NULL,
                        category VARCHAR(100) NOT NULL,
                        paid_by VARCHAR(100) DEFAULT '',
                        expense_date DATE NOT NULL,
                        notes TEXT,
                        payment_method VARCHAR(60) DEFAULT '',
                        recurring BOOLEAN DEFAULT FALSE,
                        created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
                    )
                """);

                st.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS categories (
                        id INT AUTO_INCREMENT PRIMARY KEY,
                        name VARCHAR(100) NOT NULL UNIQUE,
                        created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
                    )
                """);

                st.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS incomes (
                        id INT AUTO_INCREMENT PRIMARY KEY,
                        title VARCHAR(150) NOT NULL,
                        amount DECIMAL(12,2) NOT NULL,
                        source VARCHAR(150) DEFAULT '',
                        recurrence VARCHAR(20) NOT NULL DEFAULT 'NONE',
                        start_date DATE NOT NULL,
                        created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
                    )
                """);

                st.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS savings_goals (
                        id INT AUTO_INCREMENT PRIMARY KEY,
                        category VARCHAR(100) NOT NULL UNIQUE,
                        target_amount DECIMAL(12,2) NOT NULL DEFAULT 0,
                        reserved_amount DECIMAL(12,2) NOT NULL DEFAULT 0,
                        created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
                    )
                """);

                st.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS savings_contributions (
                        id INT AUTO_INCREMENT PRIMARY KEY,
                        goal_id INT NOT NULL,
                        amount DECIMAL(12,2) NOT NULL,
                        contribution_date DATE NOT NULL,
                        note VARCHAR(255) DEFAULT '',
                        created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
                        FOREIGN KEY (goal_id) REFERENCES savings_goals(id)
                            ON DELETE CASCADE
                    )
                """);

                st.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS app_settings (
                        setting_key VARCHAR(100) PRIMARY KEY,
                        setting_value VARCHAR(255) NOT NULL
                    )
                """);

                st.executeUpdate("""
                    INSERT IGNORE INTO app_settings(setting_key, setting_value)
                    VALUES ('budget_limit', '2000.00')
                """);

                // Copy any existing expense categories into the permanent
                // categories table.
                st.executeUpdate("""
                    INSERT IGNORE INTO categories(name)
                    SELECT DISTINCT category
                    FROM expenses
                    WHERE category IS NOT NULL AND category <> ''
                """);

                st.executeUpdate("""
                    INSERT IGNORE INTO categories(name)
                    VALUES ('Food'), ('Transport'), ('Utilities'),
                           ('Supplies'), ('Other')
                """);
            }
        }
    }

    // =========================================================
    // DATA MODELS
    // =========================================================

    record Expense(
            int id,
            String title,
            BigDecimal amount,
            String category,
            LocalDate date,
            String note,
            String paymentMethod
    ) {}

    record Income(
            int id,
            String title,
            BigDecimal amount,
            String source,
            String recurrence,
            LocalDate startDate
    ) {}

    record IncomeEntry(
            String title,
            BigDecimal amount,
            String source,
            LocalDate date,
            String recurrence
    ) {}

    record Goal(
            int id,
            String category,
            BigDecimal target,
            BigDecimal reserved
    ) {}

    record Contribution(
            String category,
            BigDecimal amount,
            LocalDate date,
            String note
    ) {}

    record Summary(
            BigDecimal totalIncome,
            BigDecimal totalExpenses,
            BigDecimal totalReserved,
            BigDecimal availableBalance,
            BigDecimal amountLeftToSpend,
            BigDecimal budget,
            BigDecimal currentMonthIncome,
            BigDecimal currentMonthExpenses
    ) {}

    record CategoryTotal(String category, BigDecimal amount) {}

    // =========================================================
    // DATABASE OPERATIONS
    // =========================================================

    static class Repository {

        static BigDecimal money(String value) {
            return new BigDecimal(value.trim());
        }

        static String setting(String key, String fallback) throws SQLException {
            try (Connection con = getConnection();
                 PreparedStatement ps = con.prepareStatement(
                         "SELECT setting_value FROM app_settings WHERE setting_key=?")) {
                ps.setString(1, key);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? rs.getString(1) : fallback;
                }
            }
        }

        static void updateSetting(String key, String value) throws SQLException {
            try (Connection con = getConnection();
                 PreparedStatement ps = con.prepareStatement("""
                    INSERT INTO app_settings(setting_key, setting_value)
                    VALUES (?, ?)
                    ON DUPLICATE KEY UPDATE setting_value=VALUES(setting_value)
                 """)) {
                ps.setString(1, key);
                ps.setString(2, value);
                ps.executeUpdate();
            }
        }

        static List<String> categories() throws SQLException {
            List<String> result = new ArrayList<>();
            try (Connection con = getConnection();
                 PreparedStatement ps = con.prepareStatement(
                         "SELECT name FROM categories ORDER BY name");
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) result.add(rs.getString(1));
            }
            return result;
        }

        static void addCategory(String name) throws SQLException {
            name = name.trim();
            if (name.isEmpty() || name.length() > 100)
                throw new IllegalArgumentException("Enter a category name (maximum 100 characters).");

            try (Connection con = getConnection();
                 PreparedStatement ps = con.prepareStatement(
                         "INSERT IGNORE INTO categories(name) VALUES (?)")) {
                ps.setString(1, name);
                ps.executeUpdate();
            }
        }

        static void addExpense(
                String title, BigDecimal amount, String category,
                LocalDate date, String note, String paymentMethod
        ) throws SQLException {

            addCategory(category);

            try (Connection con = getConnection();
                 PreparedStatement ps = con.prepareStatement("""
                    INSERT INTO expenses
                    (title, amount, category, expense_date, notes, payment_method)
                    VALUES (?, ?, ?, ?, ?, ?)
                 """)) {
                ps.setString(1, title);
                ps.setBigDecimal(2, amount);
                ps.setString(3, category);
                ps.setDate(4, java.sql.Date.valueOf(date));
                ps.setString(5, note);
                ps.setString(6, paymentMethod);
                ps.executeUpdate();
            }
        }

        static void updateExpense(
                int id, String title, BigDecimal amount, String category,
                LocalDate date, String note, String paymentMethod
        ) throws SQLException {

            addCategory(category);

            try (Connection con = getConnection();
                 PreparedStatement ps = con.prepareStatement("""
                    UPDATE expenses
                    SET title=?, amount=?, category=?, expense_date=?,
                        notes=?, payment_method=?
                    WHERE id=?
                 """)) {
                ps.setString(1, title);
                ps.setBigDecimal(2, amount);
                ps.setString(3, category);
                ps.setDate(4, java.sql.Date.valueOf(date));
                ps.setString(5, note);
                ps.setString(6, paymentMethod);
                ps.setInt(7, id);
                ps.executeUpdate();
            }
        }

        static List<Expense> expenses(LocalDate from, LocalDate to)
                throws SQLException {

            List<Expense> result = new ArrayList<>();

            try (Connection con = getConnection();
                 PreparedStatement ps = con.prepareStatement("""
                    SELECT id, title, amount, category, expense_date,
                           notes, payment_method
                    FROM expenses
                    WHERE expense_date BETWEEN ? AND ?
                    ORDER BY expense_date DESC, id DESC
                 """)) {

                ps.setDate(1, java.sql.Date.valueOf(from));
                ps.setDate(2, java.sql.Date.valueOf(to));

                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        result.add(new Expense(
                                rs.getInt("id"),
                                rs.getString("title"),
                                rs.getBigDecimal("amount"),
                                rs.getString("category"),
                                rs.getDate("expense_date").toLocalDate(),
                                rs.getString("notes"),
                                rs.getString("payment_method")
                        ));
                    }
                }
            }
            return result;
        }

        static Expense expenseById(int id) throws SQLException {
            try (Connection con = getConnection();
                 PreparedStatement ps = con.prepareStatement("""
                    SELECT id, title, amount, category, expense_date,
                           notes, payment_method
                    FROM expenses WHERE id=?
                 """)) {
                ps.setInt(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) return null;
                    return new Expense(
                            rs.getInt("id"),
                            rs.getString("title"),
                            rs.getBigDecimal("amount"),
                            rs.getString("category"),
                            rs.getDate("expense_date").toLocalDate(),
                            rs.getString("notes"),
                            rs.getString("payment_method")
                    );
                }
            }
        }

        static void deleteExpense(int id) throws SQLException {
            try (Connection con = getConnection();
                 PreparedStatement ps = con.prepareStatement(
                         "DELETE FROM expenses WHERE id=?")) {
                ps.setInt(1, id);
                ps.executeUpdate();
            }
        }

        static void addIncome(
                String title, BigDecimal amount, String source,
                String recurrence, LocalDate startDate
        ) throws SQLException {

            try (Connection con = getConnection();
                 PreparedStatement ps = con.prepareStatement("""
                    INSERT INTO incomes(title, amount, source, recurrence, start_date)
                    VALUES (?, ?, ?, ?, ?)
                 """)) {
                ps.setString(1, title);
                ps.setBigDecimal(2, amount);
                ps.setString(3, source);
                ps.setString(4, recurrence);
                ps.setDate(5, java.sql.Date.valueOf(startDate));
                ps.executeUpdate();
            }
        }

        static List<Income> incomes() throws SQLException {
            List<Income> result = new ArrayList<>();

            try (Connection con = getConnection();
                 PreparedStatement ps = con.prepareStatement("""
                    SELECT id, title, amount, source, recurrence, start_date
                    FROM incomes ORDER BY start_date DESC, id DESC
                 """);
                 ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {
                    result.add(new Income(
                            rs.getInt("id"),
                            rs.getString("title"),
                            rs.getBigDecimal("amount"),
                            rs.getString("source"),
                            rs.getString("recurrence"),
                            rs.getDate("start_date").toLocalDate()
                    ));
                }
            }
            return result;
        }

        // Recurring income is counted only on dates that have arrived.
        static List<IncomeEntry> incomeEntries(
                LocalDate from, LocalDate to
        ) throws SQLException {

            List<IncomeEntry> result = new ArrayList<>();
            LocalDate today = LocalDate.now();
            LocalDate effectiveTo = to.isAfter(today) ? today : to;

            if (effectiveTo.isBefore(from)) return result;

            for (Income income : incomes()) {
                LocalDate start = income.startDate();

                if ("NONE".equals(income.recurrence())) {
                    if (!start.isBefore(from) && !start.isAfter(effectiveTo)) {
                        result.add(new IncomeEntry(
                                income.title(), income.amount(), income.source(),
                                start, "One-time"
                        ));
                    }
                    continue;
                }

                if (start.isAfter(effectiveTo)) continue;

                LocalDate occurrence = start;

                if ("MONTHLY".equals(income.recurrence())) {
                    long months = Math.max(0,
                            java.time.temporal.ChronoUnit.MONTHS.between(start, from));
                    occurrence = start.plusMonths(months);
                    while (occurrence.isBefore(from)) {
                        occurrence = occurrence.plusMonths(1);
                    }

                    while (!occurrence.isAfter(effectiveTo)) {
                        result.add(new IncomeEntry(
                                income.title(), income.amount(), income.source(),
                                occurrence, "Monthly"
                        ));
                        occurrence = occurrence.plusMonths(1);
                    }
                } else if ("ANNUALLY".equals(income.recurrence())) {
                    long years = Math.max(0,
                            java.time.temporal.ChronoUnit.YEARS.between(start, from));
                    occurrence = start.plusYears(years);
                    while (occurrence.isBefore(from)) {
                        occurrence = occurrence.plusYears(1);
                    }

                    while (!occurrence.isAfter(effectiveTo)) {
                        result.add(new IncomeEntry(
                                income.title(), income.amount(), income.source(),
                                occurrence, "Annually"
                        ));
                        occurrence = occurrence.plusYears(1);
                    }
                }
            }

            result.sort(Comparator.comparing(IncomeEntry::date).reversed());
            return result;
        }

        static List<Goal> goals() throws SQLException {
            List<Goal> result = new ArrayList<>();

            try (Connection con = getConnection();
                 PreparedStatement ps = con.prepareStatement("""
                    SELECT id, category, target_amount, reserved_amount
                    FROM savings_goals ORDER BY category
                 """);
                 ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {
                    result.add(new Goal(
                            rs.getInt("id"),
                            rs.getString("category"),
                            rs.getBigDecimal("target_amount"),
                            rs.getBigDecimal("reserved_amount")
                    ));
                }
            }
            return result;
        }

        static Goal goalById(int id) throws SQLException {
            try (Connection con = getConnection();
                 PreparedStatement ps = con.prepareStatement(
                         "SELECT id, category, target_amount, reserved_amount FROM savings_goals WHERE id=?")) {
                ps.setInt(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) return null;
                    return new Goal(rs.getInt("id"), rs.getString("category"),
                            rs.getBigDecimal("target_amount"), rs.getBigDecimal("reserved_amount"));
                }
            }
        }

        static Goal goalByCategory(String category) throws SQLException {
            try (Connection con = getConnection();
                 PreparedStatement ps = con.prepareStatement(
                         "SELECT id, category, target_amount, reserved_amount FROM savings_goals WHERE category=?")) {
                ps.setString(1, category);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) return null;
                    return new Goal(rs.getInt("id"), rs.getString("category"),
                            rs.getBigDecimal("target_amount"), rs.getBigDecimal("reserved_amount"));
                }
            }
        }

        static void saveGoal(
                String category, BigDecimal target, BigDecimal reserved
        ) throws SQLException {

            addCategory(category);

            try (Connection con = getConnection();
                 PreparedStatement ps = con.prepareStatement("""
                    INSERT INTO savings_goals(category, target_amount, reserved_amount)
                    VALUES (?, ?, ?)
                    ON DUPLICATE KEY UPDATE
                        target_amount=VALUES(target_amount),
                        reserved_amount=VALUES(reserved_amount)
                 """)) {
                ps.setString(1, category);
                ps.setBigDecimal(2, target);
                ps.setBigDecimal(3, reserved);
                ps.executeUpdate();
            }
        }

        static void addContribution(
                int goalId, BigDecimal amount, LocalDate date, String note
        ) throws SQLException {
            try (Connection con = getConnection()) {
                con.setAutoCommit(false);
                try {
                    BigDecimal reserved;
                    try (PreparedStatement lock = con.prepareStatement(
                            "SELECT reserved_amount FROM savings_goals WHERE id=? FOR UPDATE")) {
                        lock.setInt(1, goalId);
                        try (ResultSet rs = lock.executeQuery()) {
                            if (!rs.next()) throw new IllegalArgumentException("Savings goal not found.");
                            reserved = rs.getBigDecimal(1);
                        }
                    }
                    try (PreparedStatement update = con.prepareStatement(
                            "UPDATE savings_goals SET reserved_amount=? WHERE id=?")) {
                        update.setBigDecimal(1, reserved.add(amount));
                        update.setInt(2, goalId);
                        update.executeUpdate();
                    }
                    try (PreparedStatement insert = con.prepareStatement("""
                            INSERT INTO savings_contributions
                            (goal_id, amount, contribution_date, note)
                            VALUES (?, ?, ?, ?)
                            """)) {
                        insert.setInt(1, goalId);
                        insert.setBigDecimal(2, amount);
                        insert.setDate(3, java.sql.Date.valueOf(date));
                        insert.setString(4, note);
                        insert.executeUpdate();
                    }
                    con.commit();
                } catch (Exception ex) {
                    con.rollback();
                    throw ex;
                } finally {
                    con.setAutoCommit(true);
                }
            }
        }

        static void withdrawSavings(
                int goalId, BigDecimal amount, LocalDate date, String note
        ) throws SQLException {
            try (Connection con = getConnection()) {
                con.setAutoCommit(false);
                try {
                    BigDecimal reserved;
                    try (PreparedStatement lock = con.prepareStatement(
                            "SELECT reserved_amount FROM savings_goals WHERE id=? FOR UPDATE")) {
                        lock.setInt(1, goalId);
                        try (ResultSet rs = lock.executeQuery()) {
                            if (!rs.next()) throw new IllegalArgumentException("Savings goal not found.");
                            reserved = rs.getBigDecimal(1);
                        }
                    }
                    if (amount.compareTo(reserved) > 0)
                        throw new IllegalArgumentException("Withdrawal cannot exceed the amount reserved in this goal.");
                    try (PreparedStatement update = con.prepareStatement(
                            "UPDATE savings_goals SET reserved_amount=? WHERE id=?")) {
                        update.setBigDecimal(1, reserved.subtract(amount));
                        update.setInt(2, goalId);
                        update.executeUpdate();
                    }
                    try (PreparedStatement insert = con.prepareStatement("""
                            INSERT INTO savings_contributions
                            (goal_id, amount, contribution_date, note)
                            VALUES (?, ?, ?, ?)
                            """)) {
                        insert.setInt(1, goalId);
                        insert.setBigDecimal(2, amount.negate());
                        insert.setDate(3, java.sql.Date.valueOf(date));
                        insert.setString(4, note == null || note.isBlank() ? "Savings withdrawal" : "Withdrawal: " + note);
                        insert.executeUpdate();
                    }
                    con.commit();
                } catch (Exception ex) {
                    con.rollback();
                    throw ex;
                } finally {
                    con.setAutoCommit(true);
                }
            }
        }

        static List<Contribution> contributions() throws SQLException {
            List<Contribution> result = new ArrayList<>();

            try (Connection con = getConnection();
                 PreparedStatement ps = con.prepareStatement("""
                    SELECT g.category, c.amount, c.contribution_date, c.note
                    FROM savings_contributions c
                    JOIN savings_goals g ON c.goal_id=g.id
                    ORDER BY c.contribution_date DESC, c.id DESC
                 """);
                 ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {
                    result.add(new Contribution(
                            rs.getString("category"),
                            rs.getBigDecimal("amount"),
                            rs.getDate("contribution_date").toLocalDate(),
                            rs.getString("note")
                    ));
                }
            }
            return result;
        }

        static BigDecimal monthlyExpenseTotal(YearMonth month) throws SQLException {
            try (Connection con = getConnection();
                 PreparedStatement ps = con.prepareStatement("""
                    SELECT COALESCE(SUM(amount),0) FROM expenses
                    WHERE expense_date BETWEEN ? AND ?
                    """)) {
                ps.setDate(1, java.sql.Date.valueOf(month.atDay(1)));
                ps.setDate(2, java.sql.Date.valueOf(month.atEndOfMonth()));
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? rs.getBigDecimal(1) : BigDecimal.ZERO;
                }
            }
        }

        static List<CategoryTotal> categoryTotals(YearMonth month) throws SQLException {
            List<CategoryTotal> result = new ArrayList<>();
            try (Connection con = getConnection();
                 PreparedStatement ps = con.prepareStatement("""
                    SELECT category, COALESCE(SUM(amount),0) AS total
                    FROM expenses WHERE expense_date BETWEEN ? AND ?
                    GROUP BY category ORDER BY total DESC
                    """)) {
                ps.setDate(1, java.sql.Date.valueOf(month.atDay(1)));
                ps.setDate(2, java.sql.Date.valueOf(month.atEndOfMonth()));
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) result.add(new CategoryTotal(rs.getString("category"), rs.getBigDecimal("total")));
                }
            }
            return result;
        }

        static Summary summary() throws SQLException {
            LocalDate today = LocalDate.now();
            YearMonth currentMonth = YearMonth.from(today);

            BigDecimal income = BigDecimal.ZERO;
            for (IncomeEntry entry : incomeEntries(LocalDate.of(1900, 1, 1), today))
                income = income.add(entry.amount());

            BigDecimal expenses = BigDecimal.ZERO;
            try (Connection con = getConnection();
                 PreparedStatement ps = con.prepareStatement("SELECT COALESCE(SUM(amount),0) FROM expenses");
                 ResultSet rs = ps.executeQuery()) {
                if (rs.next()) expenses = rs.getBigDecimal(1);
            }

            BigDecimal reserved = BigDecimal.ZERO;
            try (Connection con = getConnection();
                 PreparedStatement ps = con.prepareStatement("SELECT COALESCE(SUM(reserved_amount),0) FROM savings_goals");
                 ResultSet rs = ps.executeQuery()) {
                if (rs.next()) reserved = rs.getBigDecimal(1);
            }

            BigDecimal monthIncome = BigDecimal.ZERO;
            for (IncomeEntry entry : incomeEntries(currentMonth.atDay(1), today))
                monthIncome = monthIncome.add(entry.amount());
            BigDecimal monthExpenses = monthlyExpenseTotal(currentMonth);

            BigDecimal balance = income.subtract(expenses);
            BigDecimal left = balance.subtract(reserved);
            BigDecimal budget = money(setting("budget_limit", "2000.00"));
            return new Summary(income, expenses, reserved, balance, left, budget,
                    monthIncome, monthExpenses);
        }

    }

    // =========================================================
    // HTTP HANDLER
    // =========================================================

    static class ApplicationHandler implements com.sun.net.httpserver.HttpHandler {

        private Integer lastDeletedId;

        @Override
        public void handle(HttpExchange exchange) throws IOException {
            try {
                String method = exchange.getRequestMethod();

                if ("POST".equalsIgnoreCase(method)) {
                    Map<String, String> form = parseForm(exchange);
                    String action = form.getOrDefault("action", "");

                    try {
                        handleAction(action, form);
                        String successMessage = "Action completed successfully.";
                        if ("addExpense".equals(action) || "updateExpense".equals(action)) {
                            LocalDate expenseDate = LocalDate.parse(form.get("date"));
                            BigDecimal budget = Repository.summary().budget();
                            if (Repository.monthlyExpenseTotal(YearMonth.from(expenseDate)).compareTo(budget) > 0) {
                                successMessage = "Expense saved, but the monthly budget limit has been exceeded. You can continue spending while your available balance remains sufficient.";
                            }
                        }
                        redirect(exchange, form.getOrDefault("returnPage", "home"), successMessage, "");
                    } catch (Exception ex) {
                        redirect(exchange, form.getOrDefault("returnPage", "home"),
                                "", ex.getMessage() == null ? "Something went wrong." : ex.getMessage());
                    }
                    return;
                }

                Map<String, String> query = parseQuery(
                        exchange.getRequestURI().getRawQuery());

                String page = query.getOrDefault("page", "home");
                String section = query.getOrDefault("section", "expenses");

                LocalDate today = LocalDate.now();
                String summaryType = query.getOrDefault("summaryType", "");
                LocalDate from = parseDate(query.get("from"), today.withDayOfMonth(1));
                LocalDate to = parseDate(query.get("to"), today);

                if ("monthly".equals(summaryType)) {
                    int year = parseInt(query.get("year"), today.getYear());
                    int month = Math.max(1, Math.min(12, parseInt(query.get("month"), today.getMonthValue())));
                    YearMonth selected = YearMonth.of(year, month);
                    from = selected.atDay(1);
                    to = selected.atEndOfMonth();
                } else if ("annual".equals(summaryType)) {
                    int year = parseInt(query.get("year"), today.getYear());
                    from = LocalDate.of(year, 1, 1);
                    to = LocalDate.of(year, 12, 31);
                }

                if (from.isAfter(to)) {
                    LocalDate temp = from;
                    from = to;
                    to = temp;
                }

                List<Expense> expenses = Repository.expenses(from, to);
                List<IncomeEntry> incomeEntries =
                        Repository.incomeEntries(from, to);

                String html = Frontend.generatePage(
                        page,
                        section,
                        from,
                        to,
                        expenses,
                        incomeEntries,
                        Repository.incomes(),
                        Repository.categories(),
                        Repository.categoryTotals(YearMonth.from(today)),
                        summaryType,
                        Repository.goals(),
                        Repository.contributions(),
                        Repository.summary(),
                        lastDeletedId,
                        query.getOrDefault("message", ""),
                        query.getOrDefault("error", "")
                );

                byte[] bytes = html.getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().set(
                        "Content-Type", "text/html; charset=UTF-8");
                exchange.sendResponseHeaders(200, bytes.length);
                try (OutputStream os = exchange.getResponseBody()) {
                    os.write(bytes);
                }

            } catch (Exception ex) {
                String error = "<h2>Application error</h2><pre>" +
                        Frontend.escape(ex.getMessage()) + "</pre>";
                byte[] bytes = error.getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(500, bytes.length);
                exchange.getResponseBody().write(bytes);
                exchange.close();
            }
        }

        private void handleAction(String action, Map<String, String> f)
                throws Exception {

            switch (action) {
                case "addExpense" -> {
                    BigDecimal amount = positiveAmount(f.get("amount"));
                    if (amount.compareTo(Repository.summary().amountLeftToSpend()) > 0)
                        throw new IllegalArgumentException("Insufficient available balance. The expense exceeds your current amount left to spend.");
                    Repository.addExpense(
                            f.get("title"), amount, f.get("category"),
                            LocalDate.parse(f.get("date")),
                            f.getOrDefault("note", ""),
                            f.getOrDefault("paymentMethod", "")
                    );
                }

                case "updateExpense" -> {
                    BigDecimal amount = positiveAmount(f.get("amount"));
                    Backend.Expense oldExpense = Repository.expenseById(Integer.parseInt(f.get("id")));
                    if (oldExpense == null) throw new IllegalArgumentException("Expense not found.");
                    BigDecimal availableIncludingOld = Repository.summary().amountLeftToSpend().add(oldExpense.amount());
                    if (amount.compareTo(availableIncludingOld) > 0)
                        throw new IllegalArgumentException("Insufficient available balance for this updated expense.");
                    Repository.updateExpense(
                            Integer.parseInt(f.get("id")),
                            f.get("title"), amount, f.get("category"),
                            LocalDate.parse(f.get("date")),
                            f.getOrDefault("note", ""),
                            f.getOrDefault("paymentMethod", "")
                    );
                }

                case "deleteExpense" -> {
                    int id = Integer.parseInt(f.get("id"));
                    if (Repository.expenseById(id) == null)
                        throw new IllegalArgumentException("Expense not found.");
                    Repository.deleteExpense(id);
                    lastDeletedId = id;
                }

                case "undoDeletion" -> {
                    throw new IllegalArgumentException(
                            "Undo deletion requires the deleted record to be retained. " +
                            "Use the database backup if it has already been permanently deleted."
                    );
                }

                case "addCategory" ->
                        Repository.addCategory(f.get("categoryName"));

                case "updateBudget" -> {
                    BigDecimal amount = positiveAmount(f.get("budget"));
                    Repository.updateSetting("budget_limit", amount.toPlainString());
                }

                case "addIncome" -> {
                    BigDecimal amount = positiveAmount(f.get("amount"));
                    String recurrence = f.get("recurrence");
                    if (!List.of("NONE", "MONTHLY", "ANNUALLY").contains(recurrence))
                        throw new IllegalArgumentException("Invalid income recurrence.");

                    Repository.addIncome(
                            f.get("title"), amount,
                            f.getOrDefault("source", ""),
                            recurrence,
                            LocalDate.parse(f.get("date"))
                    );
                }

                case "saveGoal" -> {
                    BigDecimal target = nonNegativeAmount(f.get("target"));
                    BigDecimal reserved = nonNegativeAmount(f.get("reserved"));
                    Backend.Goal existing = Repository.goalByCategory(f.get("category"));
                    BigDecimal oldReserved = existing == null ? BigDecimal.ZERO : existing.reserved();
                    BigDecimal increase = reserved.subtract(oldReserved);
                    if (increase.compareTo(Repository.summary().amountLeftToSpend()) > 0)
                        throw new IllegalArgumentException("Insufficient available balance to reserve that amount for savings.");
                    if (reserved.compareTo(target) > 0 && target.compareTo(BigDecimal.ZERO) > 0)
                        throw new IllegalArgumentException("Reserved amount cannot exceed the savings goal.");
                    Repository.saveGoal(f.get("category"), target, reserved);
                }

                case "addContribution" -> {
                    BigDecimal amount = positiveAmount(f.get("amount"));
                    if (amount.compareTo(Repository.summary().amountLeftToSpend()) > 0)
                        throw new IllegalArgumentException("Insufficient available balance. This savings contribution exceeds the amount left to spend.");
                    Repository.addContribution(
                            Integer.parseInt(f.get("goalId")),
                            amount,
                            LocalDate.parse(f.get("date")),
                            f.getOrDefault("note", "")
                    );
                }

                case "withdrawSavings" -> {
                    BigDecimal amount = positiveAmount(f.get("amount"));
                    Repository.withdrawSavings(
                            Integer.parseInt(f.get("goalId")), amount,
                            LocalDate.parse(f.get("date")), f.getOrDefault("note", "")
                    );
                }

                default -> throw new IllegalArgumentException("Unknown action.");
            }
        }

        private static BigDecimal positiveAmount(String value) {
            BigDecimal amount = new BigDecimal(value);
            if (amount.compareTo(BigDecimal.ZERO) <= 0)
                throw new IllegalArgumentException("Amount must be greater than zero.");
            return amount;
        }

        private static BigDecimal nonNegativeAmount(String value) {
            BigDecimal amount = new BigDecimal(value);
            if (amount.compareTo(BigDecimal.ZERO) < 0)
                throw new IllegalArgumentException("Amount cannot be negative.");
            return amount;
        }

        private static int parseInt(String value, int fallback) {
            try { return value == null || value.isBlank() ? fallback : Integer.parseInt(value); }
            catch (NumberFormatException ex) { return fallback; }
        }

        private static LocalDate parseDate(String value, LocalDate fallback) {
            try {
                return value == null || value.isBlank()
                        ? fallback : LocalDate.parse(value);
            } catch (Exception ex) {
                return fallback;
            }
        }

        private static Map<String, String> parseForm(HttpExchange exchange)
                throws IOException {
            String body = new String(
                    exchange.getRequestBody().readAllBytes(),
                    StandardCharsets.UTF_8);
            return parseQuery(body);
        }

        private static Map<String, String> parseQuery(String query) {
            Map<String, String> result = new HashMap<>();
            if (query == null || query.isBlank()) return result;

            for (String pair : query.split("&")) {
                String[] parts = pair.split("=", 2);
                String key = URLDecoder.decode(parts[0], StandardCharsets.UTF_8);
                String value = parts.length > 1
                        ? URLDecoder.decode(parts[1], StandardCharsets.UTF_8)
                        : "";
                result.put(key, value);
            }
            return result;
        }

        private static void redirect(
                HttpExchange exchange, String page, String message, String error
        ) throws IOException {
            String location = "/?page=" + encode(page);
            if (!message.isBlank()) location += "&message=" + encode(message);
            if (!error.isBlank()) location += "&error=" + encode(error);

            exchange.getResponseHeaders().set("Location", location);
            exchange.sendResponseHeaders(303, -1);
            exchange.close();
        }

        private static String encode(String value) {
            return java.net.URLEncoder.encode(value, StandardCharsets.UTF_8);
        }
    }
}
