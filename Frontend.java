
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;

public class Frontend {

    private static final DateTimeFormatter DATE =
            DateTimeFormatter.ofPattern("dd MMM yyyy");

    public static String generatePage(
            String page,
            String section,
            LocalDate from,
            LocalDate to,
            List<Backend.Expense> expenses,
            List<Backend.IncomeEntry> incomeEntries,
            List<Backend.Income> incomes,
            List<String> categories,
            List<Backend.CategoryTotal> categoryTotals,
            String summaryType,
            List<Backend.Goal> goals,
            List<Backend.Contribution> contributions,
            Backend.Summary summary,
            Integer lastDeletedId,
            String message,
            String error
    ) {
        StringBuilder h = new StringBuilder();

        h.append("""
        <!DOCTYPE html>
        <html lang="en">
        <head>
            <meta charset="UTF-8">
            <meta name="viewport" content="width=device-width, initial-scale=1">
            <title>Hostel Expense Manager</title>
            <style>
                * { box-sizing: border-box; }
                body {
                    margin: 0;
                    font-family: Arial, Helvetica, sans-serif;
                    background: #10131c;
                    color: #edf0f7;
                }
                .layout { display: flex; min-height: 100vh; }
                .sidebar {
                    width: 225px;
                    background: #171c29;
                    padding: 28px 18px;
                    border-right: 1px solid #293044;
                    flex-shrink: 0;
                }
                .brand {
                    font-size: 19px;
                    font-weight: bold;
                    margin: 0 0 35px;
                    line-height: 1.4;
                }
                .brand span { color: #8d9cff; }
                .nav a {
                    display: block;
                    color: #aab2c5;
                    text-decoration: none;
                    padding: 13px 14px;
                    border-radius: 9px;
                    margin-bottom: 8px;
                }
                .nav a.active, .nav a:hover {
                    background: #293451;
                    color: white;
                }
                main { flex: 1; padding: 30px; min-width: 0; }
                h1 { font-size: 27px; margin: 0 0 8px; }
                h2 { font-size: 19px; margin-top: 0; }
                h3 { font-size: 15px; margin-top: 0; }
                .muted { color: #9ba5ba; font-size: 13px; }
                .cards {
                    display: grid;
                    grid-template-columns: repeat(auto-fit, minmax(170px, 1fr));
                    gap: 15px;
                    margin: 25px 0;
                }
                .card, .panel {
                    background: #1a2030;
                    border: 1px solid #2b344a;
                    border-radius: 13px;
                    padding: 19px;
                }
                .metric { font-size: 24px; font-weight: bold; margin-top: 12px; }
                .green { color: #6cdaa5; }
                .red { color: #ff858b; }
                .blue { color: #9baaff; }
                .orange { color: #ffc477; }
                .purple { color: #c49bff; }
                .date-heading { color: #aeb8cc; font-size: 14px; margin-top: 14px; }
                .warning { background: #493b22; color: #ffd48a; border: 1px solid #80632f; padding: 12px 15px; border-radius: 8px; margin: 14px 0; }
                .chart-panel { margin-bottom: 18px; }
                .chart-layout { display: flex; align-items: center; gap: 34px; flex-wrap: wrap; }
                .donut { width: 220px; height: 220px; border-radius: 50%; display: grid; place-items: center; flex-shrink: 0; }
                .donut-hole { width: 132px; height: 132px; border-radius: 50%; background: #1a2030; display: flex; flex-direction: column; justify-content: center; align-items: center; }
                .donut-hole strong { font-size: 17px; }
                .donut-hole span { color: #9ba5ba; font-size: 11px; margin-top: 5px; }
                .legend { flex: 1; min-width: 220px; }
                .legend-row { display: grid; grid-template-columns: 12px minmax(80px,1fr) auto; gap: 9px; align-items: center; padding: 7px 0; border-bottom: 1px solid #30394d; font-size: 12px; }
                .legend-dot { width: 10px; height: 10px; border-radius: 50%; }
                .summary-cards { grid-template-columns: repeat(3, minmax(150px, 1fr)); margin: 12px 0 0; }
                .withdraw-form { border-top: 1px solid #30394d; margin-top: 14px; padding-top: 8px; }
                .content-grid {
                    display: grid;
                    grid-template-columns: minmax(270px, 0.8fr) minmax(400px, 1.5fr);
                    gap: 18px;
                    align-items: start;
                }
                form { margin: 0; }
                label {
                    display: block;
                    color: #aeb8cc;
                    font-size: 12px;
                    margin: 13px 0 6px;
                }
                input, select, textarea {
                    width: 100%;
                    background: #111725;
                    border: 1px solid #37425b;
                    color: #f1f3f9;
                    border-radius: 7px;
                    padding: 10px;
                    font: inherit;
                    font-size: 13px;
                }
                textarea { min-height: 65px; resize: vertical; }
                button, .button {
                    display: inline-block;
                    border: 0;
                    background: #6678ed;
                    color: white;
                    padding: 10px 14px;
                    border-radius: 7px;
                    cursor: pointer;
                    font-size: 13px;
                    text-decoration: none;
                    margin-top: 13px;
                }
                button:hover, .button:hover { background: #7e8dff; }
                .secondary { background: #34405a; }
                .danger { background: #9c414d; }
                .full { width: 100%; }
                .table-wrap { overflow-x: auto; }
                table {
                    width: 100%;
                    border-collapse: collapse;
                    font-size: 13px;
                    min-width: 600px;
                }
                th, td {
                    padding: 12px 10px;
                    border-bottom: 1px solid #30394d;
                    text-align: left;
                    vertical-align: middle;
                }
                th { color: #9da9c1; font-weight: normal; }
                td { color: #e3e7f0; }
                .small-form { min-width: 100px; }
                .small-form input, .small-form select {
                    padding: 7px;
                    min-width: 90px;
                }
                .small-form button { margin-top: 5px; padding: 7px 10px; }
                .filters {
                    display: flex;
                    gap: 10px;
                    flex-wrap: wrap;
                    align-items: end;
                    margin: 18px 0;
                }
                .filters > div { min-width: 160px; }
                .tabs { display: flex; gap: 8px; margin: 18px 0; }
                .tabs a {
                    color: #aeb8cc;
                    text-decoration: none;
                    background: #20283a;
                    padding: 10px 15px;
                    border-radius: 8px;
                }
                .tabs a.active { background: #6678ed; color: white; }
                .notice {
                    padding: 12px 15px;
                    border-radius: 8px;
                    margin: 15px 0;
                    background: #203b34;
                    color: #8de0b8;
                }
                .error {
                    padding: 12px 15px;
                    border-radius: 8px;
                    margin: 15px 0;
                    background: #492b35;
                    color: #ffabb0;
                }
                .goal {
                    border: 1px solid #30394d;
                    border-radius: 10px;
                    padding: 15px;
                    margin: 12px 0;
                }
                .bar {
                    height: 8px;
                    background: #343e54;
                    border-radius: 10px;
                    overflow: hidden;
                    margin: 10px 0;
                }
                .bar span {
                    display: block;
                    height: 100%;
                    background: #6cdaa5;
                }
                .two-col {
                    display: grid;
                    grid-template-columns: repeat(2, minmax(0, 1fr));
                    gap: 15px;
                }
                .inline-actions { display: flex; gap: 6px; flex-wrap: wrap; }
                .inline-actions button { margin-top: 0; }
                .spacer { height: 18px; }
                @media (max-width: 950px) {
                    .cards { grid-template-columns: repeat(2, minmax(130px, 1fr)); }
                    .content-grid { grid-template-columns: 1fr; }
                }
                @media (max-width: 650px) {
                    .layout { display: block; }
                    .sidebar { width: 100%; padding: 15px; }
                    .brand { margin: 0 0 12px; }
                    .nav { display: flex; gap: 5px; flex-wrap: wrap; }
                    .nav a { padding: 9px 11px; margin: 0; }
                    main { padding: 18px; }
                    .cards { grid-template-columns: repeat(2, minmax(0, 1fr)); }
                    .two-col { grid-template-columns: 1fr; }
                    .summary-cards { grid-template-columns: 1fr; }
                    .donut { width: 180px; height: 180px; }
                }
            </style>
        </head>
        <body>
        """);

        h.append("<div class='layout'>");
        h.append("<aside class='sidebar'>");
        h.append("<div class='brand'>HOSTEL<br><span>EXPENSE MANAGER</span></div>");
        h.append("<nav class='nav'>");
        nav(h, "home", page, "⌂ Home");
        nav(h, "reports", page, "▤ Reports");
        nav(h, "savings", page, "◈ Savings");
        h.append("</nav></aside><main>");

        h.append("<h1>").append(
                page.equals("reports") ? "Reports" :
                page.equals("savings") ? "Savings" : "Dashboard"
        ).append("</h1>");

        h.append("<div class='muted'>Your hostel finances, all in one place.</div>");

        if (message != null && !message.isBlank()) {
            h.append("<div class='notice'>").append(escape(message)).append("</div>");
        }
        if (error != null && !error.isBlank()) {
            h.append("<div class='error'>").append(escape(error)).append("</div>");
        }

        if ("home".equals(page)) {
            renderHome(h, summary, expenses, categories, categoryTotals, lastDeletedId);
        } else if ("reports".equals(page)) {
            renderReports(h, section, from, to, expenses, incomeEntries, incomes, summaryType);
        } else if ("savings".equals(page)) {
            renderSavings(h, summary, goals, contributions);
        } else {
            renderHome(h, summary, expenses, categories, categoryTotals, lastDeletedId);
        }

        h.append("</main></div></body></html>");
        return h.toString();
    }

