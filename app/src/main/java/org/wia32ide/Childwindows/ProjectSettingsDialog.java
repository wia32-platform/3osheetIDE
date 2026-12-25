// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.Childwindows;

import java.awt.Color;
import java.awt.Frame;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.io.IOException;
import java.nio.file.Paths;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import javax.swing.DefaultListCellRenderer;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.border.EmptyBorder;

import org.wia32ide.App;
import org.wia32ide.Childwindows.BuildDialogs.OsSettingsPanel;
import org.wia32ide.Project.Project;
import org.wia32ide.System.StartOpenSystem.OS;
import org.wia32ide.System.StartOpenSystem.OsCatalog;
import org.wia32ide.System.StartOpenSystem.Target;
import org.wia32ide.System.StartOpenSystem.Targets;

/**
 * Settings of the open project:
 * <ul>
 *   <li>the target device (the microcontroller / board the project is built for); a project can be created
 *       without a target and the target can be chosen or changed here at any time;</li>
 *   <li>the operating system and its settings (the fields of the {@code InParameter} of the OS file). The OS is
 *       identified by its unique {@code Id}; it is not chosen at the build, it belongs to the project.</li>
 * </ul>
 *
 * <p>OK puts the choice into {@code Project.TargetRef}, {@code Project.OsId} and {@code Project.OsParams};
 * they are written to the file the next time the project is saved.
 */
public class ProjectSettingsDialog extends JDialog {

    private final TargetSelector targetSelector = new TargetSelector(this);
    private final JLabel infoLabel = new JLabel(" ");
    private final String originalRef;
    private boolean changed = false;

    /** The OS of the project: the list, its description and the fields of its settings. */
    private final JComboBox<OsItem> osCombo = new JComboBox<>();
    private final JLabel osInfoLabel = new JLabel(" ");
    private final OsSettingsPanel osPanel = new OsSettingsPanel();
    /** The values typed for each OS in this dialog (OS Id -> parameter values), kept while the user looks at other OSes. */
    private final Map<String, Map<String, String>> osValues = new HashMap<>();
    private String shownOsId;

    private final javax.swing.JTextField compilerField = new javax.swing.JTextField(28);
    private final JButton browseCompilerBtn = new JButton("...");


    /** One entry of the OS list. */
    private static final class OsItem {
        final String id;
        final String label;
        final String tip;
        OsItem(String id, String label, String tip) { this.id = id; this.label = label; this.tip = tip; }
        @Override public String toString() { return label; }
    }

    public ProjectSettingsDialog(Frame parent) {
        super(parent, "Project Settings", true);
        Project project = App.session().project;
        originalRef = project.TargetRef;
        initUI(project);
    }

    private void initUI(Project project) {
        JPanel content = new JPanel(new GridBagLayout());
        content.setBorder(new EmptyBorder(10, 10, 10, 10));
        setContentPane(content);

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(6, 6, 6, 6);
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.anchor = GridBagConstraints.NORTHWEST;

        gbc.gridx = 0; gbc.gridy = 0; gbc.weightx = 0;
        content.add(new JLabel("Project:"), gbc);
        gbc.gridx = 1; gbc.weightx = 1;
        content.add(new JLabel(project.Name == null ? "" : project.Name), gbc);

        gbc.gridx = 0; gbc.gridy = 1; gbc.weightx = 0;
        content.add(new JLabel("Target device:"), gbc);
        gbc.gridx = 1; gbc.weightx = 1;
        content.add(targetSelector.component(), gbc);

        infoLabel.setForeground(Color.GRAY);
        gbc.gridx = 1; gbc.gridy = 2;
        content.add(infoLabel, gbc);

        // ---- the operating system of the project ----
        gbc.gridx = 0; gbc.gridy = 3; gbc.weightx = 0; gbc.gridwidth = 1;
        content.add(new JLabel("Operating system:"), gbc);
        gbc.gridx = 1; gbc.weightx = 1;
        content.add(osCombo, gbc);

        osInfoLabel.setForeground(Color.GRAY);
        gbc.gridx = 1; gbc.gridy = 4;
        content.add(osInfoLabel, gbc);

        gbc.gridx = 0; gbc.gridy = 5; gbc.gridwidth = 2; gbc.weightx = 1;
        content.add(osPanel, gbc);
        gbc.gridwidth = 1;

        JLabel hint = new JLabel("<html>Save the project (Ctrl+S) to keep the change in the file.</html>");
        hint.setForeground(Color.GRAY);
        gbc.gridx = 1; gbc.gridy = 6;
        content.add(hint, gbc);







            // ---- Compiler path ----
            gbc.gridx = 0; gbc.gridy = 6; gbc.gridwidth = 1; gbc.weightx = 0;
            gbc.fill = GridBagConstraints.HORIZONTAL;
            content.add(new JLabel("Compiler:"), gbc);

            JPanel compilerPanel = new JPanel(new java.awt.BorderLayout(4, 0));
            compilerField.setText(project.CompilerPath == null ? "" : project.CompilerPath);
            compilerField.setToolTipText("The compiler is chosen by hand: press \"...\" and pick the compiler file (.jar, .exe, .bat)");
            browseCompilerBtn.setMargin(new Insets(2, 8, 2, 8));
            compilerPanel.add(compilerField, java.awt.BorderLayout.CENTER);
            compilerPanel.add(browseCompilerBtn, java.awt.BorderLayout.EAST);

            gbc.gridx = 1; gbc.gridy = 6; gbc.weightx = 1;
            content.add(compilerPanel, gbc);

            browseCompilerBtn.addActionListener(e -> chooseCompilerFile());











        JPanel buttons = new JPanel();
        JButton ok = new JButton("OK");
        JButton cancel = new JButton("Cancel");
        buttons.add(ok);
        buttons.add(cancel);
        gbc.gridx = 0; gbc.gridy = 7; gbc.gridwidth = 2; gbc.weightx = 0;
        gbc.fill = GridBagConstraints.NONE;
        gbc.anchor = GridBagConstraints.EAST;
        content.add(buttons, gbc);

        ok.addActionListener(e -> onOk());
        cancel.addActionListener(e -> dispose());
        getRootPane().setDefaultButton(ok);

        targetSelector.setOnChange(this::updateInfo);
        targetSelector.setRef(originalRef, App.session().projectPath);

        initOsChoice(project);

        pack();
        setMinimumSize(getSize());
        setLocationRelativeTo(getOwner());
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
    }









private void chooseCompilerFile() {
    String picked = CompilerPicker.choose(this, compilerField.getText());
    if (picked != null) {
        compilerField.setText(picked);
    }
}















