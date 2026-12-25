// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.CreateFBD;

import java.awt.*;
import java.util.ArrayList;
import java.util.List;
import javax.swing.*;
import javax.swing.event.CellEditorListener;
import javax.swing.event.ChangeEvent;
import javax.swing.table.DefaultTableModel;

public class CodeEditDialog extends JDialog {
    private String DataType;
    private String InParameters;   // one parameter per line
    private String codeText;
    private JTextArea typeArea;
    private JTextArea codeArea;
    private JTable paramTable;
    private DefaultTableModel paramModel;

    public CodeEditDialog(Frame owner, String DataType, String InParameters, String codeText) {
        super(owner, "Edit Variables and Code", false);
        this.DataType = DataType;
        this.InParameters = InParameters;
        this.codeText = codeText;

        initializeDialog();
    }

    public CodeEditDialog(Dialog owner, String DataType, String InParameters, String codeText) {
        super(owner, "Edit Variables and Code", true);
        this.DataType = DataType;
        this.InParameters = InParameters;
        this.codeText = codeText;

        initializeDialog();
    }

    private void initializeDialog() {
        setSize(600, 400);
        setLocationRelativeTo(getOwner());
        setLayout(new BorderLayout());

        typeArea = new JTextArea(DataType, 10, 40);
        codeArea = new JTextArea(codeText, 10, 40);

        JTabbedPane tabs = new JTabbedPane();
        tabs.add("Type", new JScrollPane(typeArea));
        tabs.add("In Parameters", createParamsPanel());
        tabs.add("Code", new JScrollPane(codeArea));

        JButton okButton = new JButton("OK");
        JButton cancelButton = new JButton("Cancel");

        okButton.addActionListener(e -> {
            DataType = typeArea.getText().trim();
            InParameters = collectParams();
            codeText = codeArea.getText().trim();
            dispose();
        });

        cancelButton.addActionListener(e -> dispose());

        JPanel bottomPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        bottomPanel.add(okButton);
        bottomPanel.add(cancelButton);

        add(tabs, BorderLayout.CENTER);
        add(bottomPanel, BorderLayout.SOUTH);
    }

    // ------------------------------------------------------------ parameters

    /** Table with one parameter per row; buttons on the right. "a; b; c" typed into a cell is split into rows. */
    private JPanel createParamsPanel() {
        paramModel = new DefaultTableModel(new Object[] {"Parameter"}, 0);
        paramTable = new JTable(paramModel);
        paramTable.setRowHeight(24);
        paramTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        paramTable.putClientProperty("terminateEditOnFocusLost", Boolean.TRUE);
        fillParams(InParameters);

        // after a cell is edited, split "a; b; c" into separate rows
        paramTable.getDefaultEditor(Object.class).addCellEditorListener(new CellEditorListener() {
            @Override public void editingStopped(ChangeEvent e) {
                SwingUtilities.invokeLater(() -> fillParams(joinParams()));
            }
            @Override public void editingCanceled(ChangeEvent e) { }
        });

        JButton add = new JButton("Add");
        JButton del = new JButton("Delete");
        JButton up = new JButton("\u2191");
        JButton down = new JButton("\u2193");

        add.addActionListener(e -> {
            stopEditing();
            paramModel.addRow(new Object[] {""});
            int row = paramModel.getRowCount() - 1;
            paramTable.setRowSelectionInterval(row, row);
            paramTable.editCellAt(row, 0);
            Component c = paramTable.getEditorComponent();
            if (c != null) c.requestFocusInWindow();
        });
        del.addActionListener(e -> {
            stopEditing();
            int row = paramTable.getSelectedRow();
            if (row < 0) return;
            paramModel.removeRow(row);
            if (paramModel.getRowCount() > 0) {
                int next = Math.min(row, paramModel.getRowCount() - 1);
                paramTable.setRowSelectionInterval(next, next);
            }
        });
        up.addActionListener(e -> moveRow(-1));
        down.addActionListener(e -> moveRow(1));

        JPanel buttons = new JPanel(new GridLayout(0, 1, 0, 5));
        buttons.add(add);
        buttons.add(del);
        buttons.add(up);
        buttons.add(down);
        JPanel side = new JPanel(new BorderLayout());
        side.setBorder(BorderFactory.createEmptyBorder(0, 8, 0, 0));
        side.add(buttons, BorderLayout.NORTH);

        JPanel panel = new JPanel(new BorderLayout());
        panel.setBorder(BorderFactory.createEmptyBorder(6, 6, 6, 6));
        panel.add(new JScrollPane(paramTable), BorderLayout.CENTER);
        panel.add(side, BorderLayout.EAST);
        return panel;
    }

    private void stopEditing() {
        if (paramTable != null && paramTable.isEditing()) {
            paramTable.getCellEditor().stopCellEditing();
        }
    }

    private void moveRow(int delta) {
        stopEditing();
        int row = paramTable.getSelectedRow();
        int to = row + delta;
        if (row < 0 || to < 0 || to >= paramModel.getRowCount()) return;
        paramModel.moveRow(row, row, to);
        paramTable.setRowSelectionInterval(to, to);
    }

    /** Splits text on ';' and line breaks into trimmed, non-empty parameters. */
    static List<String> splitParams(String text) {
        List<String> out = new ArrayList<>();
        if (text == null) return out;
        for (String s : text.split("[;\\r\\n]+")) {
            String t = s.strip();
            if (!t.isEmpty()) out.add(t);
        }
        return out;
    }

    private void fillParams(String text) {
        if (paramModel == null) return;
        paramModel.setRowCount(0);
        for (String p : splitParams(text)) paramModel.addRow(new Object[] {p});
    }

    /** All cells (each may hold several ';'-separated parameters) as one parameter per line. */
    private String joinParams() {
        List<String> all = new ArrayList<>();
        for (int i = 0; i < paramModel.getRowCount(); i++) {
            Object v = paramModel.getValueAt(i, 0);
            all.addAll(splitParams(v == null ? "" : v.toString()));
        }
        return String.join("\n", all);
    }

    private String collectParams() {
        stopEditing();
        return joinParams();
    }

    // ---------------------------------------------------------------- access

    public String getTypeText() {
        return DataType;
    }

    /** Parameters, one per line. */
    public String getVariablesText() {
        return InParameters;
    }

    public String getCodeText() {
        return codeText;
    }

    public void setTypeText(String DataType) {
        this.DataType = DataType;
        if (typeArea != null) {
            typeArea.setText(DataType);
        }
    }

    public void setVariablesText(String variablesText) {
        this.InParameters = variablesText;
        fillParams(variablesText);
    }

    public void setCodeText(String codeText) {
        this.codeText = codeText;
        if (codeArea != null) {
            codeArea.setText(codeText);
        }
    }

    public void showDialog() {
        setVisible(true);
    }
}