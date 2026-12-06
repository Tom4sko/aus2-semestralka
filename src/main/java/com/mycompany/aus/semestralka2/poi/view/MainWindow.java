
package com.mycompany.aus.semestralka2.poi.view;

import com.mycompany.aus.semestralka2.poi.model.POI;

import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.io.File;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

public class MainWindow extends JFrame {

    private static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm:ss");

    private DefaultTableModel tableModel;
    private JTable table;

    private JButton addButton;
    private JButton findButton;
    private JButton findByIdButton;
    private JButton editButton;
    private JButton deleteButton;
    private JButton clearFilterButton;
    private JButton exportButton;
    private JButton importButton;

    private JLabel statusLabel;

    private MapPanel mapPanel;

    public MainWindow() {
        setTitle("POI Manager");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);

        setSize(1400, 850);
        setMinimumSize(new Dimension(1000, 650));
        setLocationRelativeTo(null);

        setLayout(new BorderLayout());

        add(createHeader(), BorderLayout.NORTH);
        add(createSidebar(), BorderLayout.WEST);
        add(createMainContent(), BorderLayout.CENTER);
        add(createStatusBar(), BorderLayout.SOUTH);
    }

    private JPanel createHeader() {
        JPanel header = new JPanel(new BorderLayout());

        header.setBackground(new Color(30, 45, 65));
        header.setBorder(BorderFactory.createEmptyBorder(15, 20, 15, 20));

        JLabel title = new JLabel("POI Manager");
        title.setForeground(Color.WHITE);
        title.setFont(new Font("SansSerif", Font.BOLD, 24));

        header.add(title, BorderLayout.WEST);

        JPanel rightPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        rightPanel.setOpaque(false);

        JLabel subtitle = new JLabel("Dynamic Hashing");
        subtitle.setForeground(new Color(190, 205, 220));

        exportButton = new JButton("Export CSV");
        importButton = new JButton("Import CSV");

        exportButton.setFocusPainted(false);
        importButton.setFocusPainted(false);

        rightPanel.add(subtitle);
        rightPanel.add(exportButton);
        rightPanel.add(importButton);

        header.add(rightPanel, BorderLayout.EAST);

        return header;
    }

    private JPanel createSidebar() {
        JPanel sidebar = new JPanel();

        sidebar.setLayout(new BoxLayout(sidebar, BoxLayout.Y_AXIS));
        sidebar.setBackground(new Color(35, 49, 69));
        sidebar.setBorder(BorderFactory.createEmptyBorder(20, 12, 20, 12));
        sidebar.setPreferredSize(new Dimension(210, 0));

        addButton = createSidebarButton("Pridať POI");
        findButton = createSidebarButton("Vyhľadať podľa pozície");
        findByIdButton = createSidebarButton("Vyhľadať podľa ID");
        editButton = createSidebarButton("Upraviť POI");
        deleteButton = createSidebarButton("Vymazať POI");
        clearFilterButton = createSidebarButton("Zrušiť filter");

        sidebar.add(addButton);
        sidebar.add(Box.createVerticalStrut(10));
        sidebar.add(findButton);
        sidebar.add(Box.createVerticalStrut(10));
        sidebar.add(findByIdButton);
        sidebar.add(Box.createVerticalStrut(10));
        sidebar.add(editButton);
        sidebar.add(Box.createVerticalStrut(10));
        sidebar.add(deleteButton);
        sidebar.add(Box.createVerticalStrut(10));
        sidebar.add(clearFilterButton);

        return sidebar;
    }

    private JButton createSidebarButton(String text) {
        JButton button = new JButton(text);

        button.setAlignmentX(Component.CENTER_ALIGNMENT);
        button.setMaximumSize(new Dimension(190, 42));
        button.setPreferredSize(new Dimension(190, 42));
        button.setFocusPainted(false);
        button.setCursor(new Cursor(Cursor.HAND_CURSOR));

        return button;
    }

    private JPanel createMainContent() {
        JPanel content = new JPanel(new BorderLayout(10, 10));

        content.setBackground(new Color(245, 247, 250));
        content.setBorder(BorderFactory.createEmptyBorder(15, 15, 15, 15));

        String[] columns = {
                "ID",
                "Názov",
                "Popis",
                "Latitude",
                "Longitude",
                "Created at",
                "Updated at"
        };

        tableModel = new DefaultTableModel(columns, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };

        table = new JTable(tableModel);

        table.setRowHeight(28);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.getTableHeader().setReorderingAllowed(false);
        table.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);

        table.getColumnModel().getColumn(0).setPreferredWidth(60);
        table.getColumnModel().getColumn(1).setPreferredWidth(130);
        table.getColumnModel().getColumn(2).setPreferredWidth(150);
        table.getColumnModel().getColumn(3).setPreferredWidth(110);
        table.getColumnModel().getColumn(4).setPreferredWidth(110);
        table.getColumnModel().getColumn(5).setPreferredWidth(160);
        table.getColumnModel().getColumn(6).setPreferredWidth(160);

        JScrollPane tableScroll = new JScrollPane(table);
        tableScroll.setBorder(BorderFactory.createTitledBorder("Výsledky"));

        mapPanel = new MapPanel();
        mapPanel.setBorder(BorderFactory.createTitledBorder("Mapa POI"));

        JSplitPane splitPane = new JSplitPane(
                JSplitPane.HORIZONTAL_SPLIT,
                tableScroll,
                mapPanel
        );

        splitPane.setResizeWeight(0.55);
        splitPane.setDividerLocation(650);

        content.add(splitPane, BorderLayout.CENTER);

        return content;
    }

    private JPanel createStatusBar() {
        JPanel status = new JPanel(new FlowLayout(FlowLayout.LEFT));

        status.setBackground(new Color(235, 239, 245));

        statusLabel = new JLabel("Pripravený");
        status.add(statusLabel);

        return status;
    }

    public File chooseCsvFile(boolean save) {
        JFileChooser chooser = new JFileChooser();

        chooser.setFileFilter(
                new FileNameExtensionFilter("CSV súbory (*.csv)", "csv")
        );

        chooser.setDialogTitle(save ? "Exportovať POI do CSV" : "Importovať POI z CSV");

        int result = save
                ? chooser.showSaveDialog(this)
                : chooser.showOpenDialog(this);

        if (result != JFileChooser.APPROVE_OPTION) {
            return null;
        }

        File file = chooser.getSelectedFile();

        if (save && !file.getName().toLowerCase(Locale.ROOT).endsWith(".csv")) {
            file = new File(file.getAbsolutePath() + ".csv");
        }

        if (!save && !file.isFile()) {
            showError("Vybraný súbor neexistuje.");
            return null;
        }

        if (save && file.exists()) {
            int overwrite = JOptionPane.showConfirmDialog(
                    this,
                    "Súbor už existuje. Chcete ho prepísať?",
                    "Potvrdenie exportu",
                    JOptionPane.YES_NO_OPTION
            );

            if (overwrite != JOptionPane.YES_OPTION) {
                return null;
            }
        }

        return file;
    }

    public void displayPOIs(List<POI> pois) {
        tableModel.setRowCount(0);

        for (POI poi : pois) {
            tableModel.addRow(new Object[]{
                    poi.getKey(),
                    poi.getName(),
                    poi.getDescription(),
                    String.format(Locale.US, "%.5f", poi.getLatitude()),
                    String.format(Locale.US, "%.5f", poi.getLongitude()),
                    poi.getCreatedAt().format(DATE_FORMAT),
                    poi.getUpdatedAt().format(DATE_FORMAT)
            });
        }

        mapPanel.displayPOIs(pois);

        statusLabel.setText("Zobrazených POI: " + pois.size());
    }

    public String showAddDialog() {
        JTextField nameField = new JTextField();
        JTextField descriptionField = new JTextField();
        JTextField latitudeField = new JTextField();
        JTextField longitudeField = new JTextField();

        JPanel panel = new JPanel(new GridLayout(0, 2, 8, 8));

        panel.add(new JLabel("Názov:"));
        panel.add(nameField);

        panel.add(new JLabel("Popis:"));
        panel.add(descriptionField);

        panel.add(new JLabel("Latitude:"));
        panel.add(latitudeField);

        panel.add(new JLabel("Longitude:"));
        panel.add(longitudeField);

        int result = JOptionPane.showConfirmDialog(
                this,
                panel,
                "Pridať nový POI",
                JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.PLAIN_MESSAGE
        );

        if (result != JOptionPane.OK_OPTION) {
            return null;
        }

        return nameField.getText().trim() + ";"
                + descriptionField.getText().trim() + ";"
                + latitudeField.getText().trim() + ";"
                + longitudeField.getText().trim();
    }

    public String showPositionDialog() {
        JTextField latitudeField = new JTextField();
        JTextField longitudeField = new JTextField();

        JPanel panel = new JPanel(new GridLayout(0, 2, 8, 8));

        panel.add(new JLabel("Latitude:"));
        panel.add(latitudeField);

        panel.add(new JLabel("Longitude:"));
        panel.add(longitudeField);

        int result = JOptionPane.showConfirmDialog(
                this,
                panel,
                "Vyhľadať POI podľa pozície",
                JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.PLAIN_MESSAGE
        );

        if (result != JOptionPane.OK_OPTION) {
            return null;
        }

        return latitudeField.getText().trim() + ";"
                + longitudeField.getText().trim();
    }

    public String showIdDialog(String title) {
        return JOptionPane.showInputDialog(
                this,
                "Zadajte jedinečný identifikátor POI:",
                title,
                JOptionPane.PLAIN_MESSAGE
        );
    }

    public String[] showEditDialog(POI poi) {
        JTextField nameField = new JTextField(poi.getName());
        JTextField descriptionField = new JTextField(poi.getDescription());

        JPanel panel = new JPanel(new GridLayout(0, 2, 8, 8));

        panel.add(new JLabel("ID:"));
        panel.add(new JLabel(String.valueOf(poi.getId())));

        panel.add(new JLabel("Názov:"));
        panel.add(nameField);

        panel.add(new JLabel("Popis:"));
        panel.add(descriptionField);

        panel.add(new JLabel("Latitude:"));
        panel.add(new JLabel(String.format(Locale.US, "%.5f", poi.getLatitude())));

        panel.add(new JLabel("Longitude:"));
        panel.add(new JLabel(String.format(Locale.US, "%.5f", poi.getLongitude())));

        int result = JOptionPane.showConfirmDialog(
                this,
                panel,
                "Upraviť POI",
                JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.PLAIN_MESSAGE
        );

        if (result != JOptionPane.OK_OPTION) {
            return null;
        }

        return new String[]{
                nameField.getText().trim(),
                descriptionField.getText().trim()
        };
    }

    public Integer getSelectedPOIId() {
        int selectedRow = table.getSelectedRow();

        if (selectedRow == -1) {
            return null;
        }

        int modelRow = table.convertRowIndexToModel(selectedRow);

        return Integer.parseInt(tableModel.getValueAt(modelRow, 0).toString());
    }

    public JButton getAddButton() {
        return addButton;
    }

    public JButton getFindButton() {
        return findButton;
    }

    public JButton getFindByIdButton() {
        return findByIdButton;
    }

    public JButton getEditButton() {
        return editButton;
    }

    public JButton getDeleteButton() {
        return deleteButton;
    }

    public JButton getClearFilterButton() {
        return clearFilterButton;
    }

    public JButton getExportButton() {
        return exportButton;
    }

    public JButton getImportButton() {
        return importButton;
    }

    public void setStatusMessage(String message) {
        statusLabel.setText(message);
    }

    public void showMessage(String message) {
        JOptionPane.showMessageDialog(this, message);
    }

    public void showError(String message) {
        JOptionPane.showMessageDialog(
                this,
                message,
                "Chyba",
                JOptionPane.ERROR_MESSAGE
        );
    }
}
