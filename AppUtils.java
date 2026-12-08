import java.awt.Color;
import java.awt.Component;
import java.awt.Font;
import java.awt.GridLayout;
import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;


public class AppUtils {

    public static final Color GREEN  = new Color(0, 140, 80);
    public static final Color RED    = new Color(190, 40, 50);
    public static final Color BLUE   = new Color(40, 80, 190);
    public static final Color ORANGE = new Color(200, 110, 0);
    public static final Color PURPLE = new Color(120, 60, 170);

    // ----- overloaded money formatting -----


    public static String money(double amount) {
        return String.format("AED %.2f", amount);
    }

    /** Same, but with a + or - sign in front when showSign is true. */
    public static String money(double amount, boolean showSign) {
        if (!showSign) {
            return money(amount);
        }
        return (amount < 0 ? "- " : "+ ") + money(Math.abs(amount));
    }


    /**
     * @param allowZero true for fields where 0 is fine (e.g. savings target)
     */
    public static double readAmount(String text, String fieldName, boolean allowZero)
            throws InvalidInputException {
        double value;
        try {
            value = Double.parseDouble(text.trim());
        } catch (NumberFormatException e) {
            throw new InvalidInputException(fieldName + " must be a number, e.g. 25.50");
        }
        if (value < 0 || (!allowZero && value == 0)) {
            throw new InvalidInputException(fieldName
                    + (allowZero ? " cannot be negative." : " must be greater than zero."));
        }
        return ExpenseManager.round(value);
    }

    public static int readInt(String text, String fieldName) throws InvalidInputException {
        try {
            return Integer.parseInt(text.trim());
        } catch (NumberFormatException e) {
            throw new InvalidInputException(fieldName + " must be a whole number.");
        }
    }

    // ----- overloaded pop-up messages -----

    public static void showError(Component parent, String message) {
        JOptionPane.showMessageDialog(parent, message, "Error", JOptionPane.ERROR_MESSAGE);
    }

    public static void showError(Component parent, Exception e) {
        showError(parent, e.getMessage() == null ? "Something went wrong." : e.getMessage());
    }

    public static void showMessage(Component parent, String message) {
        JOptionPane.showMessageDialog(parent, message, "Done", JOptionPane.INFORMATION_MESSAGE);
    }

    // ----- building blocks for the screens -----

    /** A read-only text area with a monospaced font, wrapped in a scroll pane. */
    public static JTextArea createOutputArea() {
        JTextArea area = new JTextArea(12, 60);
        area.setEditable(false);
        area.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 13));
        return area;
    }

    /** DECORATOR: JScrollPane adds scroll bars around any component. */
    public static JScrollPane scroll(Component c, String title) {
        JScrollPane pane = new JScrollPane(c);
        pane.setBorder(BorderFactory.createTitledBorder(title));
        return pane;
    }

    /** A small "card" showing a label and a big coloured number. */
    public static JPanel createCard(String title, JLabel valueLabel, Color color) {
        JPanel card = new JPanel(new GridLayout(2, 1));
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Color.LIGHT_GRAY),
                BorderFactory.createEmptyBorder(8, 10, 8, 10)));
        JLabel titleLabel = new JLabel(title);
        titleLabel.setForeground(Color.DARK_GRAY);
        valueLabel.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 18));
        valueLabel.setForeground(color);
        card.add(titleLabel);
        card.add(valueLabel);
        return card;
    }

    /** A text bar like "##########" for charts drawn with characters. */
    public static String bar(double percent, int width) {
        StringBuffer sb = new StringBuffer();
        int filled = (int) Math.round(percent / 100 * width);
        for (int i = 0; i < width; i++) {
            sb.append(i < filled ? '#' : '.');
        }
        return sb.toString();
    }
}
