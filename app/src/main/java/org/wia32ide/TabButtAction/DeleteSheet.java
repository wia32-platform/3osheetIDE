// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.TabButtAction;

import javax.swing.JMenuItem;
import javax.swing.JOptionPane;

import org.wia32ide.App;
import org.wia32ide.Project.Task;
import org.wia32ide.Windows.MainWindow;

/** Removes the current sheet from the project after a confirmation. */
public class DeleteSheet {

    /** "Delete sheet" context menu item; disabled while the project has only one sheet. */
    public static JMenuItem menuItem() {
        JMenuItem item = new JMenuItem("Delete sheet");
        item.setEnabled(App.session().project.Tasks.size() > 1);
        item.addActionListener(e -> new DeleteSheet().Action());
        return item;
    }

    public void Action() {
        Task task = App.session().currentTask();
        if (task == null || App.session().project.Tasks.size() <= 1) { return; }
        int answer = JOptionPane.showConfirmDialog(App.frame,
                "Delete sheet \"" + task.Name + "\" with all its contents?\nThis cannot be undone.",
                "Delete sheet", JOptionPane.OK_CANCEL_OPTION, JOptionPane.WARNING_MESSAGE);
        if (answer != JOptionPane.OK_OPTION) { return; }

        int index = App.session().project.Tasks.indexOf(task);
        if (index < 0) { return; }
        App.session().project.Tasks.remove(index);
        if (MainWindow.work != null) { MainWindow.work.removeSheet(task, index); }
    }
}
