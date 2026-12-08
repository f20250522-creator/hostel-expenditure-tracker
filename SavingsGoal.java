
public class SavingsGoal {

    private final int id;
    private final String name;
    private final double target;
    private final double reserved;

    public SavingsGoal(int id, String name, double target, double reserved) {
        this.id = id;
        this.name = name;
        this.target = target;
        this.reserved = reserved;
    }

    public int getId()          { return id; }
    public String getName()     { return name; }
    public double getTarget()   { return target; }
    public double getReserved() { return reserved; }

    /** How much of the target is reserved, between 0 and 100. */
    public double getProgressPercent() {
        if (target <= 0) return 0;
        double percent = reserved * 100 / target;
        if (percent > 100) percent = 100;
        if (percent < 0) percent = 0;
        return percent;
    }

    /** Shown inside the goal drop-down box (JComboBox calls toString()). */
    @Override
    public String toString() {
        return name;
    }
}
