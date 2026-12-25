// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.Childwindows;

import java.awt.Frame;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.io.File;
import java.nio.file.Files;
import java.util.prefs.Preferences;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

import org.wia32ide.Project.ProjectFactory;
import org.wia32ide.System.StartOpenSystem.OsCatalog;
import org.wia32ide.System.StartOpenSystem.Targets;

/**
 * "New Project" dialog: project name, type (LD or ASM), description and the folder of the project.
 * All files of the project (.xml, and after a build .asm, .wia, *_dump.txt) live in that folder.
 */
public class NewProjectDialog extends JDialog {

    private final JTextField nameField = new JTextField(28);
    private final JTextArea descriptionArea = new JTextArea(4, 28);
    private final JTextField pathField = new JTextField(28);
    private final JLabel filesLabel = new JLabel(" ");
    private static final String PREF_LAST_DIR = "newProjectDir";
    private static final String PREF_LAST_TYPE = "newProjectType";
    private final ProjectTypeSelector typeSelector = new ProjectTypeSelector();
    private static final Preferences PREFS = Preferences.userNodeForPackage(NewProjectDialog.class);
    private final TargetSelector targetSelector = new TargetSelector(this);
    /** The operating systems of the resource folder; the choice is saved in the project (settings can be changed later). */
    private final JComboBox<OsCatalog.Entry> osCombo = new JComboBox<>();
    private boolean confirmed = false;

    public NewProjectDialog(Frame parent) {
        super(parent, "New Project", true);
        initUI();
    }

    private void initUI() {
        JPanel content = new JPanel(new GridBagLayout());
        content.setBorder(new EmptyBorder(10, 10, 10, 10));
        setContentPane(content);

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(6, 6, 6, 6);
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.anchor = GridBagConstraints.NORTHWEST;

        // Name
        gbc.gridx = 0; gbc.gridy = 0; gbc.weightx = 0;
        content.add(new JLabel("Name:"), gbc);
        gbc.gridx = 1; gbc.gridwidth = 2; gbc.weightx = 1;
        content.add(nameField, gbc);

        // Project type: LD or ASM
        gbc.gridx = 0; gbc.gridy = 1; gbc.gridwidth = 1; gbc.weightx = 0;
        content.add(new JLabel("Project type:"), gbc);
        gbc.gridx = 1; gbc.gridwidth = 2; gbc.weightx = 1;
        content.add(typeSelector.component(), gbc);
        typeSelector.setType(PREFS.get(PREF_LAST_TYPE, ProjectFactory.TYPE_LD));
        typeSelector.onChange(this::typeChanged);

        // Description
        descriptionArea.setLineWrap(true);
        descriptionArea.setWrapStyleWord(true);
        gbc.gridx = 0; gbc.gridy = 2; gbc.gridwidth = 1; gbc.weightx = 0;
        content.add(new JLabel("Description:"), gbc);
        gbc.gridx = 1; gbc.gridwidth = 2; gbc.weightx = 1;
        content.add(new JScrollPane(descriptionArea), gbc);

        // Save path
        gbc.gridx = 0; gbc.gridy = 3; gbc.gridwidth = 1; gbc.weightx = 0;
        content.add(new JLabel("Project folder:"), gbc);
        gbc.gridx = 1; gbc.weightx = 1;
        content.add(pathField, gbc);
        JButton browse = new JButton("Browse...");
        gbc.gridx = 2; gbc.weightx = 0;
        content.add(browse, gbc);
        browse.addActionListener(e -> chooseFolder());

        // Target device
        gbc.gridx = 0; gbc.gridy = 4; gbc.gridwidth = 1; gbc.weightx = 0;
        content.add(new JLabel("Target device:"), gbc);
        gbc.gridx = 1; gbc.gridwidth = 2; gbc.weightx = 1;
        content.add(targetSelector.component(), gbc);
        targetSelector.setRef(null, null);   // the first built-in target, or "not selected" if the IDE has none

        // Operating system (its settings are in Project Settings)
        for (OsCatalog.Entry e : OsCatalog.entries()) { osCombo.addItem(e); }
        osCombo.setToolTipText("Used when a ladder project is translated; an assembler project has no translation");
        typeChanged();
        gbc.gridx = 0; gbc.gridy = 5; gbc.gridwidth = 1; gbc.weightx = 0;
        content.add(new JLabel("Operating system:"), gbc);
        gbc.gridx = 1; gbc.gridwidth = 2; gbc.weightx = 1;
        content.add(osCombo, gbc);

        // what will be created
        filesLabel.setForeground(java.awt.Color.GRAY);
        gbc.gridx = 1; gbc.gridy = 6; gbc.gridwidth = 2; gbc.weightx = 1;
        content.add(filesLabel, gbc);
        DocumentListener refresh = new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { updateFilesLabel(); }
            @Override public void removeUpdate(DocumentEvent e) { updateFilesLabel(); }
            @Override public void changedUpdate(DocumentEvent e) { updateFilesLabel(); }
        };
        nameField.getDocument().addDocumentListener(refresh);
        pathField.getDocument().addDocumentListener(refresh);