    private static void nav(
            StringBuilder h, String target, String current, String label
    ) {
        h.append("<a class='")
                .append(target.equals(current) ? "active" : "")
                .append("' href='/?page=").append(target).append("'>")
                .append(label).append("</a>");
    }

    // =========================================================
    // HOME
    // =========================================================

    private static void renderHome(
            StringBuilder h,
            Backend.Summary s,
            List<Backend.Expense> expenses,
            List<String> categories,
            List<Backend.CategoryTotal> categoryTotals,
            Integer lastDeletedId
    ) {
        h.append("<div class='date-heading'>")
                .append(java.time.format.DateTimeFormatter.ofPattern("EEEE, dd MMMM yyyy", Locale.ENGLISH).format(LocalDate.now()))
                .append("</div>");
        h.append("<div class='cards'>");
        metric(h, "This month's income", s.currentMonthIncome(), "green");
        metric(h, "This month's expenditure", s.currentMonthExpenses(), "red");
        metric(h, "Reserved savings", s.totalReserved(), "orange");
        metric(h, "Amount left to spend", s.amountLeftToSpend(), "blue");
        metric(h, "Budget limit", s.budget(), "purple");
        h.append("</div>");
        if (s.currentMonthExpenses().compareTo(s.budget()) > 0) {
            h.append("<div class='warning'>Monthly budget exceeded. Spending is still allowed while your available balance is sufficient.</div>");
        }
        renderCategoryChart(h, categoryTotals);

        h.append("<div class='content-grid'>");

        h.append("<section class='panel'><h2>Add an expense</h2>");
        h.append("<form method='POST' action='/'>");
        hidden(h, "action", "addExpense");
        hidden(h, "returnPage", "home");

        field(h, "Expense title", "title", "e.g. Groceries", "text", true);
        field(h, "Amount (AED)", "amount", "0.00", "number", true);

        h.append("<label>Category</label><select name='category' required>");
        for (String category : categories) {
            option(h, category, category);
        }
        h.append("</select>");

        field(h, "Date", "date", LocalDate.now().toString(), "date", true);
        field(h, "Payment method", "paymentMethod", "Cash / Card / Transfer", "text", false);
        h.append("<label>Note</label><textarea name='note' placeholder='Optional details'></textarea>");
        h.append("<button class='full' type='submit'>Add expense</button>");
        h.append("</form>");

        h.append("<div class='spacer'></div><h3>Manage budget limit</h3>");
        h.append("<form method='POST' action='/'>");
        hidden(h, "action", "updateBudget");
        hidden(h, "returnPage", "home");
        h.append("<label>Budget limit (AED)</label>");
        h.append("<input type='number' step='0.01' min='0.01' name='budget' value='")
                .append(s.budget()).append("' required>");
        h.append("<button class='secondary' type='submit'>Update budget</button>");
        h.append("</form>");

        h.append("<div class='spacer'></div><h3>Add a category</h3>");
        h.append("<form method='POST' action='/'>");
        hidden(h, "action", "addCategory");
        hidden(h, "returnPage", "home");
        h.append("<label>New category name</label>");
        h.append("<input name='categoryName' maxlength='100' required placeholder='e.g. Laundry'>");
        h.append("<button class='secondary' type='submit'>Save category</button>");
        h.append("</form></section>");

        h.append("<section class='panel'><h2>Recent expenses</h2>");
        h.append("<div class='muted'>Showing this month’s expenses. Older records remain available in Reports.</div>");
        expenseTable(h, expenses, true);
        h.append("</section></div>");
    }

