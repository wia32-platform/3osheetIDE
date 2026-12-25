// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.Childwindows;

import java.awt.Component;
import java.io.File;
import java.util.prefs.Preferences;

import javax.swing.JFileChooser;
import javax.swing.filechooser.FileNameExtensionFilter;

/**
 * Manual choice of the compiler: the user opens the folder and picks the compiler file
 * (.jar, .exe, .bat, .cmd or a script). Nothing is guessed and no default is assumed.
 */
public final class CompilerPicker {

    private static final Preferences PREFS = Preferences.userNodeForPackage(CompilerPicker.class);
    private static final String LAST_DIR = "compilerDir";

    private CompilerPicker() { }

    /**
     * @param current the path that is set now (the dialog opens in its folder), may be empty
     * @return the absolute path of the chosen file, or null if the user cancelled
     */
    public static String choose(Component parent, String current) {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Select the compiler (open the folder where it is and choose the file)");
        chooser.setFileSelectionMode(JFileChooser.FILES_ONLY);
        chooser.addChoosableFileFilter(new FileNameExtensionFilter("Compiler (*.jar, *.exe, *.bat, *.cmd)", "jar", "exe", "bat", "cmd"));
        chooser.setAcceptAllFileFilterUsed(true);

        File start = null;
        if (current != null && !current.isBlank()) {
            File f = new File(current.trim());
            start = f.isDirectory() ? f : f.getParentFile();
        }
        if (start == null || !start.isDirectory()) {
            String last = PREFS.get(LAST_DIR, null);
            if (last != null) start = new File(last);
        }
        if (start != null && start.isDirectory()) chooser.setCurrentDirectory(start);

        if (chooser.showOpenDialog(parent) != JFileChooser.APPROVE_OPTION) return null;

        File picked = chooser.getSelectedFile();
        File dir = picked.getParentFile();
        if (dir != null) PREFS.put(LAST_DIR, dir.getAbsolutePath());
        return picked.getAbsolutePath();
    }
}
