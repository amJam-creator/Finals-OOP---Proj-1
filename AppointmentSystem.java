import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.io.FileWriter;
import java.io.IOException;
import java.util.ArrayList;

// ===================== EXCEPTION HANDLING =====================
// Custom checked exception used for every validation problem.
class InvalidAppointmentException extends Exception {
    public InvalidAppointmentException(String message) {
        super(message);
    }
}

// ===================== ABSTRACTION =====================
// Abstract class: defines WHAT every appointment has/does,
// but leaves type and base fee to the subclasses.
abstract class Appointment {
    private String patientName;
    private int age;
    private String date;
    private String time;

    public Appointment(String patientName, int age, String date, String time) {
        this.patientName = patientName;
        this.age = age;
        this.date = date;
        this.time = time;
    }

    // Abstract methods: no body here, subclasses MUST implement them
    public abstract String getType();
    public abstract double getBaseFee();

    // Concrete method that uses the abstract one (operators + flow control)
    public double getFinalFee() {
        double fee = getBaseFee();
        if (age >= 60) {                // senior citizen discount
            fee = fee - (fee * 0.20);   // 20% off
        }
        return fee;
    }

    public String getPatientName() { return patientName; }
    public int getAge()            { return age; }
    public String getDate()        { return date; }
    public String getTime()        { return time; }

    public String toFileLine() {
        return patientName + " | " + age + " | " + getType() + " | "
                + date + " | " + time + " | PHP " + String.format("%.2f", getFinalFee());
    }
}

// Subclasses: each one defines its own type and base fee
class Consultation extends Appointment {
    public Consultation(String name, int age, String date, String time) {
        super(name, age, date, time);
    }
    public String getType()      { return "Consultation"; }
    public double getBaseFee()   { return 500.00; }
}

class Checkup extends Appointment {
    public Checkup(String name, int age, String date, String time) {
        super(name, age, date, time);
    }
    public String getType()      { return "Check-up"; }
    public double getBaseFee()   { return 800.00; }
}

class Vaccination extends Appointment {
    public Vaccination(String name, int age, String date, String time) {
        super(name, age, date, time);
    }
    public String getType()      { return "Vaccination"; }
    public double getBaseFee()   { return 350.00; }
}

// ===================== VALIDATION (methods + exceptions) =====================
class Validator {

    public static String validateName(String name) throws InvalidAppointmentException {
        String cleaned = name.trim();
        if (cleaned.isEmpty()) {
            throw new InvalidAppointmentException("Patient name cannot be empty.");
        }
        return cleaned;
    }

    public static int validateAge(String text) throws InvalidAppointmentException {
        try {
            int age = Integer.parseInt(text.trim());   // may throw NumberFormatException
            if (age < 1 || age > 120) {
                throw new InvalidAppointmentException("Age must be between 1 and 120.");
            }
            return age;
        } catch (NumberFormatException e) {
            throw new InvalidAppointmentException("Age must be a whole number.");
        }
    }

    public static boolean isLeapYear(int year) {
        return (year % 4 == 0 && year % 100 != 0) || (year % 400 == 0);
    }

    public static int daysInMonth(int month, int year) {
        switch (month) {
            case 2:
                return isLeapYear(year) ? 29 : 28;
            case 4: case 6: case 9: case 11:
                return 30;
            default:
                return 31;
        }
    }

    // Expects MM/DD/YYYY and returns it in a clean, zero-padded format
    public static String validateDate(String text) throws InvalidAppointmentException {
        String[] parts = text.trim().split("/");
        if (parts.length != 3) {
            throw new InvalidAppointmentException("Date format must be MM/DD/YYYY.");
        }
        try {
            int month = Integer.parseInt(parts[0]);
            int day   = Integer.parseInt(parts[1]);
            int year  = Integer.parseInt(parts[2]);

            if (year < 2026 || year > 2100) {
                throw new InvalidAppointmentException("Year must be between 2026 and 2100.");
            }
            if (month < 1 || month > 12) {
                throw new InvalidAppointmentException("Month must be between 1 and 12.");
            }
            if (day < 1 || day > daysInMonth(month, year)) {
                throw new InvalidAppointmentException("Invalid day for that month.");
            }
            return String.format("%02d/%02d/%04d", month, day, year);
        } catch (NumberFormatException e) {
            throw new InvalidAppointmentException("Date must contain numbers only (MM/DD/YYYY).");
        }
    }
}

// ===================== APPOINTMENT MANAGER =====================
class AppointmentManager {
    private ArrayList<Appointment> appointments = new ArrayList<>();

    public void book(Appointment newAppt) throws InvalidAppointmentException {
        for (Appointment existing : appointments) {
            boolean sameDate = existing.getDate().equals(newAppt.getDate());
            boolean sameTime = existing.getTime().equals(newAppt.getTime());
            if (sameDate && sameTime) {
                throw new InvalidAppointmentException("That date and time is already booked.");
            }
        }
        appointments.add(newAppt);
    }