    private static void renderCategoryChart(StringBuilder h, List<Backend.CategoryTotal> totals) {
        h.append("<section class='panel chart-panel'><h2>Spending by category · This month</h2>");
        BigDecimal grandTotal = BigDecimal.ZERO;
        for (Backend.CategoryTotal item : totals) grandTotal = grandTotal.add(item.amount());
        if (totals.isEmpty() || grandTotal.compareTo(BigDecimal.ZERO) <= 0) {
            h.append("<div class='muted'>No expenses recorded this month yet.</div>");
        } else {
            StringBuilder gradient = new StringBuilder("conic-gradient(");
            BigDecimal cumulative = BigDecimal.ZERO;
            for (int i = 0; i < totals.size(); i++) {
                Backend.CategoryTotal item = totals.get(i);
                BigDecimal start = cumulative.multiply(BigDecimal.valueOf(100)).divide(grandTotal, 4, java.math.RoundingMode.HALF_UP);
                cumulative = cumulative.add(item.amount());
                BigDecimal end = cumulative.multiply(BigDecimal.valueOf(100)).divide(grandTotal, 4, java.math.RoundingMode.HALF_UP);
                if (i > 0) gradient.append(", ");
                gradient.append(categoryColor(item.category())).append(" ").append(start).append("% ").append(end).append("%");
            }
            gradient.append(")");
            h.append("<div class='chart-layout'><div class='donut' style='background:")
                    .append(gradient).append("'><div class='donut-hole'><strong>AED ")
                    .append(grandTotal.setScale(2, java.math.RoundingMode.HALF_UP))
                    .append("</strong><span>Total spent</span></div></div><div class='legend'>");
            for (Backend.CategoryTotal item : totals) {
                BigDecimal percent = item.amount().multiply(BigDecimal.valueOf(100))
                        .divide(grandTotal, 1, java.math.RoundingMode.HALF_UP);
                h.append("<div class='legend-row'><span class='legend-dot' style='background:")
                        .append(categoryColor(item.category())).append("'></span><span>")
                        .append(escape(item.category())).append("</span><strong>AED ")
                        .append(item.amount().setScale(2, java.math.RoundingMode.HALF_UP))
                        .append(" · ").append(percent).append("%</strong></div>");
            }
            h.append("</div></div>");
        }
        h.append("</section><div class='spacer'></div>");
    }

