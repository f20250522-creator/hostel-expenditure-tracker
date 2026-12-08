public abstract class Transaction implements Comparable<Transaction> {

    private final int id;
    private final String title;
    private final double amount;      // always stored as a positive number
    private final SimpleDate date;

    public Transaction(int id, String title, double amount, SimpleDate date) {
        this.id = id;
        this.title = (title == null) ? "" : title;
        this.amount = amount;
        this.date = date;
    }

    public int getId()           { return id; }
    public String getTitle()     { return title; }
    public double getAmount()    { return amount; }
    public SimpleDate getDate()  { return date; }

    
    public abstract String getType();


    public abstract double getSignedAmount();

    @Override
    public int compareTo(Transaction other) {
        int result = other.date.compareTo(this.date);
        if (result == 0) {
            result = other.id - this.id;
        }
        return result;
    }

    @Override
    public String toString() {
        return String.format("%-12s  %-22s  AED %10.2f",
                date.toDisplayString(), shorten(title, 22), amount);
    }

    protected static String shorten(String text, int maxLength) {
        if (text == null) return "";
        if (text.length() <= maxLength) return text;
        return text.substring(0, maxLength - 2) + "..";
    }
}