    public void cancel(int index) throws InvalidAppointmentException {
        if (index < 0 || index >= appointments.size()) {
            throw new InvalidAppointmentException("Please select an appointment to cancel.");
        }
        appointments.remove(index);
    }

    public ArrayList<Appointment> getAll() {
        return appointments;
    }

    public void saveToFile(String filename) throws IOException {
        try (FileWriter writer = new FileWriter(filename)) {
            for (Appointment a : appointments) {
                writer.write(a.toFileLine() + "\n");
            }
        }
    }
}

// ===================== USER INTERFACE =====================
public class AppointmentSystem extends JFrame {

    private AppointmentManager manager = new AppointmentManager();

    private JTextField nameField = new JTextField(15);
    private JTextField ageField  = new JTextField(5);
    private JTextField dateField = new JTextField(10);
    private JComboBox<String> typeBox = new JComboBox<>(
            new String[]{"Consultation", "Check-up", "Vaccination"});
    private JComboBox<String> timeBox = new JComboBox<>(
            new String[]{"09:00 AM", "10:00 AM", "11:00 AM", "01:00 PM", "02:00 PM", "03:00 PM", "04:00 PM"});

    private DefaultTableModel tableModel = new DefaultTableModel(
            new String[]{"Patient", "Age", "Type", "Date", "Time", "Fee (PHP)"}, 0) {
        @Override
        public boolean isCellEditable(int row, int col) { return false; }
    };
    private JTable table = new JTable(tableModel);

    public AppointmentSystem() {
        setTitle("Mini Appointment System");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setLayout(new BorderLayout(10, 10));

        // ----- Form panel (top) -----
        JPanel form = new JPanel(new GridLayout(3, 4, 8, 8));
        form.setBorder(BorderFactory.createTitledBorder("New Appointment"));
        form.add(new JLabel("Patient name:")); form.add(nameField);
        form.add(new JLabel("Age:"));          form.add(ageField);
        form.add(new JLabel("Date (MM/DD/YYYY):")); form.add(dateField);
        form.add(new JLabel("Time:"));         form.add(timeBox);
        form.add(new JLabel("Type:"));         form.add(typeBox);
        add(form, BorderLayout.NORTH);

        // ----- Table (center) -----
        add(new JScrollPane(table), BorderLayout.CENTER);

        // ----- Buttons (bottom) -----
        JButton bookBtn   = new JButton("Book");
        JButton cancelBtn = new JButton("Cancel Selected");
        JButton saveBtn   = new JButton("Save");
        JPanel buttons = new JPanel();
        buttons.add(bookBtn);
        buttons.add(cancelBtn);
        buttons.add(saveBtn);
        add(buttons, BorderLayout.SOUTH);

        bookBtn.addActionListener(e -> handleBook());
        cancelBtn.addActionListener(e -> handleCancel());
        saveBtn.addActionListener(e -> handleSave());

        setSize(720, 450);
        setLocationRelativeTo(null);
    }

    // Builds the correct subclass depending on the selected type
    private Appointment createAppointment(String type, String name, int age, String date, String time) {
        if (type.equals("Consultation")) {
            return new Consultation(name, age, date, time);
        } else if (type.equals("Check-up")) {
            return new Checkup(name, age, date, time);
        } else {
            return new Vaccination(name, age, date, time);
        }
    }

    private void handleBook() {
        try {
            String name = Validator.validateName(nameField.getText());
            int age     = Validator.validateAge(ageField.getText());
            String date = Validator.validateDate(dateField.getText());
            String time = (String) timeBox.getSelectedItem();
            String type = (String) typeBox.getSelectedItem();

            Appointment appt = createAppointment(type, name, age, date, time);
            manager.book(appt);
            refreshTable();
            clearForm();
            JOptionPane.showMessageDialog(this, "Appointment booked!");
        } catch (InvalidAppointmentException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Invalid Input", JOptionPane.WARNING_MESSAGE);
        }
    }

    private void handleCancel() {
        try {
            manager.cancel(table.getSelectedRow());
            refreshTable();
        } catch (InvalidAppointmentException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Cancel Failed", JOptionPane.WARNING_MESSAGE);
        }
    }

    private void handleSave() {
        try {
            manager.saveToFile("appointments.txt");
            JOptionPane.showMessageDialog(this, "Saved to appointments.txt");
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(this, "Could not save file: " + ex.getMessage(),
                    "Save Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void refreshTable() {
        tableModel.setRowCount(0);
        for (Appointment a : manager.getAll()) {
            tableModel.addRow(new Object[]{
                    a.getPatientName(), a.getAge(), a.getType(),
                    a.getDate(), a.getTime(), String.format("%.2f", a.getFinalFee())
            });
        }
    }

    private void clearForm() {
        nameField.setText("");
        ageField.setText("");
        dateField.setText("");
        typeBox.setSelectedIndex(0);
        timeBox.setSelectedIndex(0);
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new AppointmentSystem().setVisible(true));
    }
}