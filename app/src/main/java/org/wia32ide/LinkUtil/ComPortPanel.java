// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.LinkUtil;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.Insets;
import java.io.File;
import java.nio.file.Path;
import java.util.List;
import java.util.prefs.Preferences;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.SwingUtilities;
import javax.swing.text.BadLocationException;

import org.wia32ide.GUI.GraphicGUIType;
import org.wia32ide.GUI.IconButton;
import org.wia32ide.GUI.IconFactory;

/**
 * Programmer panel: display and buttons ONLY.
 * All port and protocol work is in {@link DeviceController}; the panel
 * subscribes to its events and moves them to the Swing thread.
 */
public class ComPortPanel extends JPanel {

    private static final int BTN_SIZE = 24;
    private static final int MAX_CONSOLE_LINES = 2000;
    private static final int MAX_POLL_SECONDS = 3600;
    private static final String PREF_POLL_SECONDS = "onlinePollSeconds";

    private final DeviceController device;

    private final JComboBox<String> portComboBox = new JComboBox<>();
    private final IconButton refreshButton = createButton(GraphicGUIType.PORTREFRESH);
    private final IconButton connectButton = createButton(GraphicGUIType.PORTCONNECT);
    private final IconButton programButton = createButton(GraphicGUIType.PORTPROGRAM);
    private final IconButton onlineButton = createButton(GraphicGUIType.PORTONLINE);
    private final IconButton programFileButton = createButton(GraphicGUIType.PORTPROGRAMFILE);
    private final IconButton eraseButton = createButton(GraphicGUIType.ERASEPROG);
    private final IconButton writeMemoryButton = createButton(GraphicGUIType.PORTWRITEMEM);
    private MemoryWriteDialog memoryWriteDialog;   // created on first opening

    private final JTextArea consoleTextArea = new JTextArea();

    /** Controller events come from service threads; everything is moved to the EDT. */
    private final DeviceListener deviceListener = new DeviceListener() {
        @Override
        public void onLog(String line) {
            SwingUtilities.invokeLater(() -> appendToConsole(line));
        }

        @Override
        public void onConsoleClear() {
            SwingUtilities.invokeLater(() -> consoleTextArea.setText(""));
        }

        @Override
        public void onStateChanged() {
            SwingUtilities.invokeLater(ComPortPanel.this::updateControls);
        }

        @Override
        public void onPortsListed(List<ComPortService.PortInfo> ports) {
            SwingUtilities.invokeLater(() -> showPorts(ports));
        }
    };

