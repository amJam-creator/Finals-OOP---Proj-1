import javax.swing.*;
import javax.swing.event.ListSelectionEvent;
import javax.swing.event.ListSelectionListener;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.io.*;
import java.time.LocalDate;

/**
 * Mini Appointment System (Java Swing)
 *
 * Concepts shown: variables, data types, operators, flow control,
 * classes, methods, abstraction, and exception handling.
 *
 * Compile: javac AppointmentSystem.java
 * Run:     java AppointmentSystem
 */

// =====================================================================
// EXCEPTION HANDLING: custom (user-defined) exceptions
// =====================================================================
class InvalidInputException extends Exception {
    public InvalidInputException(String message) {
        super(message);
    }
}

class BookingConflictException extends Exception {
    public BookingConflictException(String message) {
        super(message);
    }
}

// =====================================================================
// ABSTRACTION: abstract class with an abstract method
// =====================================================================
abstract class Person {
    protected String name;
    protected String contact;

    public Person(String name, String contact) {
        this.name = name;
        this.contact = contact;
    }

    public String getName()    { return name; }
    public String getContact() { return contact; }

    // Every kind of person must define its own role
    public abstract String getRole();
}

class Client extends Person {
    public Client(String name, String contact) {
        super(name, contact);
    }

    @Override
    public String getRole() {
        return "Client";
    }
}

// =====================================================================
// CLASS: Appointment (data holder)
// =====================================================================
class Appointment {
    private int id;
    private Person client;
    private String service;
    private String date;        // yyyy-MM-dd
    private int timeMinutes;    // minutes since midnight (e.g. 570 = 9:30 AM)
    private String status;

    public Appointment(int id, Person client, String service,
                       String date, int timeMinutes, String status) {
        this.id = id;
        this.client = client;
        this.service = service;
        this.date = date;
        this.timeMinutes = timeMinutes;
        this.status = status;
    }

    public int getId()           { return id; }
    public Person getClient()    { return client; }
    public String getService()   { return service; }
    public String getDate()      { return date; }
    public int getTimeMinutes()  { return timeMinutes; }
    public String getStatus()    { return status; }

    public void setId(int id) { this.id = id; }

    public void setDetails(Person client, String service, String date,
                           int timeMinutes, String status) {
        this.client = client;
        this.service = service;
        this.date = date;
        this.timeMinutes = timeMinutes;
        this.status = status;
    }

    // Converts minutes to a 12-hour label such as "2:30 PM"
    public String getTimeLabel() {
        return TimeUtil.toLabel(timeMinutes);
    }

    // One line of text per appointment, fields separated by |
    public String toLine() {
        return id + "|" + client.getName() + "|" + client.getContact() + "|"
                + service + "|" + date + "|" + timeMinutes + "|" + status;
    }

    // Rebuilds an appointment from a saved line
    public static Appointment fromLine(String line) throws InvalidInputException {
        String[] p = line.split("\\|", -1);
        if (p.length != 7) {
            throw new InvalidInputException("Bad line in data file: " + line);
        }
        int id = Integer.parseInt(p[0]);              // may throw NumberFormatException
        int time = Integer.parseInt(p[5]);
        return new Appointment(id, new Client(p[1], p[2]), p[3], p[4], time, p[6]);
    }
}

// =====================================================================
// CLASS: TimeUtil (static helper methods using operators)
// =====================================================================
class TimeUtil {
    public static final int START = 8 * 60;      // 8:00 AM
    public static final int STEP = 30;           // 30-minute slots
    public static final int SLOT_COUNT = 20;     // 8:00 AM to 5:30 PM

    public static String toLabel(int minutes) {
        int hour24 = minutes / 60;
        int minute = minutes % 60;
        String suffix = (hour24 >= 12) ? "PM" : "AM";
        int hour12 = hour24 % 12;
        if (hour12 == 0) {
            hour12 = 12;
        }
        String mm = (minute < 10) ? "0" + minute : String.valueOf(minute);
        return hour12 + ":" + mm + " " + suffix;
    }

