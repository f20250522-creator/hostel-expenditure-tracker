import java.sql.SQLException;
import java.util.Scanner;


public class HostelExpenseApp {

    public static void main(String[] args) {
        System.out.println("======================================");
        System.out.println("     HOSTEL EXPENDITURE MANAGER");
        System.out.println("======================================");

        Scanner sc = new Scanner(System.in);
        System.out.print("Enter MySQL root password: ");
        String password = sc.nextLine();

        try {
            DatabaseConnection.connect(password);       // Singleton
            ExpenseManager manager = new ExpenseManager();
            MainFrame frame = new MainFrame(manager);
            frame.setVisible(true);
            System.out.println("Database connected successfully. The app window is open.");
            System.out.println("Keep this terminal open while using the application.");
        } catch (ClassNotFoundException e) {
            System.out.println("MySQL driver not found. Run the program with the connector .jar"
                    + " on the classpath (see README).");
        } catch (SQLException e) {
            System.out.println("Could not connect to MySQL: " + e.getMessage());
            System.out.println("Check that MySQL is running and the password is correct.");
        }
    }
}