    private static String categoryColor(String category) {
        String[] palette = {"#6cdaa5", "#8d9cff", "#ffc477", "#ff858b", "#55c2d6",
                "#c49bff", "#e6d36f", "#f29fca", "#78a9ff", "#a6d189", "#e08c65", "#7bdff2"};
        return palette[Math.floorMod(category == null ? 0 : category.trim().toLowerCase(Locale.ROOT).hashCode(), palette.length)];
    }

    // =========================================================
    // REPORTS
    // =========================================================

    private static void renderReports(
            StringBuilder h,
            String section,
            LocalDate from,
            LocalDate to,
            List<Backend.Expense> expenses,
            List<Backend.IncomeEntry> incomeEntries,
            List<Backend.Income> incomes,
            String summaryType
    ) {
        h.append("<div class='tabs'>");
        tab(h, "expenses", section, "Expense records");
        tab(h, "income", section, "Income records");
        h.append("</div>");

        h.append("<section class='panel'><h2>Generate a period summary</h2>");
        h.append("<form method='GET' action='/' class='filters'>");
        hidden(h, "page", "reports");
        hidden(h, "section", section);
        h.append("<div><label>Summary type</label><select name='summaryType' id='summaryType' onchange='toggleSummaryFields()'>");
        h.append("<option value='monthly' ").append("monthly".equals(summaryType) ? "selected" : "").append(">Monthly</option>");
        h.append("<option value='annual' ").append("annual".equals(summaryType) ? "selected" : "").append(">Annual</option></select></div>");
        h.append("<div id='monthField'><label>Month</label><select name='month'>");
        for (int m = 1; m <= 12; m++) {
            String monthName = java.time.Month.of(m).getDisplayName(java.time.format.TextStyle.FULL, Locale.ENGLISH);
            h.append("<option value='").append(m).append("' ").append(from.getMonthValue() == m ? "selected" : "").append(">").append(monthName).append("</option>");
        }
        h.append("</select></div>");
        h.append("<div><label>Year</label><input type='number' name='year' min='1900' max='2200' value='").append(from.getYear()).append("' required></div>");
        h.append("<button type='submit'>Generate summary</button></form>");
        h.append("<script>function toggleSummaryFields(){document.getElementById('monthField').style.display=document.getElementById('summaryType').value==='annual'?'none':'block';}toggleSummaryFields();</script>");
        h.append("</section><div class='spacer'></div>");

        if (summaryType != null && !summaryType.isBlank()) {
            BigDecimal periodIncome = BigDecimal.ZERO;
            for (Backend.IncomeEntry item : incomeEntries) periodIncome = periodIncome.add(item.amount());
            BigDecimal periodExpenses = BigDecimal.ZERO;
            for (Backend.Expense item : expenses) periodExpenses = periodExpenses.add(item.amount());
            String periodLabel = "monthly".equals(summaryType)
                    ? from.getMonth().getDisplayName(java.time.format.TextStyle.FULL, Locale.ENGLISH) + " " + from.getYear()
                    : "Year " + from.getYear();
            h.append("<section class='panel'><h2>").append(escape(periodLabel)).append(" summary</h2><div class='cards summary-cards'>");
            metric(h, "Income received", periodIncome, "green");
            metric(h, "Total expenditure", periodExpenses, "red");
            metric(h, "Net for period", periodIncome.subtract(periodExpenses), periodIncome.compareTo(periodExpenses) >= 0 ? "blue" : "red");
            h.append("</div></section><div class='spacer'></div>");
        }

        h.append("<form method='GET' action='/' class='filters'>");
        hidden(h, "page", "reports");
        hidden(h, "section", section);
        h.append("<div><label>From date</label><input type='date' name='from' value='")
                .append(from).append("'></div>");
        h.append("<div><label>To date</label><input type='date' name='to' value='")
                .append(to).append("'></div>");
        h.append("<button type='submit'>Apply date range</button>");
        h.append("</form>");

        if ("income".equals(section)) {
            h.append("<section class='panel'><h2>Income records</h2>");
            h.append("<div class='muted'>Recurring payments appear only on dates that have arrived.</div>");
            h.append("<div class='table-wrap'><table><tr><th>Date</th><th>Income</th><th>Source</th><th>Type</th><th>Amount</th></tr>");

            for (Backend.IncomeEntry income : incomeEntries) {
                h.append("<tr><td>").append(date(income.date()))
                        .append("</td><td>").append(escape(income.title()))
                        .append("</td><td>").append(escape(income.source()))
                        .append("</td><td>").append(escape(income.recurrence()))
                        .append("</td><td class='green'>+ AED ")
                        .append(income.amount()).append("</td></tr>");
            }

            if (incomeEntries.isEmpty()) {
                h.append("<tr><td colspan='5' class='muted'>No income in this date range.</td></tr>");
            }
            h.append("</table></div></section>");

            h.append("<div class='spacer'></div>");
            renderIncomeForm(h);
            renderIncomeRules(h, incomes);

        } else {
            h.append("<section class='panel'><h2>Expense records</h2>");
            expenseTable(h, expenses, true);
            h.append("</section>");
        }
    }

