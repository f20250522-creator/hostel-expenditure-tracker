import java.util.LinkedList;

public class Income extends Transaction {

    public static final String ONE_TIME = "NONE";
    public static final String MONTHLY  = "MONTHLY";
    public static final String ANNUALLY = "ANNUALLY";

    private final String source;
    private final String recurrence;

    public Income(int id, String title, double amount, String source,
                  String recurrence, SimpleDate startDate) {
        super(id, title, amount, startDate);
        this.source = (source == null) ? "" : source;
        this.recurrence = recurrence;
    }

    public String getSource()         { return source; }
    public String getRecurrence()     { return recurrence; }
    public SimpleDate getStartDate()  { return getDate(); }

    public String getRecurrenceLabel() {
        switch (recurrence) {
            case MONTHLY:
                return "Monthly";
            case ANNUALLY:
                return "Annually";
            default:
                return "One-time";
        }
    }

    public static boolean isValidRecurrence(String value) {
        return ONE_TIME.equals(value) || MONTHLY.equals(value) || ANNUALLY.equals(value);
    }

    /**
     * Lists every payment of this income that falls between "from" and "to"
     * AND has already arrived (is not after "today").
     * Each payment is returned as an Income object dated on its payment day.
     */
    public LinkedList<Income> getPaymentsBetween(SimpleDate from, SimpleDate to, SimpleDate today) {
        LinkedList<Income> payments = new LinkedList<Income>();
        SimpleDate lastDate = to.isAfter(today) ? today : to;

        if (ONE_TIME.equals(recurrence)) {
            if (!getDate().isBefore(from) && !getDate().isAfter(lastDate)) {
                payments.add(this);
            }
            return payments;
        }

        int monthsBetweenPayments = MONTHLY.equals(recurrence) ? 1 : 12;
        int paymentNumber = 0;
        SimpleDate payDate = getDate();

        while (!payDate.isAfter(lastDate)) {
            if (!payDate.isBefore(from)) {
                payments.add(new Income(getId(), getTitle(), getAmount(),
                        source, recurrence, payDate));
            }
            paymentNumber++;
            // always count from the start date so 31 Jan -> 28 Feb -> 31 Mar works
            payDate = getDate().plusMonths(paymentNumber * monthsBetweenPayments);
        }
        return payments;
    }

    @Override
    public String getType() {
        return "Income";
    }

    @Override
    public double getSignedAmount() {
        return getAmount();           // income brings money in
    }

    @Override
    public String toString() {
        return String.format("%s  %-16s  %s",
                super.toString(), shorten(source, 16), getRecurrenceLabel());
    }
}
