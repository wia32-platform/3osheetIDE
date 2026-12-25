// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.Childwindows;

import java.awt.Component;
import java.io.File;
import java.nio.file.Path;

import javax.swing.DefaultComboBoxModel;
import javax.swing.JComboBox;
import javax.swing.JFileChooser;
import javax.swing.filechooser.FileNameExtensionFilter;

import org.wia32ide.Project.UserLibrary;
import org.wia32ide.System.StartOpenSystem.Targets;

/**
 * Combo box for choosing the target device. Used by "New Project" and by the project settings.
 *
 * <p>Items: "not selected (choose later)", the built-in targets, a target file chosen with
 * "Load from file..." (if any) and "Load from file..." itself.
 *
 * <p>{@link #getRef()} returns a target reference as the project stores it, except that a file
 * is given as an absolute path: {@code Targets.NONE_REF}, {@code builtin:<Name>} or the path.
 * The caller turns a path into one relative to the project file with
 * {@link Targets#refForFile}.
 */
public class TargetSelector {

    private static final String NOT_SELECTED = "Not selected (choose later)";
    private static final String OTHER_FILE = "Load from file...";

    private final DefaultComboBoxModel<String> model = new DefaultComboBoxModel<>();
    private final JComboBox<String> box = new JComboBox<>(model);
    private final Component parent;

    /** Item shown for a target file, and its absolute path. */
    private String customItem;
    private String customPath;
    private int lastIndex = 0;
    private boolean updating = false;
    private Runnable onChange = () -> { };

    public TargetSelector(Component parent) {
        this.parent = parent;
        model.addElement(NOT_SELECTED);
        for (String n : Targets.builtinNames()) { model.addElement(n); }
        model.addElement(OTHER_FILE);
        box.setSelectedIndex(0);
        box.addActionListener(e -> onSelected());
    }

    public JComboBox<String> component() { return box; }

    /** Called after the chosen target changed (also when it is set from code). */
    public void setOnChange(Runnable r) { this.onChange = r == null ? () -> { } : r; }

    /**
     * Selects what a project refers to. A relative file path is resolved against the project file.
     * A project made before targets existed (null/blank) uses the first built-in target.
     */
    public void setRef(String ref, String projectPath) {
        updating = true;
        try {
            if (customItem != null) {
                model.removeElement(customItem);
                customItem = null;
                customPath = null;
            }
            String r = ref == null ? "" : ref.strip();
            if (r.isEmpty()) {
                r = Targets.defaultRef() == null ? Targets.NONE_REF : Targets.defaultRef();
            }
            if (Targets.isNone(r)) {
                box.setSelectedIndex(0);
            } else if (r.startsWith(Targets.BUILTIN_PREFIX)
                    && model.getIndexOf(r.substring(Targets.BUILTIN_PREFIX.length())) >= 0) {
                box.setSelectedItem(r.substring(Targets.BUILTIN_PREFIX.length()));
            } else if (r.startsWith(Targets.BUILTIN_PREFIX)) {
                // a built-in target this IDE does not have: show it, the build will report the error
                addCustom("Missing: " + r.substring(Targets.BUILTIN_PREFIX.length()), r);
            } else {
                Path file = UserLibrary.resolve(r, projectPath);
                String path = file == null ? r : file.toString();
                addCustom("File: " + (file == null ? r : file.getFileName()), path);
            }
            lastIndex = box.getSelectedIndex();
        } finally {
            updating = false;
        }
        onChange.run();
    }

    private void addCustom(String item, String path) {
        customItem = item;
        customPath = path;
        model.insertElementAt(item, model.getSize() - 1);
        box.setSelectedItem(item);
    }

    private void onSelected() {
        if (updating) { return; }
        if (!OTHER_FILE.equals(box.getSelectedItem())) {
            lastIndex = box.getSelectedIndex();
            onChange.run();
            return;
        }
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Target device file");
        chooser.addChoosableFileFilter(new FileNameExtensionFilter("Target device (*.xml)", "xml"));
        updating = true;
        try {
            if (chooser.showOpenDialog(parent) == JFileChooser.APPROVE_OPTION) {
                File f = chooser.getSelectedFile();
                if (customItem != null) { model.removeElement(customItem); }
                addCustom("File: " + f.getName(), f.getAbsolutePath());
            } else {
                box.setSelectedIndex(lastIndex);   // cancelled: back to the previous one
            }
            lastIndex = box.getSelectedIndex();
        } finally {
            updating = false;
        }
        onChange.run();
    }

    /** {@code none:}, {@code builtin:<Name>} or the absolute path of a chosen file. */
    public String getRef() {
        Object sel = box.getSelectedItem();
        if (sel == null || NOT_SELECTED.equals(sel) || OTHER_FILE.equals(sel)) { return Targets.NONE_REF; }
        if (customItem != null && customItem.equals(sel)) {
            return customPath;
        }
        return Targets.BUILTIN_PREFIX + sel;
    }

    /** True when a target (not "choose later") is selected. */
    public boolean hasTarget() { return !Targets.isNone(getRef()); }
}