    private static void renderIncomeForm(StringBuilder h) {
        h.append("<div class='spacer'></div><section class='panel'>");
        h.append("<h2>Add income</h2>");
        h.append("<form method='POST' action='/'>");
        hidden(h, "action", "addIncome");
        hidden(h, "returnPage", "reports");

        field(h, "Income name", "title", "e.g. Allowance", "text", true);
        field(h, "Amount (AED)", "amount", "0.00", "number", true);
        field(h, "Source", "source", "e.g. Scholarship / Family", "text", false);
        field(h, "First payment date", "date", LocalDate.now().toString(), "date", true);

        h.append("<label>Recurrence</label><select name='recurrence'>");
        option(h, "NONE", "One-time income");
        option(h, "MONTHLY", "Monthly");
        option(h, "ANNUALLY", "Annually");
        h.append("</select>");

        h.append("<div class='muted'>Monthly and annual income is added to your balance only when each scheduled date arrives.</div>");
        h.append("<button type='submit'>Add income</button>");
        h.append("</form></section>");
    }

    private static void renderIncomeRules(
            StringBuilder h, List<Backend.Income> incomes
    ) {
        h.append("<div class='spacer'></div><section class='panel'>");
        h.append("<h2>Saved income schedules</h2>");
        h.append("<div class='table-wrap'><table><tr><th>Name</th><th>Amount</th><th>Source</th><th>Frequency</th><th>Starting date</th></tr>");

        for (Backend.Income income : incomes) {
            String frequency = switch (income.recurrence()) {
                case "MONTHLY" -> "Monthly";
                case "ANNUALLY" -> "Annually";
                default -> "One-time";
            };

            h.append("<tr><td>").append(escape(income.title()))
                    .append("</td><td>AED ").append(income.amount())
                    .append("</td><td>").append(escape(income.source()))
                    .append("</td><td>").append(frequency)
                    .append("</td><td>").append(date(income.startDate()))
                    .append("</td></tr>");
        }

        if (incomes.isEmpty()) {
            h.append("<tr><td colspan='5' class='muted'>No income schedules added.</td></tr>");
        }
        h.append("</table></div></section>");
    }

