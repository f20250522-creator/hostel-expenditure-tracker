import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.util.ArrayList;
import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JTextArea;
import javax.swing.JTextField;


public class IncomePanel extends JPanel implements DataObserver {

    private final ExpenseManager manager;

    private final JTextField titleField = new JTextField(15);
    private final JTextField amountField = new JTextField(15);
    private final JTextField sourceField = new JTextField(15);
    private final JTextField dateField = new JTextField(15);
    private final JRadioButton oneTimeButton = new JRadioButton("One-time", true);
    private final JRadioButton monthlyButton = new JRadioButton("Monthly");
    private final JRadioButton annuallyButton = new JRadioButton("Annually");
    private final JTextArea scheduleArea = AppUtils.createOutputArea();

    public IncomePanel(ExpenseManager manager) {
        this.manager = manager;
        setLayout(new BorderLayout(10, 10));
        setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        ButtonGroup group = new ButtonGroup();   // only one radio button can be selected
        group.add(oneTimeButton);
        group.add(monthlyButton);
        group.add(annuallyButton);

        JPanel radios = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        radios.add(oneTimeButton);
        radios.add(monthlyButton);
        radios.add(annuallyButton);

        JPanel form = new JPanel(new GridLayout(0, 2, 6, 6));
        form.add(new JLabel("Income name"));
        form.add(titleField);
        form.add(new JLabel("Amount (AED)"));
        form.add(amountField);
        form.add(new JLabel("Source"));
        form.add(sourceField);
        form.add(new JLabel("First payment date"));
        form.add(dateField);
        form.add(new JLabel("Repeats"));
        form.add(radios);

        JButton addButton = new JButton("Add income");
        JPanel hint = new JPanel(new GridLayout(2, 1));
        hint.add(new JLabel("Monthly and annual income is added to your balance"));
        hint.add(new JLabel("only when each payment date arrives."));

        JPanel bottom = new JPanel(new BorderLayout(5, 5));
        bottom.add(hint, BorderLayout.NORTH);
        bottom.add(addButton, BorderLayout.SOUTH);

        JPanel left = new JPanel(new BorderLayout(6, 10));
        left.setBorder(BorderFactory.createTitledBorder("Add income"));
        left.add(form, BorderLayout.CENTER);
        left.add(bottom, BorderLayout.SOUTH);

        JPanel leftHolder = new JPanel(new BorderLayout());
        leftHolder.add(left, BorderLayout.NORTH);
        add(leftHolder, BorderLayout.WEST);
        add(AppUtils.scroll(scheduleArea, "Saved income schedules"), BorderLayout.CENTER);

        addButton.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                addIncome();
            }
        });

        dateField.setText(SimpleDate.today().toString());
        refresh();
    }

    private String selectedRecurrence() {
        if (monthlyButton.isSelected()) return Income.MONTHLY;
        if (annuallyButton.isSelected()) return Income.ANNUALLY;
        return Income.ONE_TIME;
    }

    private void addIncome() {
        try {
            double amount = AppUtils.readAmount(amountField.getText(), "Amount", false);
            SimpleDate start = SimpleDate.parse(dateField.getText());
            Income income = new Income(0, titleField.getText(), amount,
                    sourceField.getText(), selectedRecurrence(), start);
            manager.addIncome(income);

            titleField.setText("");
            amountField.setText("");
            sourceField.setText("");
            dateField.setText(SimpleDate.today().toString());
            oneTimeButton.setSelected(true);
            AppUtils.showMessage(this, "Income saved.");
        } catch (Exception ex) {
            AppUtils.showError(this, ex);
        }
    }

    @Override
    public void dataChanged() {
        refresh();
    }

    public void refresh() {
        try {
            ArrayList<Income> schedules = manager.getIncomeSchedules();
            StringBuffer sb = new StringBuffer();
            sb.append(String.format("%-12s  %-22s  %14s  %-16s  %s%n",
                    "Starts", "Name", "Amount", "Source", "Repeats"));
            for (Income income : schedules) {
                sb.append(income).append("\n");
            }
            if (schedules.isEmpty()) {
                sb.append("No income added yet.");
            }
            scheduleArea.setText(sb.toString());
            scheduleArea.setCaretPosition(0);
        } catch (Exception ex) {
            scheduleArea.setText("Could not load income: " + ex.getMessage());
        }
    }
}
