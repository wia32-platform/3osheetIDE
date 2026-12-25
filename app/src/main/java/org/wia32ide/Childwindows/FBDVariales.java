// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.Childwindows;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import javax.swing.JButton;
import javax.swing.JCheckBox; // Checkbox
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.SwingConstants;
import javax.swing.JTree;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.DefaultTreeModel;
import javax.swing.tree.TreePath;
import org.wia32ide.System.VarCatalog;
import org.wia32ide.System.VarSources;
import org.wia32ide.System.StartOpenSystem.OS;

import org.wia32ide.App;
import org.wia32ide.FBD.FBD;
import org.wia32ide.LinkUtil.DeviceController;
import org.wia32ide.LinkUtil.DebugBuild.Symbol;
import org.wia32ide.LinkUtil.PacketService;
import org.wia32ide.LDscript.LDInstruction;
import org.wia32ide.LDscript.LDParser;
import org.wia32ide.Project.Task;
import org.wia32ide.Project.VariableCreator;
import org.wia32ide.System.GetCompile;
import org.wia32ide.Windows.MainWindow;
import org.wia32ide.Windows.TabPaint;


public class FBDVariales extends JDialog {
    
    private JTextArea variablesTextArea;
    private FBD fbd;
    private List<JTextField> list;
    private List<JTextField> valueList = new ArrayList<>();
    /** Data type (B / W / R) of every argument; filled only for blocks whose code uses a data type placeholder (%LOAD_DATA_TYPE% / %STORE_DATA_TYPE%). */
    private List<JComboBox<String>> typeList = new ArrayList<>();
    private boolean usesDataType;
    private JLabel statusLabel = new JLabel(" ");
    /** Name field that receives the variable picked in the list (the last one that had the cursor). */
    private JTextField lastNameField;
    private JCheckBox createCheckBox; // Checkbox component
    /** Names offered in the Data tree (project and operating system): they are not created again. */
    private final java.util.Set<String> declaredNames = new java.util.HashSet<>();
    public boolean createObject = false; // Checkbox state
    
    public FBDVariales(JFrame parent, FBD fbd) 
    {
        super(parent, "Vars", true);
        this.fbd=fbd;
        list = new ArrayList<>();
        initializeWindow();
        addComponents();
    }
    
    private void initializeWindow() {
        setSize(980, Math.max(320, (fbd.ld_unit.getInputs().length * 40) + 120)); // Slightly wider to fit the checkbox
        setLocationRelativeTo(getParent());
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
    }
    
