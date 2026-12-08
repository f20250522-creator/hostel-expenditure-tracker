import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Vector;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.JTextField;


public class ExpensePanel extends JPanel implements DataObserver {

    private final ExpenseManager manager;

    private final JTextField idField = new JTextField(5);
    private final JTextField titleField = new JTextField(15);
    private final JTextField amountField = new JTextField(15);
    private final JComboBox<String> categoryBox = new JComboBox<String>();
    private final JTextField dateField = new JTextField(15);
    private final JTextField paymentField = new JTextField(15);
    private final JTextField noteField = new JTextField(15);

    private final JButton loadButton = new JButton("Load for editing");
    private final JButton addButton = new JButton("Add expense");
    private final JButton updateButton = new JButton("Save changes");
    private final JButton deleteButton = new JButton("Delete");
    private final JButton clearButton = new JButton("Clear form");

    private final String[] sortOptions = {"Date (newest first)", "Amount (highest first)", "Category (A-Z)"};
    private final JComboBox<String> sortBox = new JComboBox<String>(sortOptions);
    private final JTextArea listArea = AppUtils.createOutputArea();
    private final JLabel totalLabel = new JLabel(" ");

    public ExpensePanel(ExpenseManager manager) {
        this.manager = manager;
        setLayout(new BorderLayout(10, 10));
        setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        // ---------- left: the form ----------
        JPanel form = new JPanel(new GridLayout(0, 2, 6, 6));
        form.add(new JLabel("Expense title"));
        form.add(titleField);
        form.add(new JLabel("Amount (AED)"));
        form.add(amountField);
        form.add(new JLabel("Category"));
        form.add(categoryBox);
        form.add(new JLabel("Date (YYYY-MM-DD)"));
        form.add(dateField);
        form.add(new JLabel("Payment method"));
        form.add(paymentField);
        form.add(new JLabel("Note"));
        form.add(noteField);

        JPanel buttons = new JPanel(new GridLayout(2, 2, 6, 6));
        buttons.add(addButton);
        buttons.add(updateButton);
        buttons.add(deleteButton);
        buttons.add(clearButton);

        JPanel editRow = new JPanel(new FlowLayout(FlowLayout.LEFT));
        editRow.add(new JLabel("Expense # to edit:"));
        editRow.add(idField);
        editRow.add(loadButton);

        JPanel left = new JPanel(new BorderLayout(6, 10));
        left.setBorder(BorderFactory.createTitledBorder("Add or edit an expense"));
        left.add(editRow, BorderLayout.NORTH);
        left.add(form, BorderLayout.CENTER);
        left.add(buttons, BorderLayout.SOUTH);

        JPanel leftHolder = new JPanel(new BorderLayout());
        leftHolder.add(left, BorderLayout.NORTH);
        add(leftHolder, BorderLayout.WEST);

        // ---------- right: list of this month's expenses ----------
        JPanel sortRow = new JPanel(new FlowLayout(FlowLayout.LEFT));
        sortRow.add(new JLabel("Sort by:"));
        sortRow.add(sortBox);
        sortRow.add(totalLabel);

        JPanel right = new JPanel(new BorderLayout());
        right.add(sortRow, BorderLayout.NORTH);
        right.add(AppUtils.scroll(listArea, "This month's expenses (older ones are in Reports)"),
                BorderLayout.CENTER);
        add(right, BorderLayout.CENTER);

        // ---------- events: one inner-class object listens to every button ----------
        ButtonHandler handler = new ButtonHandler();
        addButton.addActionListener(handler);
        updateButton.addActionListener(handler);
        deleteButton.addActionListener(handler);
        clearButton.addActionListener(handler);
        loadButton.addActionListener(handler);
        sortBox.addActionListener(handler);

        clearForm();
        refresh();
    }

    // =========================================================
    // INNER CLASS: handles all the buttons on this screen
    // =========================================================

    private class ButtonHandler implements ActionListener {
        @Override
        public void actionPerformed(ActionEvent e) {
            Object source = e.getSource();
            if (source == addButton) {
                addExpense();
            } else if (source == updateButton) {
                updateExpense();
            } else if (source == deleteButton) {
                deleteExpense();
            } else if (source == loadButton) {
                loadExpense();
            } else if (source == clearButton) {
                clearForm();
            } else if (source == sortBox) {
                refresh();
            }
        }
    }

    // =========================================================
    // ACTIONS
    // =========================================================

