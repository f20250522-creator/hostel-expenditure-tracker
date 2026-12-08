import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import javax.swing.JFrame;
import javax.swing.JTabbedPane;


public class MainFrame extends JFrame {

    public MainFrame(ExpenseManager manager) {
        super("Hostel Expense Manager");
        setSize(1150, 720);
        setLocationRelativeTo(null);                    // centre on screen
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);

        DashboardPanel dashboard = new DashboardPanel(manager);
        ExpensePanel expenses = new ExpensePanel(manager);
        IncomePanel income = new IncomePanel(manager);
        SavingsPanel savings = new SavingsPanel(manager);
        ReportPanel reports = new ReportPanel(manager);

        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("Dashboard", dashboard);
        tabs.addTab("Expenses", expenses);
        tabs.addTab("Income", income);
        tabs.addTab("Savings", savings);
        tabs.addTab("Reports", reports);
        add(tabs);

        // OBSERVER: attach every screen so it refreshes when data changes
        manager.addObserver(dashboard);
        manager.addObserver(expenses);
        manager.addObserver(income);
        manager.addObserver(savings);
        manager.addObserver(reports);

        // WindowEvent: close the database connection when the window closes
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                DatabaseConnection.getInstance().close();
                System.out.println("Database connection closed. Goodbye!");
            }
        });
    }
}
