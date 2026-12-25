// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.System;

import java.awt.Desktop;
import java.awt.event.ActionEvent;
import java.awt.event.WindowEvent;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

import javax.swing.AbstractAction;
import javax.swing.Action;
import javax.swing.JCheckBoxMenuItem;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.KeyStroke;
import javax.swing.Timer;

import org.wia32ide.App;
import org.wia32ide.Childwindows.AboutDialog;
import org.wia32ide.Childwindows.CompilerPicker;
import org.wia32ide.Childwindows.LDScript;
import org.wia32ide.Childwindows.LDVarsWindow;
import org.wia32ide.Childwindows.AddressMapWindow;
import org.wia32ide.Childwindows.BuildDialogs.BuildOptions;
import org.wia32ide.Compile.BuildSettings;
import org.wia32ide.Project.Task;
import org.wia32ide.Windows.CodeText;
import org.wia32ide.Windows.MainWindow;

/**
 * The menu bar: File, Edit, Project, Build, Tools, About.
 * Items that need an open project (or an open assembler editor) are disabled until there is one; the state is refreshed
 * on a short timer, so the accelerators (Ctrl+S, F7, ...) always match what the menu shows.
 */
public final class MainMenu {

    private static final class Entry {
        final Action action;
        final BooleanSupplier enabled;
        BooleanSupplier selected;       // check box items only
        JCheckBoxMenuItem check;

        Entry(Action action, BooleanSupplier enabled) { this.action = action; this.enabled = enabled; }
    }

    private static final BooleanSupplier ALWAYS = () -> true;
    private static final BooleanSupplier HAS_PROJECT = () -> App.session().project != null;

    private final List<Entry> entries = new ArrayList<>();

    private MainMenu() { }

    /** Creates the menu bar and starts the timer that keeps the items up to date. */
    public static JMenuBar build() {
        return new MainMenu().create();
    }

    private JMenuBar create() {
        JMenuBar bar = new JMenuBar();

        JMenu file = new JMenu("File");
        add(file, MenuActionFactory.createNewProjectAction(), ALWAYS);
        add(file, MenuActionFactory.createOpenFileAction(), ALWAYS);
        add(file, MenuActionFactory.createSaveFileAction(), HAS_PROJECT);
        file.addSeparator();
        add(file, MenuActionFactory.createOpenPLCAction(), ALWAYS);
        file.addSeparator();
        add(file, "Exit", "Close the program", "control Q", this::exit, ALWAYS);

        JMenu edit = new JMenu("Edit");
        add(edit, "Undo", "Undo the last change", "control Z", () -> undo(true),  () -> activeCode() != null || canStep(true));
        add(edit, "Redo", "Redo the undone change", "control Y", () -> undo(false), () -> activeCode() != null || canStep(false));
        edit.addSeparator();
        add(edit, "Cut",        "Cut the selected text",   null, () -> withCode(CodeText::cut),       () -> activeCode() != null);
        add(edit, "Copy",       "Copy the selected text",  null, () -> withCode(CodeText::copy),      () -> activeCode() != null);
        add(edit, "Paste",      "Paste from the clipboard", null, () -> withCode(CodeText::paste),    () -> activeCode() != null);
        add(edit, "Select All", "Select all text",         null, () -> withCode(CodeText::selectAll), () -> activeCode() != null);

        JMenu project = new JMenu("Project");
        add(project, MenuActionFactory.createProjectSettingsAction(), HAS_PROJECT);
        project.addSeparator();
        add(project, "Variables...", "Variables and types of the project", null,
                () -> new LDVarsWindow(App.frame, "Vars", true).setVisible(true), HAS_PROJECT);
        add(project, "Address Map...", "Variables, addresses and Modbus registers", null,
                () -> new AddressMapWindow(App.frame).setVisible(true), HAS_PROJECT);
        add(project, "Script...", "Script of the project", null,
                () -> new LDScript().setVisible(true), HAS_PROJECT);
        project.addSeparator();
        addCheck(project, "Project Tree", "Show or hide the project tree on the left", "control B",
                MainWindow::toggleProjectTree, HAS_PROJECT, MainWindow::isProjectTreeOpen);

        JMenu build = new JMenu("Build");
        add(build, "Build...", "Build options and build of the program image", "F7",
                () -> new BuildOptions(App.frame).setVisible(true), HAS_PROJECT);
        add(build, MenuActionFactory.createCompileAction(), HAS_PROJECT);
        build.addSeparator();
        add(build, "Select Compiler...", "Choose the compiler file by hand", null, this::selectCompiler, HAS_PROJECT);
        add(build, "Open Output Folder", "Folder with the generated .asm and .wia files", null, this::openOutputFolder, HAS_PROJECT);

        JMenu tools = new JMenu("Tools");
        addCheck(tools, "Programmer", "Panel of the serial port: write the image, erase, online polling", "F8",
                MainWindow::toggleProgrammer, ALWAYS,
                () -> MainWindow.getProgrammer() != null && MainWindow.getProgrammer().getParent() != null);

        JMenu about = new JMenu("About");
        add(about, "About " + AboutDialog.PRODUCT + "...", "Description, license and third-party components", "F1",
                () -> new AboutDialog(App.frame, AboutDialog.TAB_ABOUT).setVisible(true), ALWAYS);
        add(about, "License (AGPL-3.0)...", "The license of this program", null,
                () -> new AboutDialog(App.frame, AboutDialog.TAB_LICENSE).setVisible(true), ALWAYS);

        bar.add(file);
        bar.add(edit);
        bar.add(project);
        bar.add(build);
        bar.add(tools);
        bar.add(about);

        refresh();
        Timer timer = new Timer(200, e -> refresh());
        timer.setCoalesce(true);
        timer.start();
        return bar;
    }