    /** Fills the OS list from the catalog and selects the OS of the project. */
    private void initOsChoice(Project project) {
        org.wia32ide.System.StartOpenSystem.Model model = App.session().model;
        String current = (project.OsId == null || project.OsId.isBlank()) ? OsCatalog.defaultId(model) : project.OsId.strip();
        OsCatalog.Entry currentEntry = OsCatalog.find(current);

        if (OsCatalog.hasEmbedded(model)) {
            osCombo.addItem(new OsItem(OsCatalog.EMBEDDED_REF, "(OS of the opened model file)",
                    "The model file carries its own OS"));
        }
        for (OsCatalog.Entry e : OsCatalog.entries()) {
            osCombo.addItem(new OsItem(e.id, e.name, "Id: " + e.id
                    + (e.description == null || e.description.isBlank() ? "" : " - " + e.description.strip())));
        }
        // the OS the project asks for is not in the catalog (removed or renamed file): show it, do not hide it
        if (current != null && !OsCatalog.EMBEDDED_REF.equals(current) && currentEntry == null) {
            String shownName = project.OsName == null || project.OsName.isBlank() ? current : project.OsName + " / " + current;
            osCombo.insertItemAt(new OsItem(current, "(not found) " + shownName,
                    "The OS with this Id is not in the resource folder OS: choose another one"), 0);
        }
        osCombo.setRenderer(new DefaultListCellRenderer() {
            @Override
            public java.awt.Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                                    boolean isSelected, boolean cellHasFocus) {
                java.awt.Component c = super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
                if (value instanceof OsItem && c instanceof javax.swing.JComponent) {
                    ((javax.swing.JComponent) c).setToolTipText(((OsItem) value).tip);
                }
                return c;
            }
        });

