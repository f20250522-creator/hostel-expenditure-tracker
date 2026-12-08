import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.util.ArrayList;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.JTextField;


public class DashboardPanel extends JPanel implements DataObserver {

    private final ExpenseManager manager;

    private final JLabel dateLabel = new JLabel();
    private final JLabel incomeLabel = new JLabel();
    private final JLabel spentLabel = new JLabel();
    private final JLabel reservedLabel = new JLabel();
    private final JLabel leftLabel = new JLabel();
    private final JLabel budgetLabel = new JLabel();
    private final JLabel warningLabel = new JLabel(" ");
    private final JTextArea chartArea = AppUtils.createOutputArea();
    private final JTextField budgetField = new JTextField(10);
    private final JTextField categoryField = new JTextField(12);

    public DashboardPanel(ExpenseManager manager) {
        this.manager = manager;
        setLayout(new BorderLayout(10, 10));
        setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        // ---------- top: date, five cards, warning ----------
        JPanel cards = new JPanel(new GridLayout(1, 5, 10, 10));
        cards.add(AppUtils.createCard("This month's income", incomeLabel, AppUtils.GREEN));
        cards.add(AppUtils.createCard("This month's spending", spentLabel, AppUtils.RED));
        cards.add(AppUtils.createCard("Reserved savings", reservedLabel, AppUtils.ORANGE));
        cards.add(AppUtils.createCard("Amount left to spend", leftLabel, AppUtils.BLUE));
        cards.add(AppUtils.createCard("Monthly budget limit", budgetLabel, AppUtils.PURPLE));

        warningLabel.setForeground(AppUtils.RED);

        JPanel top = new JPanel(new BorderLayout(5, 5));
        top.add(dateLabel, BorderLayout.NORTH);
        top.add(cards, BorderLayout.CENTER);
        top.add(warningLabel, BorderLayout.SOUTH);
        add(top, BorderLayout.NORTH);

        // ---------- centre: spending by category ----------
        add(AppUtils.scroll(chartArea, "Spending by category - this month"), BorderLayout.CENTER);

        // ---------- bottom: budget + category forms ----------
        JButton budgetButton = new JButton("Update budget");
        JButton categoryButton = new JButton("Add category");

        JPanel forms = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        forms.add(new JLabel("Budget limit (AED):"));
        forms.add(budgetField);
        forms.add(budgetButton);
        forms.add(new JLabel("     New category:"));
        forms.add(categoryField);
        forms.add(categoryButton);
        add(forms, BorderLayout.SOUTH);

        // Event handling with ANONYMOUS INNER CLASSES (Observer pattern:
        // the button is the subject, the ActionListener is the observer)
        budgetButton.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                updateBudget();
            }
        });

        categoryButton.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                addCategory();
            }
        });

        refresh();
    }

    private void updateBudget() {
        try {
            double limit = AppUtils.readAmount(budgetField.getText(), "Budget limit", false);
            manager.setBudgetLimit(limit);
            AppUtils.showMessage(this, "Budget limit updated.");
        } catch (Exception ex) {   // InvalidInputException or SQLException
            AppUtils.showError(this, ex);
        }
    }

    private void addCategory() {
        try {
            manager.addCategory(categoryField.getText());
            categoryField.setText("");
            AppUtils.showMessage(this, "Category saved.");
        } catch (Exception ex) {
            AppUtils.showError(this, ex);
        }
    }

    @Override
    public void dataChanged() {
        refresh();
    }

    /** Reads fresh numbers from the database and shows them. */
    public void refresh() {
        SimpleDate today = SimpleDate.today();
        try {
            double monthSpent = manager.getMonthlyExpenseTotal(today);
            double budget = manager.getBudgetLimit();

            dateLabel.setText("Today: " + today.toDisplayString());
            incomeLabel.setText(AppUtils.money(manager.getMonthIncome(today)));
            spentLabel.setText(AppUtils.money(monthSpent));
            reservedLabel.setText(AppUtils.money(manager.getTotalReserved()));
            leftLabel.setText(AppUtils.money(manager.getAmountLeftToSpend()));
            budgetLabel.setText(AppUtils.money(budget));
            budgetField.setText(String.format("%.2f", budget));

            if (monthSpent > budget) {
                warningLabel.setText("Monthly budget exceeded. Spending is still allowed while "
                        + "your available balance is enough.");
            } else {
                warningLabel.setText(" ");
            }

            chartArea.setText(buildCategoryChart(manager.getCategoryTotals(today)));
        } catch (Exception ex) {
            chartArea.setText("Could not load data: " + ex.getMessage());
        }
    }

    /** Builds a text "bar chart" of spending per category. */
    private String buildCategoryChart(ArrayList<ExpenseManager.CategoryTotal> totals) {
        double grandTotal = 0;
        for (ExpenseManager.CategoryTotal t : totals) {
            grandTotal += t.getTotal();
        }
        if (totals.isEmpty() || grandTotal <= 0) {
            return "No expenses recorded this month yet.";
        }

        StringBuffer sb = new StringBuffer();
        for (ExpenseManager.CategoryTotal t : totals) {
            double percent = t.getTotal() * 100 / grandTotal;
            sb.append(String.format("%-14s %-30s %6.1f%%   %s%n",
                    t.getCategory(), AppUtils.bar(percent, 30), percent, AppUtils.money(t.getTotal())));
        }
        sb.append(String.format("%nTotal spent this month: %s", AppUtils.money(grandTotal)));
        return sb.toString();
    }
}
