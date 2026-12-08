import java.util.StringTokenizer;

public class SimpleDate implements Comparable<SimpleDate> {

    private static final String[] MONTH_NAMES = {
        "January", "February", "March", "April", "May", "June",
        "July", "August", "September", "October", "November", "December"
    };

    private final int year;
    private final int month;   // 1 to 12
    private final int day;

    
    private SimpleDate(int year, int month, int day) {
        this.year = year;
        this.month = month;
        this.day = day;
    }

    
    public static SimpleDate of(int year, int month, int day) throws InvalidInputException {
        if (year < 1900 || year > 2200) {
            throw new InvalidInputException("Year must be between 1900 and 2200.");
        }
        if (month < 1 || month > 12) {
            throw new InvalidInputException("Month must be between 1 and 12.");
        }
        if (day < 1 || day > daysInMonth(year, month)) {
            throw new InvalidInputException(MONTH_NAMES[month - 1] + " " + year
                    + " does not have day " + day + ".");
        }
        return new SimpleDate(year, month, day);
    }

    public static SimpleDate parse(String text) throws InvalidInputException {
        if (text == null || text.trim().isEmpty()) {
            throw new InvalidInputException("Please enter a date in the format YYYY-MM-DD.");
        }
        StringTokenizer st = new StringTokenizer(text.trim(), "-");
        if (st.countTokens() != 3) {
            throw new InvalidInputException("Date must be in the format YYYY-MM-DD, e.g. 2026-12-08.");
        }
        try {
            int y = Integer.parseInt(st.nextToken());
            int m = Integer.parseInt(st.nextToken());
            int d = Integer.parseInt(st.nextToken());
            return of(y, m, d);
        } catch (NumberFormatException e) {
            throw new InvalidInputException("Date must contain only numbers, e.g. 2026-12-08.");
        }
    }

    public static SimpleDate today() {
        String text = new java.sql.Date(System.currentTimeMillis()).toString();
        StringTokenizer st = new StringTokenizer(text, "-");
        int y = Integer.parseInt(st.nextToken());
        int m = Integer.parseInt(st.nextToken());
        int d = Integer.parseInt(st.nextToken());
        return new SimpleDate(y, m, d);
    }


    public static boolean isLeapYear(int year) {
        return (year % 4 == 0 && year % 100 != 0) || year % 400 == 0;
    }

    public static int daysInMonth(int year, int month) {
        switch (month) {
            case 2:
                return isLeapYear(year) ? 29 : 28;
            case 4:
            case 6:
            case 9:
            case 11:
                return 30;
            default:
                return 31;
        }
    }

    public static String monthName(int month) {
        return MONTH_NAMES[month - 1];
    }


    public int getYear()  { return year; }
    public int getMonth() { return month; }
    public int getDay()   { return day; }

    public String getMonthName() {
        return MONTH_NAMES[month - 1];
    }


    public SimpleDate firstDayOfMonth() {
        return new SimpleDate(year, month, 1);
    }

    public SimpleDate lastDayOfMonth() {
        return new SimpleDate(year, month, daysInMonth(year, month));
    }

    public SimpleDate plusMonths(int n) {
        int monthIndex = year * 12 + (month - 1) + n;
        int newYear = monthIndex / 12;
        int newMonth = monthIndex % 12 + 1;
        int newDay = Math.min(day, daysInMonth(newYear, newMonth));
        return new SimpleDate(newYear, newMonth, newDay);
    }

    public SimpleDate plusYears(int n) {
        return plusMonths(n * 12);
    }

    public boolean isBefore(SimpleDate other) {
        return compareTo(other) < 0;
    }

    public boolean isAfter(SimpleDate other) {
        return compareTo(other) > 0;
    }

    public boolean isSameMonth(SimpleDate other) {
        return year == other.year && month == other.month;
    }


    @Override
    public int compareTo(SimpleDate other) {
        if (year != other.year) return year - other.year;
        if (month != other.month) return month - other.month;
        return day - other.day;
    }

    @Override
    public boolean equals(Object obj) {
        if (!(obj instanceof SimpleDate)) return false;
        SimpleDate other = (SimpleDate) obj;
        return compareTo(other) == 0;
    }

    @Override
    public int hashCode() {
        return year * 10000 + month * 100 + day;
    }

    @Override
    public String toString() {
        return String.format("%04d-%02d-%02d", year, month, day);
    }

    public String toDisplayString() {
        return String.format("%02d %s %d", day, MONTH_NAMES[month - 1].substring(0, 3), year);
    }
}