    public static String[] buildSlots() {
        String[] slots = new String[SLOT_COUNT];
        for (int i = 0; i < SLOT_COUNT; i++) {
            slots[i] = toLabel(START + i * STEP);
        }
        return slots;
    }
}

// =====================================================================
// CLASS: Validator (input validation using exceptions)
// =====================================================================
class Validator {

    public static void checkName(String name) throws InvalidInputException {
        if (name.isEmpty()) {
            throw new InvalidInputException("Client name is required.");
        }
    }

    // Accepts digits and + - ( ) space; needs 7 to 15 digits
    public static void checkContact(String contact) throws InvalidInputException {
        int digits = 0;
        for (int i = 0; i < contact.length(); i++) {
            char c = contact.charAt(i);
            if (c >= '0' && c <= '9') {
                digits++;
            } else if (c != '+' && c != '-' && c != '(' && c != ')' && c != ' ') {
                throw new InvalidInputException("Contact number has invalid characters.");
            }
        }
        if (digits < 7 || digits > 15) {
            throw new InvalidInputException("Enter a valid contact number (7-15 digits).");
        }
    }

    public static boolean isLeapYear(int year) {
        return (year % 4 == 0 && year % 100 != 0) || (year % 400 == 0);
    }

    public static int daysInMonth(int month, int year) {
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

    // Date must look like yyyy-MM-dd and be a real calendar date
    public static void checkDate(String date) throws InvalidInputException {
        String message = "Date must be in yyyy-MM-dd format (e.g. 2026-12-15).";
        if (date.length() != 10 || date.charAt(4) != '-' || date.charAt(7) != '-') {
            throw new InvalidInputException(message);
        }
        try {
            int year = Integer.parseInt(date.substring(0, 4));
            int month = Integer.parseInt(date.substring(5, 7));
            int day = Integer.parseInt(date.substring(8, 10));
            if (month < 1 || month > 12 || day < 1 || day > daysInMonth(month, year)) {
                throw new InvalidInputException("That date does not exist.");
            }
        } catch (NumberFormatException e) {
            throw new InvalidInputException(message);
        }
    }

    // yyyy-MM-dd strings can be compared alphabetically
    public static void checkNotPast(String date) throws InvalidInputException {
        String today = LocalDate.now().toString();
        if (date.compareTo(today) < 0) {
            throw new InvalidInputException("Date cannot be in the past.");
        }
    }
}

// =====================================================================
// CLASS: AppointmentManager (business logic, uses an array)
// =====================================================================
class AppointmentManager {
    private static final int MAX = 200;
    private final Appointment[] list = new Appointment[MAX];
    private int count = 0;
    private int nextId = 1;

    public int getCount() { return count; }

    public Appointment get(int index) { return list[index]; }

    public int countByStatus(String status) {
        int total = 0;
        for (int i = 0; i < count; i++) {
            if (list[i].getStatus().equals(status)) {
                total++;
            }
        }
        return total;
    }

    // Throws if another active appointment uses the same date and time
    private void checkConflict(int id, String date, int time, String status)
            throws BookingConflictException {
        if (status.equals("Cancelled")) {
            return;
        }
        for (int i = 0; i < count; i++) {
            Appointment other = list[i];
            if (other.getId() != id
                    && !other.getStatus().equals("Cancelled")
                    && other.getDate().equals(date)
                    && other.getTimeMinutes() == time) {
                throw new BookingConflictException("Time slot already booked by "
                        + other.getClient().getName() + " (#" + other.getId() + ").");
            }
        }
    }

    public Appointment add(Person client, String service, String date, int time, String status)
            throws BookingConflictException, InvalidInputException {
        if (count >= MAX) {
            throw new InvalidInputException("Appointment list is full.");
        }
        checkConflict(-1, date, time, status);
        Appointment a = new Appointment(nextId++, client, service, date, time, status);
        list[count++] = a;
        return a;
    }

    // Used when loading from the file: keeps the saved id
    public void addLoaded(Appointment a) throws InvalidInputException {
        if (count >= MAX) {
            throw new InvalidInputException("Appointment list is full.");
        }
        list[count++] = a;
        if (a.getId() >= nextId) {
            nextId = a.getId() + 1;
        }
    }

