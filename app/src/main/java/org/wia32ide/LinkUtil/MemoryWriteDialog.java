// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.LinkUtil;

import java.awt.Dimension;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Window;
import java.awt.event.KeyEvent;
import java.util.Locale;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;

/**
 * Writing a value at an address (like "Write register" in Modbus tools):
 * address, type (dword / word / byte), value and a Set button.
 * The window is modeless: the console and variable polling keep working.
 */
final class MemoryWriteDialog extends JDialog {

    /** Types in drop-down order. */
    enum ValueType {
        DWORD(4), WORD(2), BYTE(1);

        final int size;

        ValueType(int size) {
            this.size = size;
        }

        @Override
        public String toString() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    private final DeviceController device;

    private final JTextField addressField = new JTextField(12);
    private final JComboBox<ValueType> typeComboBox = new JComboBox<>(ValueType.values());
    private final JTextField valueField = new JTextField(12);
    private final JButton setButton = new JButton("Set");
    private final JLabel statusLabel = new JLabel(" ");

    MemoryWriteDialog(Window owner, DeviceController device) {
        super(owner, "Write memory", ModalityType.MODELESS);
        this.device = device;

        JPanel form = new JPanel(new GridBagLayout());
        form.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        addRow(form, 0, "Address:", addressField);
        addRow(form, 1, "Type:", typeComboBox);
        addRow(form, 2, "Value:", valueField);

        addressField.setToolTipText("Decimal or 0xHEX");
        valueField.setToolTipText("Decimal or 0xHEX, may be negative");

        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 1;
        c.gridy = 3;
        c.anchor = GridBagConstraints.EAST;
        c.insets = new Insets(4, 4, 4, 4);
        form.add(setButton, c);

        c.gridx = 0;
        c.gridy = 4;
        c.gridwidth = 2;
        c.fill = GridBagConstraints.HORIZONTAL;
        // fixed width: a long message must not stretch the window
        statusLabel.setPreferredSize(new Dimension(260, 18));
        form.add(statusLabel, c);

        setButton.addActionListener(e -> send());
        getRootPane().setDefaultButton(setButton);   // Enter = Set
        getRootPane().registerKeyboardAction(e -> setVisible(false),
                KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), JComponent.WHEN_IN_FOCUSED_WINDOW);

        setContentPane(form);
        setResizable(false);
        pack();
        setLocationRelativeTo(owner);
    }

    private static void addRow(JPanel form, int row, String title, JComponent field) {
        GridBagConstraints c = new GridBagConstraints();
        c.gridy = row;
        c.insets = new Insets(4, 4, 4, 4);
        c.anchor = GridBagConstraints.WEST;
        form.add(new JLabel(title), c);
        c.gridx = 1;
        c.weightx = 1;
        c.fill = GridBagConstraints.HORIZONTAL;
        form.add(field, c);
    }

    private void send() {
        final int address;
        final byte[] data;
        ValueType type = (ValueType) typeComboBox.getSelectedItem();
        try {
            address = parseAddress(addressField.getText());
            data = encodeValue(type, valueField.getText());
        } catch (IllegalArgumentException ex) {
            showStatus(ex.getMessage());
            return;
        }
        if (!device.isConnected()) {
            showStatus("COM port is not connected");
            return;
        }
        String target = type + " @0x" + Integer.toHexString(address).toUpperCase(Locale.ROOT);
        showStatus("Writing " + target + "...");
        setButton.setEnabled(false);                   // do not queue repeated writes
        device.writeMemory(address, data).thenAccept(ok -> SwingUtilities.invokeLater(() -> {
            setButton.setEnabled(true);
            showStatus(ok ? "OK: " + target + " written" : "Write failed (see console)");
        }));
    }

    private void showStatus(String message) {
        statusLabel.setText(message);
        statusLabel.setToolTipText(message);
    }

    /** Address 0..0xFFFFFFFF: decimal or 0xHEX. */
    static int parseAddress(String text) {
        long v = parseNumber(text, "address");
        if (v < 0 || v > 0xFFFF_FFFFL) {
            throw new IllegalArgumentException("Address must be 0..0xFFFFFFFF");
        }
        return (int) v;
    }

    /**
     * Value to bytes. The most significant byte is at the lowest address, the same way
     * SymbolMemory.apply reads and the FBD variables window writes.
     */
    static byte[] encodeValue(ValueType type, String text) {
        long v = parseNumber(text, "value");
        int bits = type.size * 8;
        long min = -(1L << (bits - 1));
        long max = (1L << bits) - 1;
        if (v < min || v > max) {
            throw new IllegalArgumentException(type + " range is " + min + ".." + max);
        }
        byte[] out = new byte[type.size];
        for (int k = 0; k < type.size; k++) {
            out[k] = (byte) (v >>> (8 * (type.size - 1 - k)));
        }
        return out;
    }

    private static long parseNumber(String text, String what) {
        String t = text == null ? "" : text.trim();
        if (t.isEmpty()) {
            throw new IllegalArgumentException("Enter " + what);
        }
        boolean negative = t.startsWith("-");
        String body = negative ? t.substring(1) : t;
        int radix = 10;
        if (body.startsWith("0x") || body.startsWith("0X")) {
            body = body.substring(2);
            radix = 16;
        }
        // a second sign ("--5", "0x-5") is not allowed
        if (!body.isEmpty() && Character.digit(body.charAt(0), radix) >= 0) {
            try {
                long v = Long.parseLong(body, radix);
                return negative ? -v : v;
            } catch (NumberFormatException ignored) {
                // message below
            }
        }
        throw new IllegalArgumentException("Invalid " + what + ": " + t);
    }
}