    /** Reads the form and builds an Expense object (throws if something is wrong). */
    private Expense readForm(int id) throws InvalidInputException {
        double amount = AppUtils.readAmount(amountField.getText(), "Amount", false);
        SimpleDate date = SimpleDate.parse(dateField.getText());
        String category = (String) categoryBox.getSelectedItem();
        return new Expense(id, titleField.getText(), amount, category, date,
                paymentField.getText(), noteField.getText());
    }

    private void addExpense() {
        try {
            Expense expense = readForm(0);
            manager.addExpense(expense);
            String message = "Expense saved.";
            if (manager.isBudgetExceeded(expense.getDate())) {
                message += "\nNote: the monthly budget limit has been exceeded.";
            }
            clearForm();
            AppUtils.showMessage(this, message);
        } catch (InsufficientBalanceException ex) {
            AppUtils.showError(this, ex);
        } catch (InvalidInputException ex) {
            AppUtils.showError(this, ex);
        } catch (Exception ex) {          // e.g. SQLException
            AppUtils.showError(this, "Database error: " + ex.getMessage());
        }
    }

    private void loadExpense() {
        try {
            int id = AppUtils.readInt(idField.getText(), "Expense number");
            Expense e = manager.getExpenseById(id);
            if (e == null) {
                throw new InvalidInputException("Expense #" + id + " was not found.");
            }
            titleField.setText(e.getTitle());
            amountField.setText(String.format("%.2f", e.getAmount()));
            categoryBox.setSelectedItem(e.getCategory());
            dateField.setText(e.getDate().toString());
            paymentField.setText(e.getPaymentMethod());
            noteField.setText(e.getNote());
        } catch (Exception ex) {
            AppUtils.showError(this, ex);
        }
    }

    private void updateExpense() {
        try {
            int id = AppUtils.readInt(idField.getText(), "Expense number");
            manager.updateExpense(readForm(id));
            clearForm();
            AppUtils.showMessage(this, "Expense #" + id + " updated.");
        } catch (Exception ex) {
            AppUtils.showError(this, ex);
        }
    }

    private void deleteExpense() {
        try {
            int id = AppUtils.readInt(idField.getText(), "Expense number");
            int answer = JOptionPane.showConfirmDialog(this,
                    "Delete expense #" + id + "? This cannot be undone.",
                    "Confirm delete", JOptionPane.YES_NO_OPTION);
            if (answer == JOptionPane.YES_OPTION) {
                manager.deleteExpense(id);
                clearForm();
                AppUtils.showMessage(this, "Expense #" + id + " deleted.");
            }
        } catch (Exception ex) {
            AppUtils.showError(this, ex);
        }
    }

    private void clearForm() {
        idField.setText("");
        titleField.setText("");
        amountField.setText("");
        dateField.setText(SimpleDate.today().toString());
        paymentField.setText("");
        noteField.setText("");
    }

    // =========================================================
    // OBSERVER + REFRESH
    // =========================================================

    @Override
    public void dataChanged() {
        refresh();
    }

    public void refresh() {
        try {
            // reload categories (keep the current choice selected)
            Object selected = categoryBox.getSelectedItem();
            Vector<String> categories = manager.getCategories();
            categoryBox.removeAllItems();
            for (String c : categories) {
                categoryBox.addItem(c);
            }
            if (selected != null) {
                categoryBox.setSelectedItem(selected);
            }

            SimpleDate today = SimpleDate.today();
            ArrayList<Expense> expenses = manager.getExpenses(today.firstDayOfMonth(), today.lastDayOfMonth());

            // sorting: Comparable (natural order) or one of our Comparators
            int choice = sortBox.getSelectedIndex();
            if (choice == 1) {
                Collections.sort(expenses, new AmountComparator());
            } else if (choice == 2) {
                Collections.sort(expenses, new CategoryComparator());
            } else {
                Collections.sort(expenses);
            }

            StringBuffer sb = new StringBuffer();
            sb.append(String.format("%-5s %-12s  %-22s  %14s  %-12s  %s%n",
                    "#", "Date", "Expense", "Amount", "Category", "Note"));
            for (Expense e : expenses) {
                sb.append(e).append("\n");          // calls Expense.toString()
            }
            if (expenses.isEmpty()) {
                sb.append("No expenses this month yet.");
            }
            listArea.setText(sb.toString());
            listArea.setCaretPosition(0);
            totalLabel.setText("   Total: " + AppUtils.money(ExpenseManager.total(expenses)));
        } catch (Exception ex) {
            listArea.setText("Could not load expenses: " + ex.getMessage());
        }
    }
}