        // Buttons
        JPanel buttons = new JPanel();
        JButton ok = new JButton("Create");
        JButton cancel = new JButton("Cancel");
        buttons.add(ok);
        buttons.add(cancel);
        gbc.gridx = 0; gbc.gridy = 7; gbc.gridwidth = 3; gbc.weightx = 0;
        gbc.fill = GridBagConstraints.NONE;
        gbc.anchor = GridBagConstraints.EAST;
        content.add(buttons, gbc);

        ok.addActionListener(e -> onOk());
        cancel.addActionListener(e -> dispose());
        getRootPane().setDefaultButton(ok);

        // default folder: the one used last time, else the user's home
        pathField.setText(PREFS.get(PREF_LAST_DIR, System.getProperty("user.home", "")));
        updateFilesLabel();

        pack();
        setLocationRelativeTo(getOwner());
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
    }

    /** The operating system belongs to the translation of an LD project: it is not asked for an ASM project. */
    private void typeChanged() {
        osCombo.setEnabled(!typeSelector.isAsm() && osCombo.getItemCount() > 0);
    }

    private void updateFilesLabel() {
        String name = nameField.getText().strip();
        String dir = pathField.getText().strip();
        if (name.isEmpty() || dir.isEmpty()) {
            filesLabel.setText(" ");
            return;
        }
        filesLabel.setText("<html>Will be created: " + escape(dir) + " / <b>" + escape(name)
                + ProjectFactory.FILE_EXTENSION + "</b><br>The build (.asm, .wia, dump) will use the same folder.</html>");
    }

    private static String escape(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private void chooseFolder() {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Folder for the project files");
        chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        String current = pathField.getText().strip();
        if (!current.isEmpty()) {
            File f = new File(current);
            // a folder that does not exist yet: start from its nearest existing parent
            while (f != null && !f.isDirectory()) { f = f.getParentFile(); }
            if (f != null) { chooser.setCurrentDirectory(f); }
        }
        if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            pathField.setText(chooser.getSelectedFile().getAbsolutePath());
        }
    }

    private void onOk() {
        String error = ProjectFactory.validateName(nameField.getText());
        if (error == null) { error = ProjectFactory.validateDirectory(pathField.getText()); }
        if (error != null) {
            JOptionPane.showMessageDialog(this, error, "New Project", JOptionPane.WARNING_MESSAGE);
            return;
        }
        if (Files.exists(ProjectFactory.projectFile(pathField.getText(), nameField.getText()))) {
            int answer = JOptionPane.showConfirmDialog(this,
                    "The file \"" + nameField.getText().strip() + ProjectFactory.FILE_EXTENSION
                            + "\" already exists in this folder.\nOverwrite it?",
                    "New Project", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
            if (answer != JOptionPane.YES_OPTION) { return; }
        }
        // The target may be left empty and chosen later (Project > Project Settings).
        // A target that was chosen must exist and be a valid target file.
        if (targetSelector.hasTarget()) {
            try {
                Targets.resolve(getTargetRef(), null);
            } catch (java.io.IOException ex) {
                JOptionPane.showMessageDialog(this, "Target device: " + ex.getMessage(),
                        "New Project", JOptionPane.WARNING_MESSAGE);
                return;
            }
        }
        PREFS.put(PREF_LAST_DIR, pathField.getText().strip());
        PREFS.put(PREF_LAST_TYPE, typeSelector.getType());
        confirmed = true;
        dispose();
    }

    public boolean isConfirmed() { return confirmed; }

    public String getProjectName() { return nameField.getText().strip(); }

    /** "LD" or "ASM". */
    public String getProjectType() { return typeSelector.getType(); }

    public String getProjectDescription() { return descriptionArea.getText().strip(); }

    /**
     * The chosen target: {@code builtin:<Name>}, the absolute path of a file chosen with
     * "Load from file...", or {@code Targets.NONE_REF} when it will be chosen later.
     */
    public String getTargetRef() {
        return targetSelector.getRef();
    }

    /** The Id of the chosen operating system, or null when the IDE has none (the default is taken then). */
    public String getOsId() {
        OsCatalog.Entry e = (OsCatalog.Entry) osCombo.getSelectedItem();
        return e == null ? null : e.id;
    }

    public String getSaveDirectory() { return pathField.getText().strip(); }
}