    public void update(Appointment target, Person client, String service,
                       String date, int time, String status) throws BookingConflictException {
        checkConflict(target.getId(), date, time, status);
        target.setDetails(client, service, date, time, status);
    }

    public void delete(int id) {
        for (int i = 0; i < count; i++) {
            if (list[i].getId() == id) {
                // shift the remaining items left
                for (int j = i; j < count - 1; j++) {
                    list[j] = list[j + 1];
                }
                list[count - 1] = null;
                count--;
                return;
            }
        }
    }
}

// =====================================================================
// MAIN WINDOW (GUI)
// =====================================================================
public class AppointmentSystem extends JFrame {

    private static final String[] SERVICES = {
            "General Medicine", "Pediatrics", "Cardiology", "Dermatology",
            "Obstetrics & Gynecology", "Orthopedics", "Ophthalmology",
            "Dentistry", "Laboratory Test", "Vaccination"};
    private static final String[] STATUSES = {"Scheduled", "Completed", "Cancelled"};
    private static final String DATA_FILE = "appointments.txt";

    private final AppointmentManager manager = new AppointmentManager();
    private int[] displayed = new int[0];   // manager indexes of the rows being shown
    private Appointment selected = null;

    // UI components
    private final JTextField clientField = new JTextField(15);
    private final JTextField contactField = new JTextField(15);
    private final JComboBox<String> serviceBox = new JComboBox<>(SERVICES);
    private final JTextField dateField = new JTextField(LocalDate.now().toString(), 10);
    private final JComboBox<String> timeBox = new JComboBox<>(TimeUtil.buildSlots());
    private final JComboBox<String> statusBox = new JComboBox<>(STATUSES);

    private final JTextField searchField = new JTextField(15);
    private final JComboBox<String> filterBox =
            new JComboBox<>(new String[]{"All", "Scheduled", "Completed", "Cancelled"});

    private final DefaultTableModel tableModel = new DefaultTableModel(
            new String[]{"ID", "Client", "Contact", "Service", "Date", "Time", "Status"}, 0) {
        @Override
        public boolean isCellEditable(int row, int col) { return false; }
    };
    private final JTable table = new JTable(tableModel);
    private final JLabel statusBar = new JLabel(" ");

    public AppointmentSystem() {
        super("Appointment System");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(900, 560);
        setLocationRelativeTo(null);
        setLayout(new BorderLayout(8, 8));
        ((JComponent) getContentPane()).setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));

        add(buildFormPanel(), BorderLayout.NORTH);
        add(buildTablePanel(), BorderLayout.CENTER);
        add(statusBar, BorderLayout.SOUTH);