    protected void addComponents() {
        JPanel mainPanel = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(2, 2, 2, 2); 
        gbc.fill = GridBagConstraints.HORIZONTAL;
        usesDataType = fbd.ld_unit.usesDataType();
        // the operands as the fields see them: a variadic last parameter shows all its operands, comma separated
      //  List<String> shownOperands = (fbd.instruction == null) ? null : fbd.ld_unit.foldOperands(fbd.instruction.operands);
         List<String> shownOperands = fbd.instruction.operands;

        for (int i = 0; i < fbd.ld_unit.getInputs().length; i++) {
            gbc.gridx = 0;
            gbc.gridy = i;
            gbc.weightx = 0.2;
            JLabel lab = new JLabel(fbd.ld_unit.getInputs()[i]);
            mainPanel.add(lab, gbc);
           
            gbc.gridx = 1;
            gbc.weightx = 0.5;
            JTextField text = new JTextField();
            // fill in the already assigned variable name (operand) so it need not be typed again
            if (shownOperands != null && i < shownOperands.size()) {
                String vl = shownOperands.get(i);
                text.setText(vl);
            }
            mainPanel.add(text, gbc);
            text.addFocusListener(new FocusAdapter() {
                @Override public void focusGained(FocusEvent e) { lastNameField = text; }
            });
            if (i == 0) { lastNameField = text; }

            // Data type of the argument (B/W/R) -> substituted for %LOAD_DATA_TYPE% / %STORE_DATA_TYPE% at compile time
            gbc.gridx = 2;
            gbc.weightx = 0.0;
            JComboBox<String> typeBox = new JComboBox<>(LDInstruction.DATA_TYPES);
            typeBox.setToolTipText("DataType: B - byte, W - word, R - real");
            String savedType = fbd.instruction == null ? "" : fbd.instruction.getOperandType(i);
            typeBox.setSelectedItem(savedType.isEmpty() ? LDInstruction.DEFAULT_DATA_TYPE : savedType);
            typeBox.setVisible(usesDataType);
            if (usesDataType) { mainPanel.add(typeBox, gbc); }
            typeList.add(typeBox);

            // Numeric value (or space-separated bytes) + writing to the device at the symbol address
            gbc.gridx = 3;
            gbc.weightx = 0.3;
            JTextField value = new JTextField();
            value.setHorizontalAlignment(SwingConstants.RIGHT);
            value.setToolTipText("Number (10, -5, 0x1F) or space-separated bytes (AA BB 0C)");
            mainPanel.add(value, gbc);
            valueList.add(value);

            gbc.gridx = 4;
            gbc.weightx = 0.0;
            JButton set = new JButton("Set");
            final JTextField nameField = text;
            set.addActionListener(e -> sendValue(nameField, value));
            mainPanel.add(set, gbc);

            // Add the checkbox only to the first row (index 0)
            if (i == 0) {
                gbc.gridx = 5;
                gbc.weightx = 0.3;
                createCheckBox = new JCheckBox("create");
                mainPanel.add(createCheckBox, gbc);
            }

            list.add(text);
        }

        gbc.gridx = 1;
        gbc.gridy = fbd.ld_unit.getInputs().length+1;
        gbc.weightx = 0.1;
        JButton save = new JButton("Save");
        
        save.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                saveVariables();
            }
        });
        
        mainPanel.add(save, gbc);

        gbc.gridx = 0;
        gbc.gridy = fbd.ld_unit.getInputs().length + 2;
        gbc.gridwidth = 6;
        mainPanel.add(statusLabel, gbc);
        gbc.gridwidth = 1;

        JScrollPane scrollPane = new JScrollPane(mainPanel);
        add(scrollPane, BorderLayout.CENTER);
        add(buildVarsPanel(), BorderLayout.WEST);
    }

    // ------------------------------------------------------------ variables list

    /**
     * Left side: the variables the program can use - the project's variables and the objects of the
     * operating system (e.g. system.emodule_.AI0); structures are expanded into their fields.
     * The sources are the same as in the build, see {@link VarSources}.
     */
    private JPanel buildVarsPanel() {
        org.wia32ide.AppSession session = App.session();
        String types = session.project == null ? "" : session.project.DataTypes;
        String vars  = session.project == null ? "" : session.project.Variables;

        // OS objects are linked with the project's target, exactly like the build does it
        OS os = null;
        String osWarning = null;
        if (session.project != null && session.model != null) {
            try {
                os = VarSources.linkedOs(session.model, session.project, session.projectPath);
            } catch (IOException | RuntimeException e) {
                osWarning = e.getMessage();
                // the target is not available: the data of the OS is still shown, only the places that depend on the device are empty
                try {
                    os = VarSources.osWithoutTarget(session.model, session.project);
                } catch (IOException | RuntimeException e2) {
                    osWarning = e2.getMessage();
                }
            }
        }

        DefaultMutableTreeNode root = new DefaultMutableTreeNode("Variables");
        for (VarSources.Group g : VarSources.groups(session.model, session.userUnits(), os, osWarning, types, vars)) {
            DefaultMutableTreeNode group = new DefaultMutableTreeNode(g.title);
            if (g.warning != null) { group.add(new DefaultMutableTreeNode("(" + g.warning.strip() + ")")); }
            for (VarCatalog.Node n : g.nodes) {
                group.add(toTreeNode(n));
                declaredNames.add(n.path);
            }
            root.add(group);
        }
        JTree tree = new JTree(new DefaultTreeModel(root));
        tree.setRootVisible(false);
        tree.setShowsRootHandles(true);
        tree.setToolTipText("Double click");
        for (int i = 0; i < root.getChildCount(); i++) {
            tree.expandPath(new TreePath(((DefaultMutableTreeNode) root.getChildAt(i)).getPath()));
        }

        tree.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) { insertSelected(tree); }
            }
        });
        tree.addKeyListener(new KeyAdapter() {
            @Override public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_ENTER) { insertSelected(tree); }
            }
        });

        JPanel panel = new JPanel(new BorderLayout(0, 2));
        panel.add(new JLabel("Data"), BorderLayout.NORTH);
        panel.add(new JScrollPane(tree), BorderLayout.CENTER);
        panel.setPreferredSize(new Dimension(280, 100));
        return panel;
    }

    private static DefaultMutableTreeNode toTreeNode(VarCatalog.Node n) {
        DefaultMutableTreeNode tn = new DefaultMutableTreeNode(n);
        for (VarCatalog.Node c : n.children) { tn.add(toTreeNode(c)); }
        return tn;
    }

    private void insertSelected(JTree tree) {
        TreePath tp = tree.getSelectionPath();
        if (tp == null) { return; }
        Object o = ((DefaultMutableTreeNode) tp.getLastPathComponent()).getUserObject();
        if (!(o instanceof VarCatalog.Node) || lastNameField == null) { return; }
        lastNameField.setText(((VarCatalog.Node) o).path);
        lastNameField.requestFocusInWindow();
    }
    
    // ------------------------------------------------------------ Set value

    private void setStatus(String msg) {
        SwingUtilities.invokeLater(() -> statusLabel.setText(msg));
    }

    /** Finds the symbol by variable name and sends the value to the device. */
    private void sendValue(JTextField nameField, JTextField valueField) {
        String name = nameField.getText().trim().replace("#", "");
        if (name.isEmpty()) {
            setStatus("Enter the variable name");
            return;
        }
        final Symbol sm = App.GetSymbol(name);
        if (sm == null) {
            setStatus("Symbol '" + name + "' not found (compile the project first)");
            return;
        }
        final byte[] data;
        try {
            data = encodeValue(sm, valueField.getText());
        } catch (IllegalArgumentException ex) {
            setStatus(ex.getMessage());
            return;
        }
        final DeviceController device = App.device();
        if (!device.isConnected()) {
            setStatus("COM port is not connected (open the programmer panel and press Connect)");
            return;
        }
        setStatus("Sending " + name + " @0x" + Integer.toHexString(sm.Address).toUpperCase() + "...");
        // writeMemory does not block the Swing thread: ACK/NACK arrives in the future
        device.writeMemory(sm.Address, data).thenAccept(ok ->
            setStatus(ok ? "OK: " + name + " written (" + data.length + " bytes)"
                         : "Failed to write " + name + " (see console)"));
    }

    /**
     * Converts the entered text into the bytes to write.
     * Byte order in memory is the same as when reading in SymbolMemory.apply
     * (the most significant byte at the lowest address).
     *
     * - a single number (10, -5, 0x1F) and a symbol of type byte/word/dword/qword/pointer:
     *   the value is split into sm.size bytes;
     * - otherwise (there are spaces/commas or the type is unknown, e.g. an array):
     *   hex bytes as is, in write order (AA BB 0C).
     */
    static byte[] encodeValue(Symbol sm, String text) {
        String t = text == null ? "" : text.trim();
        if (t.isEmpty()) {
            throw new IllegalArgumentException("Enter a value");
        }
        boolean multi = t.matches(".*[\\s,;].*");
        if (!multi && sm.DataType != null && sm.size >= 1 && sm.size <= 8) {
            long v;
            try {
                String low = t.toLowerCase();
                if (low.startsWith("0x")) {
                    v = Long.parseUnsignedLong(low.substring(2), 16);
                } else if (low.startsWith("-0x")) {
                    v = -Long.parseUnsignedLong(low.substring(3), 16);
                } else {
                    v = Long.parseLong(t);
                }
            } catch (NumberFormatException ex) {
                throw new IllegalArgumentException("Not a number: " + t);
            }
            if (sm.size < 8) {
                int bits = sm.size * 8;
                long max = (1L << bits) - 1;
                long min = -(1L << (bits - 1));
                if (v < min || v > max) {
                    throw new IllegalArgumentException("The value does not fit into " + sm.size + " bytes");
                }
            }
            byte[] out = new byte[sm.size];
            for (int k = 0; k < sm.size; k++) {
                out[k] = (byte) (v >>> (8 * (sm.size - 1 - k)));
            }
            return out;
        }
        String[] tok = t.split("[\\s,;]+");
        if (tok.length > PacketService.PAYLOAD_SIZE) {
            throw new IllegalArgumentException("At most " + PacketService.PAYLOAD_SIZE + " bytes");
        }
        if (sm.size > 0 && tok.length > sm.size) {
            throw new IllegalArgumentException("The variable takes " + sm.size + " bytes, " + tok.length + " given");
        }
        byte[] out = new byte[tok.length];
        for (int i = 0; i < tok.length; i++) {
            String h = tok[i].toLowerCase().startsWith("0x") ? tok[i].substring(2) : tok[i];
            try {
                int b = Integer.parseInt(h, 16);
                if (b < 0 || b > 0xFF) throw new NumberFormatException();
                out[i] = (byte) b;
            } catch (NumberFormatException ex) {
                throw new IllegalArgumentException("Invalid byte: " + tok[i]);
            }
        }
        return out;
    }

    /** "create": declares the new names of this block in the global variables of the project. */
    private void createVariables(List<String> operands, List<String> types) {
        List<String> lines = VariableCreator.declarations(fbd.ld_unit, operands, types, declaredNames);
        if (lines.isEmpty()) {
            return;
        }
        String vars = App.session().project.Variables == null ? "" : App.session().project.Variables;
        if (!vars.isEmpty() && !vars.endsWith("\n")) {
            vars += "\n";
        }
        App.session().project.Variables = vars + String.join("\n", lines) + "\n";
    }

    private void saveVariables() 
    {   

         if (createCheckBox != null) {
             createObject = createCheckBox.isSelected();
         }

         Task task = App.session().currentTask();
         if (task == null) { return; }
         List<String> operands = new ArrayList<>();
        List<String> types = new ArrayList<>();

        for (int i = 0; i < list.size(); i++) 
        { 
             String vr = list.get(i).getText();
             operands.add(vr);  
             // type is stored only for blocks that use a data type placeholder
             types.add(usesDataType ? String.valueOf(typeList.get(i).getSelectedItem()) : "");
        }

        LDInstruction getselect = App.session().selectedFbdStart.instruction;
        getselect.operands=operands;
        getselect.setOperandTypes(types);
        // operands were changed on the instruction object: regenerate the text from the blocks
        task.updateProgram(task.buildProgramText());
        if (createObject) {
            createVariables(operands, types);
        }
        dispose();
    }
}