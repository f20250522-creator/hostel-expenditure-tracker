import java.awt.BorderLayout;
import java.awt.GridLayout;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.util.ArrayList;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.JTextField;


public class SavingsPanel extends JPanel implements DataObserver {

    private final ExpenseManager manager;

    private final JLabel balanceLabel = new JLabel();
    private final JLabel reservedLabel = new JLabel();
    private final JLabel leftLabel = new JLabel();

    // create / update goal
    private final JTextField goalNameField = new JTextField(12);
    private final JTextField targetField = new JTextField(12);
    private final JTextField reserveField = new JTextField(12);

    // contribute / withdraw
    private final JComboBox<SavingsGoal> goalBox = new JComboBox<SavingsGoal>();
    private final JTextField moveAmountField = new JTextField(12);
    private final JTextField moveDateField = new JTextField(12);
    private final JTextField moveNoteField = new JTextField(12);

    private final JTextArea goalsArea = AppUtils.createOutputArea();
    private final JTextArea historyArea = AppUtils.createOutputArea();

    public SavingsPanel(ExpenseManager manager) {
        this.manager = manager;
        setLayout(new BorderLayout(10, 10));
        setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        // ---------- top cards ----------
        JPanel cards = new JPanel(new GridLayout(1, 3, 10, 10));
        cards.add(AppUtils.createCard("Available balance before savings", balanceLabel, AppUtils.GREEN));
        cards.add(AppUtils.createCard("Currently reserved", reservedLabel, AppUtils.ORANGE));
        cards.add(AppUtils.createCard("Left to spend", leftLabel, AppUtils.BLUE));
        add(cards, BorderLayout.NORTH);

        // ---------- left: two forms ----------
        JPanel goalForm = new JPanel(new GridLayout(0, 2, 6, 6));
        goalForm.setBorder(BorderFactory.createTitledBorder("Create or update a goal"));
        goalForm.add(new JLabel("Goal name"));
        goalForm.add(goalNameField);
        goalForm.add(new JLabel("Savings target (AED)"));
        goalForm.add(targetField);
        goalForm.add(new JLabel("Amount reserved (AED)"));
        goalForm.add(reserveField);
        JButton saveGoalButton = new JButton("Save goal");
        goalForm.add(new JLabel(""));
        goalForm.add(saveGoalButton);

        JPanel moveForm = new JPanel(new GridLayout(0, 2, 6, 6));
        moveForm.setBorder(BorderFactory.createTitledBorder("Add to / withdraw from a goal"));
        moveForm.add(new JLabel("Goal"));
        moveForm.add(goalBox);
        moveForm.add(new JLabel("Amount (AED)"));
        moveForm.add(moveAmountField);
        moveForm.add(new JLabel("Date (YYYY-MM-DD)"));
        moveForm.add(moveDateField);
        moveForm.add(new JLabel("Note"));
        moveForm.add(moveNoteField);
        JButton contributeButton = new JButton("Add to savings");
        JButton withdrawButton = new JButton("Withdraw");
        moveForm.add(contributeButton);
        moveForm.add(withdrawButton);

        JPanel left = new JPanel(new BorderLayout(6, 10));
        left.add(goalForm, BorderLayout.NORTH);
        left.add(moveForm, BorderLayout.CENTER);
        JPanel leftHolder = new JPanel(new BorderLayout());
        leftHolder.add(left, BorderLayout.NORTH);
        add(leftHolder, BorderLayout.WEST);

        // ---------- centre: goals + history ----------
        JPanel lists = new JPanel(new GridLayout(2, 1, 8, 8));
        lists.add(AppUtils.scroll(goalsArea, "Your savings goals"));
        lists.add(AppUtils.scroll(historyArea, "Savings history"));
        add(lists, BorderLayout.CENTER);

        // ---------- events ----------
        saveGoalButton.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                saveGoal();
            }
        });
        contributeButton.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                moveMoney(false);
            }
        });
        withdrawButton.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                moveMoney(true);
            }
        });

        moveDateField.setText(SimpleDate.today().toString());
        refresh();
    }

    private void saveGoal() {
        try {
            double target = AppUtils.readAmount(targetField.getText(), "Savings target", true);
            double reserved = AppUtils.readAmount(reserveField.getText(), "Amount reserved", true);
            manager.saveGoal(goalNameField.getText(), target, reserved);
            goalNameField.setText("");
            targetField.setText("");
            reserveField.setText("");
            AppUtils.showMessage(this, "Savings goal saved.");
        } catch (Exception ex) {
            AppUtils.showError(this, ex);
        }
    }

    /** @param withdraw true = take money out, false = put money in */
    private void moveMoney(boolean withdraw) {
        try {
            SavingsGoal goal = (SavingsGoal) goalBox.getSelectedItem();
            if (goal == null) {
                throw new InvalidInputException("Create a savings goal first.");
            }
            double amount = AppUtils.readAmount(moveAmountField.getText(), "Amount", false);
            SimpleDate date = SimpleDate.parse(moveDateField.getText());
            if (withdraw) {
                manager.withdrawSavings(goal.getId(), amount, date, moveNoteField.getText());
            } else {
                manager.addContribution(goal.getId(), amount, date, moveNoteField.getText());
            }
            moveAmountField.setText("");
            moveNoteField.setText("");
            AppUtils.showMessage(this, withdraw ? "Money withdrawn from savings." : "Contribution recorded.");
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
            balanceLabel.setText(AppUtils.money(manager.getAvailableBalance()));
            reservedLabel.setText(AppUtils.money(manager.getTotalReserved()));
            leftLabel.setText(AppUtils.money(manager.getAmountLeftToSpend()));

            ArrayList<SavingsGoal> goals = manager.getGoals();

            // refill the drop-down, keeping the same goal selected if possible
            SavingsGoal selected = (SavingsGoal) goalBox.getSelectedItem();
            goalBox.removeAllItems();
            for (SavingsGoal g : goals) {
                goalBox.addItem(g);
                if (selected != null && selected.getId() == g.getId()) {
                    goalBox.setSelectedItem(g);
                }
            }

            StringBuffer sb = new StringBuffer();
            for (SavingsGoal g : goals) {
                sb.append(String.format("%-16s %s %5.1f%%   %s of %s%n",
                        g.getName(), AppUtils.bar(g.getProgressPercent(), 25), g.getProgressPercent(),
                        AppUtils.money(g.getReserved()), AppUtils.money(g.getTarget())));
            }
            if (goals.isEmpty()) {
                sb.append("No savings goals yet. Add one on the left to get started.");
            }
            goalsArea.setText(sb.toString());

            ArrayList<SavingsRecord> history = manager.getSavingsHistory();
            StringBuffer hb = new StringBuffer();
            for (SavingsRecord r : history) {
                hb.append(r).append("\n");
            }
            if (history.isEmpty()) {
                hb.append("No contributions recorded yet.");
            }
            historyArea.setText(hb.toString());
            historyArea.setCaretPosition(0);
        } catch (Exception ex) {
            goalsArea.setText("Could not load savings: " + ex.getMessage());
        }
    }
}