        loadData();
        refreshTable();
    }

    // ---------- Button handler (one class, switch on the command) ----------
    private class ButtonHandler implements ActionListener {
        @Override
        public void actionPerformed(ActionEvent e) {
            String command = e.getActionCommand();
            switch (command) {
                case "Add":    addAppointment();    break;
                case "Update": updateAppointment(); break;
                case "Delete": deleteAppointment(); break;
                case "Clear":  clearForm();         break;
                case "Save":   saveData();          break;
                default:       break;
            }
        }
    }

    // ---------- UI building ----------
    private JPanel buildFormPanel() {
        JPanel panel = new JPanel(new GridBagLayout());
        panel.setBorder(BorderFactory.createTitledBorder("Appointment Details"));
        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(4, 6, 4, 6);
        g.anchor = GridBagConstraints.WEST;

        addRow(panel, g, 0, 0, "Client Name:", clientField);
        addRow(panel, g, 0, 2, "Contact No.:", contactField);
        addRow(panel, g, 1, 0, "Service:", serviceBox);
        addRow(panel, g, 1, 2, "Date (yyyy-MM-dd):", dateField);
        addRow(panel, g, 2, 0, "Time:", timeBox);
        addRow(panel, g, 2, 2, "Status:", statusBox);

        String[] names = {"Add", "Update", "Delete", "Clear", "Save"};
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 0));
        ButtonHandler handler = new ButtonHandler();
        for (int i = 0; i < names.length; i++) {
            JButton b = new JButton(names[i]);
            b.setActionCommand(names[i]);
            b.addActionListener(handler);
            buttons.add(b);
        }

        g.gridx = 0;
        g.gridy = 3;
        g.gridwidth = 4;
        g.anchor = GridBagConstraints.CENTER;
        panel.add(buttons, g);
        return panel;
    }

    private void addRow(JPanel p, GridBagConstraints g, int row, int col,
                        String label, JComponent field) {
        g.gridwidth = 1;
        g.gridy = row;
        g.gridx = col;
        p.add(new JLabel(label), g);
        g.gridx = col + 1;
        p.add(field, g);
    }

    private JPanel buildTablePanel() {
        JPanel panel = new JPanel(new BorderLayout(4, 4));

        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        top.add(new JLabel("Search:"));
        top.add(searchField);
        top.add(new JLabel("Status:"));
        top.add(filterBox);
        panel.add(top, BorderLayout.NORTH);

        searchField.addKeyListener(new KeyAdapter() {
            @Override
            public void keyReleased(KeyEvent e) { refreshTable(); }
        });
        filterBox.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) { refreshTable(); }
        });

        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setRowHeight(24);
        table.getSelectionModel().addListSelectionListener(new ListSelectionListener() {
            @Override
            public void valueChanged(ListSelectionEvent e) {
                if (!e.getValueIsAdjusting()) {
                    onRowSelected();
                }
            }
        });
        panel.add(new JScrollPane(table), BorderLayout.CENTER);
        return panel;
    }

    // ---------- Actions (exception handling happens here) ----------
    private void addAppointment() {
        try {
            String client = clientField.getText().trim().replace("|", " ");
            String contact = contactField.getText().trim().replace("|", " ");
            String date = dateField.getText().trim();

            Validator.checkName(client);
            Validator.checkContact(contact);
            Validator.checkDate(date);
            Validator.checkNotPast(date);

            Appointment a = manager.add(new Client(client, contact),
                    (String) serviceBox.getSelectedItem(), date,
                    selectedTime(), (String) statusBox.getSelectedItem());

            refreshTable();
            clearForm();
            setStatus("Appointment #" + a.getId() + " added.");
        } catch (InvalidInputException | BookingConflictException ex) {
            error(ex.getMessage());
        }
    }

    private void updateAppointment() {
        if (selected == null) {
            error("Select an appointment from the table first.");
            return;
        }
        try {
            String client = clientField.getText().trim().replace("|", " ");
            String contact = contactField.getText().trim().replace("|", " ");
            String date = dateField.getText().trim();

            Validator.checkName(client);
            Validator.checkContact(contact);
            Validator.checkDate(date);

            manager.update(selected, new Client(client, contact),
                    (String) serviceBox.getSelectedItem(), date,
                    selectedTime(), (String) statusBox.getSelectedItem());

            refreshTable();
            setStatus("Appointment #" + selected.getId() + " updated.");
        } catch (InvalidInputException | BookingConflictException ex) {
            error(ex.getMessage());
        }
    }

    private void deleteAppointment() {
        if (selected == null) {
            error("Select an appointment from the table first.");
            return;
        }
        int choice = JOptionPane.showConfirmDialog(this,
                "Delete appointment #" + selected.getId() + " for "
                        + selected.getClient().getName() + "?",
                "Confirm Delete", JOptionPane.YES_NO_OPTION);
        if (choice != JOptionPane.YES_OPTION) {
            return;
        }
        int id = selected.getId();
        manager.delete(id);
        refreshTable();
        clearForm();
        setStatus("Appointment #" + id + " deleted.");
    }

    private void clearForm() {
        clientField.setText("");
        contactField.setText("");
        serviceBox.setSelectedIndex(0);
        dateField.setText(LocalDate.now().toString());
        timeBox.setSelectedIndex(0);
        statusBox.setSelectedIndex(0);
        selected = null;
        table.clearSelection();
    }

    private void onRowSelected() {
        int row = table.getSelectedRow();
        if (row < 0 || row >= displayed.length) {
            return;
        }
        selected = manager.get(displayed[row]);
        clientField.setText(selected.getClient().getName());
        contactField.setText(selected.getClient().getContact());
        serviceBox.setSelectedItem(selected.getService());
        dateField.setText(selected.getDate());
        timeBox.setSelectedIndex((selected.getTimeMinutes() - TimeUtil.START) / TimeUtil.STEP);
        statusBox.setSelectedItem(selected.getStatus());
    }

    // Converts the chosen time slot into minutes since midnight
    private int selectedTime() {
        return TimeUtil.START + timeBox.getSelectedIndex() * TimeUtil.STEP;
    }

    // ---------- Table (search, filter, sort) ----------
    private boolean matchesSearch(Appointment a, String query) {
        if (query.isEmpty()) {
            return true;
        }
        return a.getClient().getName().toLowerCase().contains(query)
                || a.getClient().getContact().toLowerCase().contains(query)
                || a.getService().toLowerCase().contains(query);
    }

    // true if appointment x should appear before y (earlier date, then earlier time)
    private boolean isEarlier(Appointment x, Appointment y) {
        int byDate = x.getDate().compareTo(y.getDate());
        if (byDate != 0) {
            return byDate < 0;
        }
        return x.getTimeMinutes() < y.getTimeMinutes();
    }

    private void refreshTable() {
        String query = searchField.getText().trim().toLowerCase();
        String filter = (String) filterBox.getSelectedItem();

        // 1. collect matching rows
        int[] found = new int[manager.getCount()];
        int n = 0;
        for (int i = 0; i < manager.getCount(); i++) {
            Appointment a = manager.get(i);
            boolean statusOk = filter.equals("All") || a.getStatus().equals(filter);
            if (statusOk && matchesSearch(a, query)) {
                found[n++] = i;
            }
        }

        // 2. bubble sort by date then time
        for (int i = 0; i < n - 1; i++) {
            for (int j = 0; j < n - 1 - i; j++) {
                if (isEarlier(manager.get(found[j + 1]), manager.get(found[j]))) {
                    int temp = found[j];
                    found[j] = found[j + 1];
                    found[j + 1] = temp;
                }
            }
        }

        // 3. keep only the n rows found
        displayed = new int[n];
        for (int i = 0; i < n; i++) {
            displayed[i] = found[i];
        }

        // 4. fill the table
        tableModel.setRowCount(0);
        for (int i = 0; i < n; i++) {
            Appointment a = manager.get(displayed[i]);
            tableModel.addRow(new Object[]{a.getId(), a.getClient().getName(),
                    a.getClient().getContact(), a.getService(), a.getDate(),
                    a.getTimeLabel(), a.getStatus()});
        }
        setStatus("Showing " + n + " of " + manager.getCount()
                + " appointments  |  Scheduled: " + manager.countByStatus("Scheduled"));
    }

    // ---------- Save / Load (exception handling with files) ----------
    private void saveData() {
        try (PrintWriter writer = new PrintWriter(new FileWriter(DATA_FILE))) {
            for (int i = 0; i < manager.getCount(); i++) {
                writer.println(manager.get(i).toLine());
            }
            setStatus("Saved " + manager.getCount() + " appointment(s) to " + DATA_FILE + ".");
        } catch (IOException ex) {
            error("Could not save data: " + ex.getMessage());
        }
    }

    private void loadData() {
        File file = new File(DATA_FILE);
        if (!file.exists()) {
            return;
        }
        try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
            String line = reader.readLine();
            while (line != null) {
                if (!line.trim().isEmpty()) {
                    manager.addLoaded(Appointment.fromLine(line));
                }
                line = reader.readLine();
            }
        } catch (IOException | InvalidInputException | NumberFormatException ex) {
            error("Could not read saved data: " + ex.getMessage());
        }
    }

    // ---------- Helpers ----------
    private void error(String msg) {
        JOptionPane.showMessageDialog(this, msg, "Error", JOptionPane.ERROR_MESSAGE);
    }

    private void setStatus(String msg) {
        statusBar.setText(" " + msg);
    }

    public static void main(String[] args) {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ex) {
            System.out.println("Using default look and feel.");
        }
        new AppointmentSystem().setVisible(true);
    }
}