    // =========================================================
    // SAVINGS
    // =========================================================

    private static void renderSavings(
            StringBuilder h,
            Backend.Summary summary,
            List<Backend.Goal> goals,
            List<Backend.Contribution> contributions
    ) {
        h.append("<div class='cards'>");
        metric(h, "Available balance before savings", summary.availableBalance(), "green");
        metric(h, "Currently reserved", summary.totalReserved(), "orange");
        metric(h, "Left to spend", summary.amountLeftToSpend(), "blue");
        h.append("</div>");

        h.append("<div class='content-grid'>");
        h.append("<section class='panel'><h2>Create or update a savings goal</h2>");
        h.append("<form method='POST' action='/'>");
        hidden(h, "action", "saveGoal");
        hidden(h, "returnPage", "savings");

        h.append("<label>Category</label><input name='category' required placeholder='e.g. Travel'>");
        field(h, "Savings target (AED)", "target", "0.00", "number", true);
        field(h, "Amount to reserve now (AED)", "reserved", "0.00", "number", true);
        h.append("<div class='muted'>The reserved amount is deducted from your available spending balance. Updating a goal does not reset its history.</div>");
        h.append("<button type='submit'>Save goal</button>");
        h.append("</form></section>");

        h.append("<section class='panel'><h2>Your savings goals</h2>");

        for (Backend.Goal goal : goals) {
            double percentage = 0;
            if (goal.target().compareTo(BigDecimal.ZERO) > 0) {
                percentage = goal.reserved().multiply(BigDecimal.valueOf(100))
                        .divide(goal.target(), 2, java.math.RoundingMode.HALF_UP)
                        .doubleValue();
            }
            percentage = Math.max(0, Math.min(100, percentage));

            h.append("<div class='goal'><strong>")
                    .append(escape(goal.category())).append("</strong>");
            h.append("<div class='muted'>Target: AED ").append(goal.target())
                    .append(" · Reserved: AED ").append(goal.reserved())
                    .append("</div>");
            h.append("<div class='bar'><span style='width:")
                    .append(percentage).append("%'></span></div>");
            h.append("<div class='muted'>")
                    .append(String.format(Locale.US, "%.1f", percentage))
                    .append("% of target reserved</div>");

            h.append("<form method='POST' action='/'>");
            hidden(h, "action", "addContribution");
            hidden(h, "returnPage", "savings");
            hidden(h, "goalId", String.valueOf(goal.id()));
            h.append("<div class='two-col'>");
            h.append("<div><label>Contribution amount (AED)</label>")
                    .append("<input type='number' step='0.01' min='0.01' name='amount' required></div>");
            h.append("<div><label>Date saved</label>")
                    .append("<input type='date' name='date' value='")
                    .append(LocalDate.now()).append("' required></div>");
            h.append("</div>");
            h.append("<label>Note</label><input name='note' placeholder='Optional note'>");
            h.append("<button class='secondary' type='submit'>Record contribution</button>");
            h.append("</form>");
            h.append("<form method='POST' action='/' class='withdraw-form'>");
            hidden(h, "action", "withdrawSavings");
            hidden(h, "returnPage", "savings");
            hidden(h, "goalId", String.valueOf(goal.id()));
            h.append("<div class='two-col'><div><label>Withdraw from savings (AED)</label><input type='number' step='0.01' min='0.01' max='").append(goal.reserved()).append("' name='amount' required></div>");
            h.append("<div><label>Withdrawal date</label><input type='date' name='date' value='").append(LocalDate.now()).append("' required></div></div>");
            h.append("<label>Note</label><input name='note' placeholder='Optional reason'>");
            h.append("<button class='danger' type='submit'>Withdraw savings</button></form></div>");
        }

        if (goals.isEmpty()) {
            h.append("<p class='muted'>No savings goals yet. Add one to get started.</p>");
        }

        h.append("</section></div>");

        h.append("<div class='spacer'></div><section class='panel'>");
        h.append("<h2>Savings contribution history</h2>");
        h.append("<div class='muted'>Records remain saved permanently and can be reviewed by month or year.</div>");
        h.append("<div class='table-wrap'><table><tr><th>Date</th><th>Category</th><th>Note</th><th>Amount</th></tr>");

        for (Backend.Contribution c : contributions) {
            h.append("<tr><td>").append(date(c.date()))
                    .append("</td><td>").append(escape(c.category()))
                    .append("</td><td>").append(escape(c.note()))
                    .append("</td><td class='").append(c.amount().signum() < 0 ? "orange" : "green").append("'>")
                    .append(c.amount().signum() < 0 ? "- AED " : "+ AED ")
                    .append(c.amount().abs()).append("</td></tr>");
        }

        if (contributions.isEmpty()) {
            h.append("<tr><td colspan='4' class='muted'>No contributions recorded yet.</td></tr>");
        }
        h.append("</table></div></section>");
    }