        if (osCombo.getItemCount() == 0) {
            osCombo.setEnabled(false);
            osInfoLabel.setText("<html><font color='#b00020'>No OS found: put an OS file into resources/OS and list it in index.txt.</font></html>");
            return;
        }
        String wantedId = currentEntry != null ? currentEntry.id : current;
        for (int i = 0; i < osCombo.getItemCount(); i++) {
            if (osCombo.getItemAt(i).id.equals(wantedId)) { osCombo.setSelectedIndex(i); break; }
        }
        if (project.OsId != null && project.OsParams != null && currentEntry != null) {
            osValues.put(currentEntry.id, new LinkedHashMap<>(project.OsParams));
        }
        osCombo.addActionListener(e -> refreshOs());
        refreshOs();
    }

    private OsItem selectedOs() { return (OsItem) osCombo.getSelectedItem(); }

    /** The OS was chosen (or the dialog just opened): show its Id and the fields of its settings. */
    private void refreshOs() {
        if (shownOsId != null && osPanel.hasFields()) {
            osValues.put(shownOsId, osPanel.values());      // what was typed stays for the case the user comes back
        }
        OsItem item = selectedOs();
        shownOsId = item == null ? null : item.id;
        if (item == null) { osPanel.show(null, null); return; }

        StringBuilder info = new StringBuilder("Id: ").append(escape(item.id));
        List<String> problems = OsCatalog.problems();
        try {
            OS os = OsCatalog.describe(App.session().model, item.id);
            if (os.Description != null && !os.Description.isBlank()) info.append(" - ").append(escape(os.Description.strip()));
            osPanel.show(os, osValues.get(item.id));
            osInfoLabel.setText("<html>" + info + "</html>");
        } catch (IOException | RuntimeException ex) {
            osPanel.show(null, null);
            osInfoLabel.setText("<html><font color='#b00020'>" + escape(ex.getMessage()) + "</font></html>");
        }
        if (!problems.isEmpty()) {
            osInfoLabel.setText(osInfoLabel.getText().replace("</html>", "")
                    + "<br><font color='#b00020'>" + escape(problems.get(0)) + "</font></html>");
        }
        osInfoLabel.setToolTipText(item.tip);
        pack();
        setMinimumSize(getSize());
    }

    /** Device and core of the chosen target (or why it cannot be loaded). */
    private void updateInfo() {
        if (!targetSelector.hasTarget()) {
            infoLabel.setText("<html>The target is not selected: it is needed to build the project.</html>");
            return;
        }
        try {
            Target t = Targets.resolve(targetSelector.getRef(), App.session().projectPath);
            StringBuilder sb = new StringBuilder();
            if (t.Device != null && !t.Device.isBlank()) { sb.append(t.Device.strip()); }
            if (t.Core != null && !t.Core.isBlank()) {
                if (sb.length() > 0) { sb.append(", "); }
                sb.append(t.Core.strip());
            }
            infoLabel.setText(sb.length() == 0 ? " " : sb.toString());
        } catch (IOException | RuntimeException ex) {
            infoLabel.setText("<html><font color='#b00020'>" + escape(ex.getMessage()) + "</font></html>");
        }
        pack();
    }

    private void onOk() {
        Project project = App.session().project;
        String ref = targetSelector.getRef();

        if (targetSelector.hasTarget()) {
            try {
                Targets.resolve(ref, App.session().projectPath);   // exists and is a valid target file
            } catch (IOException | RuntimeException ex) {
                JOptionPane.showMessageDialog(this, "Target device: " + ex.getMessage(),
                        "Project Settings", JOptionPane.WARNING_MESSAGE);
                return;
            }
            // a target file is stored relative to the project file when possible
            if (!ref.startsWith(Targets.BUILTIN_PREFIX)) {
                ref = Targets.refForFile(Paths.get(ref), App.session().projectPath);
            }
        }

        // ---- the OS: its Id and the values of its settings go into the project (and into the file) ----
        OsItem osItem = selectedOs();
        if (osItem != null) {
            Map<String, String> values = osPanel.hasFields() ? osPanel.values() : new LinkedHashMap<>();
            try {
                OsCatalog.forBuild(App.session().model, osItem.id, values);     // exists, readable, the values fit
            } catch (IOException | RuntimeException ex) {
                JOptionPane.showMessageDialog(this, "Operating system: " + ex.getMessage(),
                        "Project Settings", JOptionPane.WARNING_MESSAGE);
                return;
            }
            OsCatalog.Entry entry = OsCatalog.find(osItem.id);
            String newName = entry == null ? project.OsName : entry.name;
            String oldId = project.OsId == null ? "" : project.OsId.strip();
            Map<String, String> oldValues = project.OsParams == null ? new LinkedHashMap<>() : project.OsParams;
            if (!osItem.id.equals(oldId) || !values.equals(oldValues)) {
                project.OsId = osItem.id;
                project.OsName = newName;
                project.OsParams = new LinkedHashMap<>(values);
                // the generated code and the memory map belong to the previous OS
                App.session().generatedCode = null;
                changed = true;
            }
        }

        String before = project.TargetRef == null ? "" : project.TargetRef.strip();
        // "not selected" on a project made before targets existed is a real change too
        if (!ref.equals(before)) {
            project.TargetRef = ref;
            // the generated code and the memory map belong to the previous target
            App.session().generatedCode = null;
            changed = true;
        }




String newCompiler = compilerField.getText().trim();
String oldCompiler = project.CompilerPath == null ? "" : project.CompilerPath.strip();
if (!newCompiler.equals(oldCompiler)) {
    project.CompilerPath = newCompiler.isEmpty() ? null : newCompiler;
    changed = true;
}








        dispose();
    }

    /** True when the project's target or OS (or its settings) was changed. */
    public boolean isChanged() { return changed; }

    private static String escape(String text) {
        if (text == null) { return ""; }
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
