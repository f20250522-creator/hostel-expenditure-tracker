import java.util.Comparator;

/**
 * Sorts expenses by amount, biggest first.
 * Topic used: Comparator interface (Comparable and Comparator lecture)
 *   -> used with Collections.sort(list, new AmountComparator())
 */
public class AmountComparator implements Comparator<Expense> {

    @Override
    public int compare(Expense e1, Expense e2) {
        if (e1.getAmount() == e2.getAmount())
            return 0;
        else if (e1.getAmount() < e2.getAmount())
            return 1;           // bigger amount comes first
        else
            return -1;
    }
}