    // ------------------------------------------------------------------------------ building blocks

    private void add(JMenu menu, Action action, BooleanSupplier enabled) {
        entries.add(new Entry(action, enabled));
        menu.add(new JMenuItem(action));
    }

    private void add(JMenu menu, String name, String tip, String accelerator, Runnable run, BooleanSupplier enabled) {
        add(menu, action(name, tip, accelerator, run), enabled);
    }

    private void addCheck(JMenu menu, String name, String tip, String accelerator, Runnable run,
                          BooleanSupplier enabled, BooleanSupplier selected) {
        Entry entry = new Entry(action(name, tip, accelerator, run), enabled);
        entry.selected = selected;
        entry.check = new JCheckBoxMenuItem(entry.action);
        entries.add(entry);
        menu.add(entry.check);
    }

    private static Action action(String name, String tip, String accelerator, Runnable run) {
        AbstractAction a = new AbstractAction(name) {
            @Override public void actionPerformed(ActionEvent e) { run.run(); }
        };
        if (tip != null) a.putValue(Action.SHORT_DESCRIPTION, tip);
        if (accelerator != null) a.putValue(Action.ACCELERATOR_KEY, KeyStroke.getKeyStroke(accelerator));
        return a;
    }

    private void refresh() {
        for (Entry e : entries) {
            boolean on = e.enabled.getAsBoolean();
            if (e.action.isEnabled() != on) e.action.setEnabled(on);
            if (e.check != null && e.check.isSelected() != e.selected.getAsBoolean()) {
                e.check.setSelected(e.selected.getAsBoolean());
            }
        }
    }

    // ------------------------------------------------------------------------------ actions

    private void exit() {
        App.frame.dispatchEvent(new WindowEvent(App.frame, WindowEvent.WINDOW_CLOSING));
    }

    /** The assembler editor of the selected tab, or null when the selected tab is not a text editor. */
    private static CodeText activeCode() {
        try {
            if (MainWindow.work == null || MainWindow.work.tabbedPane == null) return null;
            return MainWindow.work.getCurrentText();
        } catch (RuntimeException e) {      // no tab, or the tab is a diagram
            return null;
        }
    }

    private static void withCode(java.util.function.Consumer<CodeText> op) {
        CodeText code = activeCode();
        if (code != null) {
            op.accept(code);
            code.requestFocusInWindow();
        }
    }

    private static boolean canStep(boolean undo) {
        Task t = App.session().currentTask();
        return t != null && (undo ? t.canUndo() : t.canRedo());
    }

    private static void undo(boolean undo) {
        CodeText code = activeCode();
        if (code != null) {
            if (undo) code.undoLastAction(); else code.redoLastAction();
            return;
        }
        Task t = App.session().currentTask();
        if (t == null) return;
        if (undo ? t.undo() : t.redo()) {
            // blocks were rebuilt: the old selection points to blocks that no longer exist
            App.session().selectedFbdStart = null;
            App.session().selectedFbdEnd = null;
            App.session().state = 0;
        }
    }

    private void selectCompiler() {
        if (App.session().project == null) return;
        String picked = CompilerPicker.choose(App.frame, App.session().project.CompilerPath);
        if (picked == null) return;
        App.session().project.CompilerPath = picked;
        JOptionPane.showMessageDialog(App.frame,
                "Compiler selected:\n" + picked + "\n\nSave the project (Ctrl+S) to keep it in the project file.",
                "Select Compiler", JOptionPane.INFORMATION_MESSAGE);
    }

    private void openOutputFolder() {
        try {
            File dir = new File(BuildSettings.load().outputDir);
            if (!dir.isDirectory()) {
                JOptionPane.showMessageDialog(App.frame, "The output folder does not exist yet:\n" + dir
                        + "\n\nIt is created by the first build.", "Open Output Folder", JOptionPane.INFORMATION_MESSAGE);
                return;
            }
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.OPEN)) {
                Desktop.getDesktop().open(dir);
            } else {
                JOptionPane.showMessageDialog(App.frame, "The folder is:\n" + dir, "Output Folder",
                        JOptionPane.INFORMATION_MESSAGE);
            }
        } catch (java.io.IOException | RuntimeException ex) {
            JOptionPane.showMessageDialog(App.frame, "Unable to open the folder:\n" + ex.getMessage(),
                    "Open Output Folder", JOptionPane.ERROR_MESSAGE);
        }
    }
}