    // =========================================================
    // EXPENSE TABLE AND EDITING
    // =========================================================

    private static void expenseTable(
            StringBuilder h, List<Backend.Expense> expenses, boolean editable
    ) {
        h.append("<div class='table-wrap'><table>");
        h.append("<tr><th>Date</th><th>Expense</th><th>Category</th><th>Amount</th><th>Note / Edit</th></tr>");

        for (Backend.Expense e : expenses) {
            h.append("<tr><td>").append(date(e.date())).append("</td>");
            h.append("<td>").append(escape(e.title())).append("</td>");
            h.append("<td>").append(escape(e.category())).append("</td>");
            h.append("<td class='red'>AED ").append(e.amount()).append("</td>");

            if (editable) {
                h.append("<td><details><summary>Edit record</summary>");
                h.append("<form class='small-form' method='POST' action='/'>");
                hidden(h, "action", "updateExpense");
                hidden(h, "returnPage", "home");
                hidden(h, "id", String.valueOf(e.id()));

                h.append("<label>Title</label><input name='title' value='")
                        .append(attr(e.title())).append("' required>");
                h.append("<label>Amount</label><input type='number' step='0.01' min='0.01' name='amount' value='")
                        .append(e.amount()).append("' required>");
                h.append("<label>Category</label><input name='category' value='")
                        .append(attr(e.category())).append("' required>");
                h.append("<label>Date</label><input type='date' name='date' value='")
                        .append(e.date()).append("' required>");
                h.append("<label>Payment method</label><input name='paymentMethod' value='")
                        .append(attr(e.paymentMethod())).append("'>");
                h.append("<label>Note</label><textarea name='note'>")
                        .append(escape(e.note())).append("</textarea>");
                h.append("<button type='submit'>Save changes</button>");
                h.append("</form>");

                h.append("<form method='POST' action='/' onsubmit='return true'>");
                hidden(h, "action", "deleteExpense");
                hidden(h, "returnPage", "home");
                hidden(h, "id", String.valueOf(e.id()));
                h.append("<button class='danger' type='submit'>Delete expense</button>");
                h.append("</form></details></td>");
            } else {
                h.append("<td>").append(escape(e.note())).append("</td>");
            }
            h.append("</tr>");
        }

        if (expenses.isEmpty()) {
            h.append("<tr><td colspan='5' class='muted'>No expenses found.</td></tr>");
        }

        h.append("</table></div>");
    }

