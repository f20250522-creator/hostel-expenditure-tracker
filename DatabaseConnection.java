import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;


public class DatabaseConnection {

    private static final String URL =
            "jdbc:mysql://localhost:3306/hostel_expenses"
            + "?createDatabaseIfNotExist=true&serverTimezone=UTC";
    private static final String USER = "root";

    private static DatabaseConnection instance;    // the one and only object

    private Connection connection;

    private DatabaseConnection(String password) throws ClassNotFoundException, SQLException {
        Class.forName("com.mysql.cj.jdbc.Driver");
        connection = DriverManager.getConnection(URL, USER, password);
    }

    public static DatabaseConnection connect(String password)
            throws ClassNotFoundException, SQLException {
        if (instance == null) {
            instance = new DatabaseConnection(password);
        }
        return instance;
    }

    public static DatabaseConnection getInstance() {
        if (instance == null) {
            throw new IllegalStateException("Call DatabaseConnection.connect() first.");
        }
        return instance;
    }

    public Connection getConnection() {
        return connection;
    }

    public void close() {
        try {
            if (connection != null) {
                connection.close();
            }
        } catch (SQLException e) {
            System.out.println("Could not close the database connection: " + e.getMessage());
        }
    }
}
