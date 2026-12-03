import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.io.*;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Mini Appointment System (Java Swing)
 * Features: add / update / delete, search, status filter,
 * double-booking detection, input validation, and auto-save to a file.
 *
 * Compile: javac AppointmentSystem.java
 * Run:     java AppointmentSystem
 */
public class AppointmentSystem extends JFrame {

    // ---------- Model ----------
    static class Appointment {
        int id;
        String client, contact, service, status;
        LocalDate date;
        LocalTime time;

        Appointment(int id, String client, String contact, String service,
                    LocalDate date, LocalTime time, String status) {
            this.id = id;
            this.client = client;
            this.contact = contact;
            this.service = service;
            this.date = date;
            this.time = time;
            this.status = status;
        }

        String toLine() {
            return String.join("|", String.valueOf(id), client, contact, service,
                    date.toString(), time.toString(), status);
        }

        static Appointment fromLine(String line) {
            String[] p = line.split("\\|", -1);
            return new Appointment(Integer.parseInt(p[0]), p[1], p[2], p[3],
                    LocalDate.parse(p[4]), LocalTime.parse(p[5]), p[6]);
        }
    }

    // ---------- Data ----------
    private static final String DATA_FILE = "appointments.txt";
    private static final String[] SERVICES = {
            "General Medicine", "Pediatrics", "Cardiology", "Dermatology",
            "Obstetrics & Gynecology", "Orthopedics", "Ophthalmology",
            "Dentistry", "Laboratory Test", "Vaccination"};
    // 12-hour display format (e.g. 9:30 AM, 2:00 PM). Data file still stores 24-hour ISO time.
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH);
    private static final String[] STATUSES = {"Scheduled", "Completed", "Cancelled"};

    private final List<Appointment> appointments = new ArrayList<>();
    private final List<Appointment> displayed = new ArrayList<>();
    private int nextId = 1;

    // ---------- UI components ----------
    private final JTextField clientField = new JTextField(15);
    private final JTextField contactField = new JTextField(15);
    private final JComboBox<String> serviceBox = new JComboBox<>(SERVICES);
    private final JTextField dateField = new JTextField(LocalDate.now().toString(), 10);
    private final JComboBox<String> timeBox = new JComboBox<>(buildTimeSlots());
    private final JComboBox<String> statusBox = new JComboBox<>(STATUSES);

    private final JTextField searchField = new JTextField(15);
    private final JComboBox<String> filterBox = new JComboBox<>(new String[]{"All", "Scheduled", "Completed", "Cancelled"});

    private final DefaultTableModel tableModel = new DefaultTableModel(
            new String[]{"ID", "Client", "Contact", "Service", "Date", "Time", "Status"}, 0) {
        @Override public boolean isCellEditable(int r, int c) { return false; }
    };
    private final JTable table = new JTable(tableModel);
    private final JLabel statusBar = new JLabel(" ");

    private Appointment selected = null;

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

        JButton addBtn = new JButton("Add");
        JButton updateBtn = new JButton("Update");
        JButton deleteBtn = new JButton("Delete");
        JButton clearBtn = new JButton("Clear");

        addBtn.addActionListener(e -> addAppointment());
        updateBtn.addActionListener(e -> updateAppointment());
        deleteBtn.addActionListener(e -> deleteAppointment());
        clearBtn.addActionListener(e -> clearForm());

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 0));
        buttons.add(addBtn);
        buttons.add(updateBtn);
        buttons.add(deleteBtn);
        buttons.add(clearBtn);

        g.gridx = 0; g.gridy = 3; g.gridwidth = 4; g.anchor = GridBagConstraints.CENTER;
        panel.add(buttons, g);
        return panel;
    }

    private void addRow(JPanel p, GridBagConstraints g, int row, int col, String label, JComponent field) {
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

        searchField.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            public void insertUpdate(javax.swing.event.DocumentEvent e) { refreshTable(); }
            public void removeUpdate(javax.swing.event.DocumentEvent e) { refreshTable(); }
            public void changedUpdate(javax.swing.event.DocumentEvent e) { refreshTable(); }
        });
        filterBox.addActionListener(e -> refreshTable());

        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setRowHeight(24);
        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) onRowSelected();
        });
        panel.add(new JScrollPane(table), BorderLayout.CENTER);
        return panel;
    }

    private static String[] buildTimeSlots() {
        List<String> slots = new ArrayList<>();
        for (LocalTime t = LocalTime.of(8, 0); !t.isAfter(LocalTime.of(17, 30)); t = t.plusMinutes(30)) {
            slots.add(t.format(TIME_FMT));
        }
        return slots.toArray(new String[0]);
    }

    // ---------- Actions ----------
    private void addAppointment() {
        Appointment a = readForm(-1);
        if (a == null) return;
        if (a.date.isBefore(LocalDate.now())) {
            error("Date cannot be in the past.");
            return;
        }
        if (hasConflict(a)) return;
        a.id = nextId++;
        appointments.add(a);
        saveData();
        refreshTable();
        clearForm();
        setStatus("Appointment #" + a.id + " added.");
    }

    private void updateAppointment() {
        if (selected == null) {
            error("Select an appointment from the table first.");
            return;
        }
        Appointment a = readForm(selected.id);
        if (a == null) return;
        if (hasConflict(a)) return;
        selected.client = a.client;
        selected.contact = a.contact;
        selected.service = a.service;
        selected.date = a.date;
        selected.time = a.time;
        selected.status = a.status;
        saveData();
        refreshTable();
        setStatus("Appointment #" + selected.id + " updated.");
    }

    private void deleteAppointment() {
        if (selected == null) {
            error("Select an appointment from the table first.");
            return;
        }
        int choice = JOptionPane.showConfirmDialog(this,
                "Delete appointment #" + selected.id + " for " + selected.client + "?",
                "Confirm Delete", JOptionPane.YES_NO_OPTION);
        if (choice != JOptionPane.YES_OPTION) return;
        int id = selected.id;
        appointments.remove(selected);
        saveData();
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
        if (row < 0 || row >= displayed.size()) return;
        selected = displayed.get(row);
        clientField.setText(selected.client);
        contactField.setText(selected.contact);
        serviceBox.setSelectedItem(selected.service);
        dateField.setText(selected.date.toString());
        timeBox.setSelectedItem(selected.time.format(TIME_FMT));
        statusBox.setSelectedItem(selected.status);
    }

    // ---------- Validation ----------
    private Appointment readForm(int id) {
        String client = clientField.getText().trim().replace("|", " ");
        String contact = contactField.getText().trim().replace("|", " ");
        if (client.isEmpty()) { error("Client name is required."); return null; }
        if (!contact.matches("[0-9+\\-() ]{7,15}")) {
            error("Enter a valid contact number (7-15 digits).");
            return null;
        }
        LocalDate date;
        try {
            date = LocalDate.parse(dateField.getText().trim());
        } catch (DateTimeParseException ex) {
            error("Date must be in yyyy-MM-dd format (e.g. 2026-12-15).");
            return null;
        }
        LocalTime time = LocalTime.parse((String) timeBox.getSelectedItem(), TIME_FMT);
        return new Appointment(id, client, contact, (String) serviceBox.getSelectedItem(),
                date, time, (String) statusBox.getSelectedItem());
    }

    /** Returns true (and shows an error) if another active appointment uses the same slot. */
    private boolean hasConflict(Appointment a) {
        if (a.status.equals("Cancelled")) return false;
        for (Appointment other : appointments) {
            if (other.id != a.id && !other.status.equals("Cancelled")
                    && other.date.equals(a.date) && other.time.equals(a.time)) {
                error("Time slot already booked by " + other.client + " (#" + other.id + ").");
                return true;
            }
        }
        return false;
    }

    // ---------- Table ----------
    private void refreshTable() {
        String q = searchField.getText().trim().toLowerCase();
        String filter = (String) filterBox.getSelectedItem();

        displayed.clear();
        appointments.stream()
                .filter(a -> filter.equals("All") || a.status.equals(filter))
                .filter(a -> q.isEmpty() || a.client.toLowerCase().contains(q)
                        || a.contact.toLowerCase().contains(q) || a.service.toLowerCase().contains(q))
                .sorted(Comparator.comparing((Appointment a) -> a.date).thenComparing(a -> a.time))
                .forEach(displayed::add);

        tableModel.setRowCount(0);
        for (Appointment a : displayed) {
            tableModel.addRow(new Object[]{a.id, a.client, a.contact, a.service, a.date, a.time.format(TIME_FMT), a.status});
        }
        long scheduled = appointments.stream().filter(a -> a.status.equals("Scheduled")).count();
        setStatus("Showing " + displayed.size() + " of " + appointments.size()
                + " appointments  |  Scheduled: " + scheduled);
    }

    // ---------- Persistence ----------
    private void saveData() {
        try (PrintWriter w = new PrintWriter(new FileWriter(DATA_FILE))) {
            for (Appointment a : appointments) w.println(a.toLine());
        } catch (IOException e) {
            error("Could not save data: " + e.getMessage());
        }
    }

    private void loadData() {
        File f = new File(DATA_FILE);
        if (!f.exists()) return;
        try (BufferedReader r = new BufferedReader(new FileReader(f))) {
            String line;
            while ((line = r.readLine()) != null) {
                if (line.isBlank()) continue;
                Appointment a = Appointment.fromLine(line);
                appointments.add(a);
                nextId = Math.max(nextId, a.id + 1);
            }
        } catch (IOException | RuntimeException e) {
            error("Could not read saved data: " + e.getMessage());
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
        Font base = new Font("Segoe UI", Font.PLAIN, 14);
for (Object key : UIManager.getDefaults().keySet()) {
    if (UIManager.get(key) instanceof Font) UIManager.put(key, base);
}
        SwingUtilities.invokeLater(() -> {
            try { UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName()); }
            catch (Exception ignored) { }
            new AppointmentSystem().setVisible(true);
        });
    }
}