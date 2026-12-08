
public class SavingsRecord extends Transaction {

    private final String note;
    private final boolean withdrawal;

    /**
     * @param amount positive for a contribution, negative for a withdrawal
     *               (this is how it is stored in the database)
     */
    public SavingsRecord(int id, String goalName, double amount, SimpleDate date, String note) {
        super(id, goalName, Math.abs(amount), date);
        this.note = (note == null) ? "" : note;
        this.withdrawal = amount < 0;
    }

    public String getGoalName()   { return getTitle(); }
    public String getNote()       { return note; }
    public boolean isWithdrawal() { return withdrawal; }

    @Override
    public String getType() {
        return withdrawal ? "Withdrawal" : "Contribution";
    }

    @Override
    public double getSignedAmount() {
        // putting money into savings means less money left to spend
        return withdrawal ? getAmount() : -getAmount();
    }

    @Override
    public String toString() {
        return String.format("%-12s  %-16s  %s AED %9.2f  %s",
                getDate().toDisplayString(), shorten(getGoalName(), 16),
                withdrawal ? "-" : "+", getAmount(), shorten(note, 30));
    }
}