    // =========================================================
    // HTML HELPERS
    // =========================================================

    private static void metric(
            StringBuilder h, String label, BigDecimal value, String color
    ) {
        h.append("<div class='card'><div class='muted'>")
                .append(label).append("</div><div class='metric ")
                .append(color).append("'>AED ")
                .append(value == null ? "0.00" : value)
                .append("</div></div>");
    }

    private static void tab(
            StringBuilder h, String target, String current, String label
    ) {
        h.append("<a class='")
                .append(target.equals(current) ? "active" : "")
                .append("' href='/?page=reports&section=")
                .append(target).append("'>")
                .append(label).append("</a>");
    }

    private static void field(
            StringBuilder h,
            String label,
            String name,
            String placeholder,
            String type,
            boolean required
    ) {
        h.append("<label>").append(label).append("</label>");
        h.append("<input type='").append(type)
                .append("' name='").append(name)
                .append("' placeholder='").append(attr(placeholder))
                .append("' ");
        if ("number".equals(type)) h.append("step='0.01' min='0.01' ");
        if (required) h.append("required ");
        h.append(">");
    }

    private static void hidden(StringBuilder h, String name, String value) {
        h.append("<input type='hidden' name='")
                .append(attr(name)).append("' value='")
                .append(attr(value)).append("'>");
    }

    private static void option(
            StringBuilder h, String value, String label
    ) {
        h.append("<option value='").append(attr(value)).append("'>")
                .append(escape(label)).append("</option>");
    }

    private static String date(LocalDate date) {
        return date == null ? "" : DATE.format(date);
    }

    public static String escape(String value) {
        if (value == null) return "";
        return value.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }

    private static String attr(String value) {
        return escape(value);
    }
}
