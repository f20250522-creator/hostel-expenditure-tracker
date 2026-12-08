import java.util.Comparator;

public class CategoryComparator implements Comparator<Expense> {

    @Override
    public int compare(Expense e1, Expense e2) {
        int result = e1.getCategory().compareToIgnoreCase(e2.getCategory());
        if (result == 0) {
            result = e1.compareTo(e2);    // fall back to the natural (date) order
        }
        return result;
    }
}
