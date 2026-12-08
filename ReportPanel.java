import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.ItemEvent;
import java.awt.event.ItemListener;
import java.io.FileWriter;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JTextArea;
import javax.swing.JTextField;


public class ReportPanel extends JPanel implements DataObserver {

    private final ExpenseManager manager;

    private final JRadioButton monthlyButton = new JRadioButton("Monthly", true);
    private final JRadioButton annualButton = new JRadioButton("Annual");
    private final JRadioButton rangeButton = new JRadioButton("Custom dates");

    private final JComboBox<String> monthBox = new JComboBox<String>();
    private final JTextField yearField = new JTextField(5);
    private final JTextField fromField = new JTextField(9);
    private final JTextField toField = new JTextField(9);

    private final JTextArea reportArea = AppUtils.createOutputArea();
    private final JTextField fileField = new JTextField(18);

    public ReportPanel(ExpenseManager manager) {
        this.manager = manager;
        setLayout(new BorderLayout(10, 10));
        setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        for (int m = 1; m <= 12; m++) {
            monthBox.addItem(SimpleDate.monthName(m));
        }
        SimpleDate today = SimpleDate.today();
        monthBox.setSelectedIndex(today.getMonth() - 1);
        yearField.setText(String.valueOf(today.getYear()));
        fromField.setText(today.firstDayOfMonth().toString());
        toField.setText(today.toString());

        ButtonGroup group = new ButtonGroup();
        group.add(monthlyButton);
        group.add(annualButton);
        group.add(rangeButton);

        JButton generateButton = new JButton("Generate report");
        JButton saveButton = new JButton("Save report to file");

        JPanel row1 = new JPanel(new FlowLayout(FlowLayout.LEFT));
        row1.add(new JLabel("Report type:"));
        row1.add(monthlyButton);
        row1.add(annualButton);
        row1.add(rangeButton);

        JPanel row2 = new JPanel(new FlowLayout(FlowLayout.LEFT));
        row2.add(new JLabel("Month:"));
        row2.add(monthBox);
        row2.add(new JLabel("Year:"));
        row2.add(yearField);
        row2.add(new JLabel("   From:"));
        row2.add(fromField);
        row2.add(new JLabel("To:"));
        row2.add(toField);
        row2.add(generateButton);

        JPanel controls = new JPanel(new GridLayout(2, 1));
        controls.setBorder(BorderFactory.createTitledBorder("Choose a period"));
        controls.add(row1);
        controls.add(row2);
        add(controls, BorderLayout.NORTH);

        add(AppUtils.scroll(reportArea, "Report"), BorderLayout.CENTER);

        JPanel saveRow = new JPanel(new FlowLayout(FlowLayout.LEFT));
        saveRow.add(new JLabel("File name:"));
        saveRow.add(fileField);
        saveRow.add(saveButton);
        add(saveRow, BorderLayout.SOUTH);

        ItemListener typeListener = new ItemListener() {
            @Override
            public void itemStateChanged(ItemEvent e) {
                updateEnabledFields();
            }
        };
        monthlyButton.addItemListener(typeListener);
        annualButton.addItemListener(typeListener);
        rangeButton.addItemListener(typeListener);

        generateButton.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                generateReport();
            }
        });

        saveButton.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                saveReport();
            }
        });

        updateEnabledFields();
        generateReport();
    }

    private void updateEnabledFields() {
        monthBox.setEnabled(monthlyButton.isSelected());
        yearField.setEnabled(!rangeButton.isSelected());
        fromField.setEnabled(rangeButton.isSelected());
        toField.setEnabled(rangeButton.isSelected());
    }

    private void generateReport() {
        try {
            SimpleDate from;
            SimpleDate to;
            String title;

            if (rangeButton.isSelected()) {
                from = SimpleDate.parse(fromField.getText());
                to = SimpleDate.parse(toField.getText());
                if (from.isAfter(to)) {             // swap if typed the wrong way round
                    SimpleDate temp = from;
                    from = to;
                    to = temp;
                }
                title = from.toDisplayString() + " to " + to.toDisplayString();
            } else {
                int year = AppUtils.readInt(yearField.getText(), "Year");
                if (monthlyButton.isSelected()) {
                    from = SimpleDate.of(year, monthBox.getSelectedIndex() + 1, 1);
                    to = from.lastDayOfMonth();
                    title = from.getMonthName() + " " + year;
                } else {
                    from = SimpleDate.of(year, 1, 1);
                    to = SimpleDate.of(year, 12, 31);
                    title = "Year " + year;
                }
            }

            ArrayList<Expense> expenses = manager.getExpenses(from, to);
            ArrayList<Income> payments = manager.getIncomePayments(from, to);
            reportArea.setText(buildReport(title, expenses, payments));
            reportArea.setCaretPosition(0);
            fileField.setText("report_" + from + "_to_" + to + ".txt");
        } catch (Exception ex) {
            AppUtils.showError(this, ex);
        }
    }

    private String buildReport(String title, ArrayList<Expense> expenses, ArrayList<Income> payments) {
        double incomeTotal = ExpenseManager.totalIncome(payments);
        double expenseTotal = ExpenseManager.total(expenses);

        StringBuffer sb = new StringBuffer();
        sb.append("HOSTEL EXPENSE MANAGER - SUMMARY FOR ").append(title.toUpperCase()).append("\n");
        sb.append("==========================================================\n");
        sb.append(String.format("Income received   : %s%n", AppUtils.money(incomeTotal)));
        sb.append(String.format("Total expenditure : %s%n", AppUtils.money(expenseTotal)));
        sb.append(String.format("Net for period    : %s%n%n",
                AppUtils.money(incomeTotal - expenseTotal, true)));

        ArrayList<Transaction> all = new ArrayList<Transaction>();
        all.addAll(expenses);
        all.addAll(payments);
        Collections.sort(all);     

        sb.append("ALL TRANSACTIONS (newest first)\n");
        sb.append("----------------------------------------------------------\n");
        for (Transaction t : all) {
            sb.append(String.format("%-12s  %-8s  %-24s %16s%n",
                    t.getDate().toDisplayString(), t.getType(),
                    t.getTitle().length() > 24 ? t.getTitle().substring(0, 22) + ".." : t.getTitle(),
                    AppUtils.money(t.getSignedAmount(), true)));
        }
        if (all.isEmpty()) {
            sb.append("No income or expenses in this period.\n");
        }

        sb.append("\nEXPENSE DETAILS\n");
        sb.append("----------------------------------------------------------\n");
        for (Expense e : expenses) {
            sb.append(e).append("\n");
        }
        if (expenses.isEmpty()) {
            sb.append("No expenses in this period.\n");
        }

        sb.append("\nINCOME DETAILS (recurring income appears only on dates that have arrived)\n");
        sb.append("----------------------------------------------------------\n");
        for (Income i : payments) {
            sb.append(i).append("\n");
        }
        if (payments.isEmpty()) {
            sb.append("No income in this period.\n");
        }
        return sb.toString();
    }

    private void saveReport() {
        String fileName = fileField.getText().trim();
        if (fileName.isEmpty()) {
            AppUtils.showError(this, "Please enter a file name.");
            return;
        }
        FileWriter writer = null;
        try {
            writer = new FileWriter(fileName);
            writer.write(reportArea.getText());
            AppUtils.showMessage(this, "Report saved as " + fileName);
        } catch (IOException ex) {
            AppUtils.showError(this, "Could not save the file: " + ex.getMessage());
        } finally {
            try {
                if (writer != null) {
                    writer.close();
                }
            } catch (IOException ex) {
                System.out.println("Could not close the file: " + ex.getMessage());
            }
        }
    }

    @Override
    public void dataChanged() {
        generateReport();
    }
}
