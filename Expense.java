
public class Expense extends Transaction {

    private final String category;
    private final String paymentMethod;
    private final String note;

    public Expense(int id, String title, double amount, String category,
                   SimpleDate date, String paymentMethod, String note) {
        super(id, title, amount, date);
        this.category = category;
        this.paymentMethod = (paymentMethod == null) ? "" : paymentMethod;
        this.note = (note == null) ? "" : note;
    }

    public Expense(String title, double amount, String category,
                   SimpleDate date, String paymentMethod, String note) {
        this(0, title, amount, category, date, paymentMethod, note);
    }

    public String getCategory()      { return category; }
    public String getPaymentMethod() { return paymentMethod; }
    public String getNote()          { return note; }

    @Override
    public String getType() {
        return "Expense";
    }

    @Override
    public double getSignedAmount() {
        return -getAmount();          // an expense takes money out
    }

    @Override
    public String toString() {
        return String.format("#%-4d %s  %-12s  %s",
                getId(), super.toString(), shorten(category, 12), shorten(note, 25));
    }
}
