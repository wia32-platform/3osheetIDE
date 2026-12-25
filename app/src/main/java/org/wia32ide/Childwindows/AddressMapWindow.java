// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.Childwindows;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Pattern;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.RowFilter;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableRowSorter;

import org.wia32ide.App;
import org.wia32ide.LinkUtil.DebugBuild;

/**
 * The memory map of the last successful build with the Modbus holding registers of every variable,
 * for reading and writing them from a remote device.
 * The WIA32 runtime maps register N to the data bytes [2N] and [2N+1], high byte first.
 */
public class AddressMapWindow extends JDialog {

    private static final String[] COLUMNS = {"Name", "Type", "Size, bytes", "Address", "Address (hex)", "Modbus register", "In the register"};

    public AddressMapWindow(JFrame parent) {
        super(parent, "Address map", true);

        DefaultTableModel model = new DefaultTableModel(COLUMNS, 0) {
            @Override public boolean isCellEditable(int row, int column) { return false; }
            @Override public Class<?> getColumnClass(int c) { return c == 2 || c == 3 ? Long.class : String.class; }
        };
        List<DebugBuild.Symbol> symbols = new ArrayList<>(App.session().symbols());
        symbols.sort(Comparator.comparingLong(s -> s.Address & 0xFFFFFFFFL));
        for (DebugBuild.Symbol s : symbols) {
            if (s.complexid == null) { continue; }
            long address = s.Address & 0xFFFFFFFFL;
            model.addRow(new Object[] {s.complexid, s.Type == null ? "" : s.Type, (long) s.size, address,
                    String.format("0x%04X", address), registers(address, s.size), place(address, s.size)});
        }

        JTable table = new JTable(model);
        TableRowSorter<DefaultTableModel> sorter = new TableRowSorter<>(model);
        sorter.setComparator(4, Comparator.comparingLong((String hex) -> Long.decode(hex)));
        sorter.setComparator(5, Comparator.comparingLong(AddressMapWindow::firstRegister));
        table.setRowSorter(sorter);
        table.getColumnModel().getColumn(0).setPreferredWidth(220);

        JTextField filter = new JTextField(30);
        filter.getDocument().addDocumentListener(new DocumentListener() {
            private void apply() {
                sorter.setRowFilter(RowFilter.regexFilter("(?i)" + Pattern.quote(filter.getText()), 0));
            }
            @Override public void insertUpdate(DocumentEvent e) { apply(); }
            @Override public void removeUpdate(DocumentEvent e) { apply(); }
            @Override public void changedUpdate(DocumentEvent e) { apply(); }
        });

        JButton export = new JButton("Save CSV...");
        export.setEnabled(model.getRowCount() > 0);
        export.addActionListener(e -> saveCsv(model));

        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT));
        top.add(new JLabel("Find name:"));
        top.add(filter);
        top.add(export);

        String note = model.getRowCount() == 0
                ? "<html><b>The map is empty: build the project first.</b></html>"
                : "<html>Map of the last successful build (build again after changing variables).<br>"
                + "Modbus RTU holding registers, numbered from 0; default slave address 1. Read: 03 / 04, write: 06 / 16.<br>"
                + "A register holds 2 bytes: to write one byte, read the register and write it back with the other byte unchanged.<br>"
                + "A 4-byte value takes 2 registers, high word first.</html>";
        JLabel info = new JLabel(note);
        info.setBorder(BorderFactory.createEmptyBorder(6, 8, 8, 8));

        add(top, BorderLayout.NORTH);
        add(new JScrollPane(table), BorderLayout.CENTER);
        add(info, BorderLayout.SOUTH);
        setSize(900, 600);
        setLocationRelativeTo(parent);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
    }

    /** "3" or "3-4": the registers that cover the bytes of the variable; "-" beyond the register range. */
    static String registers(long address, int size) {
        long first = address / 2;
        long last = (address + Math.max(1, size) - 1) / 2;
        if (last > 0xFFFF) { return "-"; }
        return first == last ? Long.toString(first) : first + "-" + last;
    }

    /** Which half of the register a single byte is in; empty for longer variables that start at a register. */
    static String place(long address, int size) {
        if (size == 1) { return address % 2 == 0 ? "high byte" : "low byte"; }
        return address % 2 == 0 ? "" : "starts at low byte";
    }

    private static long firstRegister(String text) {
        return text.equals("-") ? Long.MAX_VALUE : Long.parseLong(text.split("-")[0]);
    }

    private void saveCsv(DefaultTableModel model) {
        JFileChooser chooser = new JFileChooser();
        chooser.setSelectedFile(new File("address_map.csv"));
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) { return; }
        File file = chooser.getSelectedFile();
        if (file.exists() && JOptionPane.showConfirmDialog(this, "Replace " + file.getName() + "?",
                "Save CSV", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) { return; }

        StringBuilder csv = new StringBuilder();
        for (int c = 0; c < COLUMNS.length; c++) { csv.append(c == 0 ? "" : ",").append(quote(COLUMNS[c])); }
        csv.append("\r\n");
        for (int r = 0; r < model.getRowCount(); r++) {
            for (int c = 0; c < COLUMNS.length; c++) { csv.append(c == 0 ? "" : ",").append(quote(model.getValueAt(r, c))); }
            csv.append("\r\n");
        }
        try {
            Files.writeString(file.toPath(), csv, StandardCharsets.UTF_8);
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(this, "Could not save: " + ex.getMessage(), "Save CSV", JOptionPane.ERROR_MESSAGE);
        }
    }

    private static String quote(Object value) {
        return '"' + String.valueOf(value).replace("\"", "\"\"") + '"';
    }
}