    public ComPortPanel(DeviceController device) {
        super(new BorderLayout(0, 8));
        this.device = device;
        setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createEtchedBorder(),
                BorderFactory.createEmptyBorder(8, 8, 8, 8)));

        add(buildTopPanel(), BorderLayout.NORTH);
        add(buildConsole(), BorderLayout.CENTER);

        device.addListener(deviceListener);
        updateControls();
        device.refreshPorts();
    }

    // ------------------------------------------------------------ Layout

    private static IconButton createButton(GraphicGUIType type) {
        return new IconButton(type, IconFactory.getIcon(type), 0, 0, 30, 30);
    }

    private JPanel buildTopPanel() {
        JPanel topRow = new JPanel(new BorderLayout(4, 0));
        portComboBox.setPreferredSize(new Dimension(95, BTN_SIZE)); // Was 140, frees 45px

  
         JPanel buttonsPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 2, 0)); // Was 4, frees another 14px
        Dimension btnSize = new Dimension(BTN_SIZE, BTN_SIZE);
        for (JButton btn : new JButton[]{refreshButton, connectButton, programButton,
                onlineButton, programFileButton, eraseButton, writeMemoryButton}) {
            btn.setPreferredSize(btnSize);
            btn.setMinimumSize(btnSize);
            btn.setMaximumSize(btnSize);
            btn.setMargin(new Insets(0, 0, 0, 0));
            btn.setFont(btn.getFont().deriveFont(Font.PLAIN, 10f));
            buttonsPanel.add(btn);
        }

        refreshButton.setToolTipText("Update COM ports list");
        refreshButton.addActionListener(e -> device.refreshPorts());

        connectButton.addActionListener(e -> {
            if (device.isConnected()) {
                device.disconnect();
            } else {
                device.connect(selectedPort());
            }
        });

        programButton.setToolTipText("Program");
        programButton.addActionListener(e -> device.program(selectedPort()));

        onlineButton.setToolTipText("Poll variables of the build from the device");
        onlineButton.addActionListener(e -> device.toggleOnline(selectedPort()));

        programFileButton.setToolTipText("Program from file (.bin / .wia)");
        programFileButton.addActionListener(e -> programFromFile());

        eraseButton.setToolTipText("Erase program from device Flash");
        eraseButton.addActionListener(e -> eraseProgram());

        writeMemoryButton.setToolTipText("Write variable by address");
        writeMemoryButton.addActionListener(e -> showMemoryWriteDialog());


        topRow.add(portComboBox, BorderLayout.WEST);
        topRow.add(buttonsPanel, BorderLayout.CENTER);
        topRow.add(buildPollPeriodRow(), BorderLayout.SOUTH);
        return topRow;
    }

    /** Selector of the online polling period, 1 second or more; remembered between runs. */
    private JPanel buildPollPeriodRow() {
        int saved = Math.max(1, Math.min(MAX_POLL_SECONDS, PREFS.getInt(PREF_POLL_SECONDS, 5)));
        JSpinner spinner = new JSpinner(new SpinnerNumberModel(saved, 1, MAX_POLL_SECONDS, 1));
        spinner.setToolTipText("How often Online requests variables from the device");
        device.setOnlinePeriod(saved);
        spinner.addChangeListener(e -> {
            int seconds = (Integer) spinner.getValue();
            PREFS.putInt(PREF_POLL_SECONDS, seconds);
            device.setOnlinePeriod(seconds);
        });

        JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 4));
        row.add(new JLabel("Poll every"));
        row.add(spinner);
        row.add(new JLabel("s"));
        return row;
    }

    private JScrollPane buildConsole() {
        consoleTextArea.setEditable(false);
        consoleTextArea.setLineWrap(true);
        consoleTextArea.setFont(new Font("Monospaced", Font.PLAIN, 12));
        consoleTextArea.setBackground(Color.DARK_GRAY);
        consoleTextArea.setForeground(Color.WHITE);

        JScrollPane sp = new JScrollPane(consoleTextArea);
        sp.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_ALWAYS);
        sp.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        sp.setBorder(BorderFactory.createTitledBorder("Console"));
        return sp;
    }

    // ------------------------------------------------------------ Erase program

    /** Erases the program from device Flash; irreversible, hence the confirmation. */
    private void eraseProgram() {
        int answer = JOptionPane.showConfirmDialog(this,
                "Erase the program from the device Flash?\nThe device will stop running it, and it will not start after power-up.",
                "Erase program", JOptionPane.OK_CANCEL_OPTION, JOptionPane.WARNING_MESSAGE);
        if (answer != JOptionPane.OK_OPTION) {
            return;
        }
        device.eraseProgram(selectedPort());
    }

    // ------------------------------------------------------------ Write by address

    /** One window per panel: pressing again raises it and the entered values are kept. */
    private void showMemoryWriteDialog() {
        if (memoryWriteDialog == null) {
            memoryWriteDialog = new MemoryWriteDialog(SwingUtilities.getWindowAncestor(this), device);
        }
        memoryWriteDialog.setVisible(true);
        memoryWriteDialog.toFront();
    }

    // ------------------------------------------------------------ Program from file

    private static final Preferences PREFS = Preferences.userNodeForPackage(ComPortPanel.class);
    private static final String PREF_LAST_DIR = "lastFirmwareDir";

    /** Choosing an external firmware file; for a raw .bin asks for ro_end and ram_need. */
    private void programFromFile() {
        JFileChooser chooser = new JFileChooser(PREFS.get(PREF_LAST_DIR, System.getProperty("user.home")));
        chooser.setDialogTitle("Firmware file");
        chooser.setAcceptAllFileFilterUsed(true);
        chooser.addChoosableFileFilter(new FileNameExtensionFilter("Firmware (*.bin, *.wia)", "bin", "wia"));
        if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        File f = chooser.getSelectedFile();
        PREFS.put(PREF_LAST_DIR, f.getParent() == null ? "" : f.getParent());
        Path path = f.toPath();

        Integer roEnd = null;
        Integer ramNeed = null;
        try {
            if (DeviceController.needsMetadata(path)) {
                long size = f.length();
                if (size == 0) {
                    appendToConsole("ERROR: file is empty");
                    return;
                }
                int[] params = askImageParams((int) Math.min(Integer.MAX_VALUE - 3, size));
                if (params == null) {
                    return;
                }
                roEnd = params[0];
                ramNeed = params[1];
            }
        } catch (java.io.IOException ex) {
            appendToConsole("ERROR: cannot read " + path + ": " + ex.getMessage());
            return;
        }
        device.programFile(selectedPort(), path, roEnd, ramNeed);
    }

    /**
     * Raw image parameters dialog. By default the whole image is read-only (Flash), no RAM needed:
     * third-party firmware is usually built this way.
     *
     * @return {ro_end, ram_need}, or null if the user cancelled or entered invalid values
     */
    private int[] askImageParams(int fileSize) {
        int aligned = (fileSize + 3) & ~3;
        JTextField roField = new JTextField("0x" + Integer.toHexString(aligned).toUpperCase());
        JTextField ramField = new JTextField("0");

        JPanel form = new JPanel(new GridLayout(0, 1, 0, 4));
        form.add(new JLabel("Raw .bin without metadata, size " + fileSize + " bytes."));
        form.add(new JLabel("ro_end (end of Flash area, multiple of 4, decimal or 0xHEX):"));
        form.add(roField);
        form.add(new JLabel("ram_need (RAM to reserve, bytes):"));
        form.add(ramField);

        if (JOptionPane.showConfirmDialog(this, form, "Image parameters",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) {
            return null;
        }
        try {
            long ro = Long.decode(roField.getText().trim());
            long ram = Long.decode(ramField.getText().trim());
            if (ro <= 0 || (ro & 3) != 0 || ro > aligned) {
                appendToConsole("ERROR: ro_end must be >0, a multiple of 4 and <= " + aligned);
                return null;
            }
            if (ram < 0 || ram > Integer.MAX_VALUE) {
                appendToConsole("ERROR: ram_need is out of range");
                return null;
            }
            return new int[] { (int) ro, (int) ram };
        } catch (NumberFormatException ex) {
            appendToConsole("ERROR: invalid number: " + ex.getMessage());
            return null;
        }
    }

    // ------------------------------------------------------------ View updates (EDT only)

    private String selectedPort() {
        return (String) portComboBox.getSelectedItem();
    }

    private void showPorts(List<ComPortService.PortInfo> ports) {
        Object previous = portComboBox.getSelectedItem();
        portComboBox.removeAllItems();
        for (ComPortService.PortInfo p : ports) {
            portComboBox.addItem(p.name());
        }
        if (previous != null) {
            portComboBox.setSelectedItem(previous);
        }
        updateControls();
    }

    private void appendToConsole(String text) {
        consoleTextArea.append(text + "\n");
        trimConsole();
        consoleTextArea.setCaretPosition(consoleTextArea.getDocument().getLength());
    }

    /** The console does not grow without limit (this leaked during online polling and device spam). */
    private void trimConsole() {
        int excess = consoleTextArea.getLineCount() - MAX_CONSOLE_LINES;
        if (excess <= 0) {
            return;
        }
        try {
            int end = consoleTextArea.getLineEndOffset(excess - 1);
            consoleTextArea.getDocument().remove(0, end);
        } catch (BadLocationException ignored) {
            // lines have already changed, trim on the next append
        }
    }

    private void updateControls() {
        boolean connected = device.isConnected();
        DeviceController.Mode mode = device.mode();
        boolean uploading = mode == DeviceController.Mode.UPLOADING;
        boolean online = mode == DeviceController.Mode.ONLINE || mode == DeviceController.Mode.STARTING;
        boolean idle = mode == DeviceController.Mode.IDLE;
        boolean canUse = connected || portComboBox.getItemCount() > 0;

        portComboBox.setEnabled(!connected && !uploading);
        refreshButton.setEnabled(!connected && !uploading);

        connectButton.setEnabled(!uploading);
        connectButton.setToolTipText(connected ? "Disconnect" : "Connect");
        programButton.setEnabled(idle && canUse);
        programFileButton.setEnabled(idle && canUse);
        eraseButton.setEnabled(idle && canUse);
        onlineButton.setToolTipText(online ? "Stop" : "Poll variables of the build from the device");
        onlineButton.setEnabled(!uploading && (online || canUse));
    }

    @Override
    public void removeNotify() {
        if (memoryWriteDialog != null) {
            memoryWriteDialog.setVisible(false);
        }
        super.removeNotify();
    }
}
