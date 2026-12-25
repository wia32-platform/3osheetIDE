// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.TabButtAction;

import java.util.ArrayList;
import java.util.List;

import javax.swing.JOptionPane;

import org.wia32ide.App;
import org.wia32ide.FBD.FBD;
import org.wia32ide.Project.HmiTransfer;
import org.wia32ide.Project.Task;
import org.wia32ide.Windows.MainWindow;

/** "Move to HMI": copies the selected ladder block onto an HMI (SCH) task. */
public class MoveToHmi {

    public void Action() {
        FBD fbd = App.session().selectedFbdStart;
        if (fbd == null || App.session().project == null) { return; }

        List<Task> hmis = new ArrayList<>();
        for (Task t : App.session().project.Tasks) {
            if (t != null && "SCH".equals(t.Type)) { hmis.add(t); }
        }
        if (hmis.isEmpty()) {
            JOptionPane.showMessageDialog(App.frame,
                    "There is no HMI task yet.\nAdd a sheet and set its type to SCH first.",
                    "Move to HMI", JOptionPane.INFORMATION_MESSAGE);
            return;
        }

        Task target = hmis.get(0);
        if (hmis.size() > 1) {
            String[] names = new String[hmis.size()];
            for (int i = 0; i < names.length; i++) { names[i] = hmis.get(i).Name; }
            Object pick = JOptionPane.showInputDialog(App.frame, "Move to which HMI task?", "Move to HMI",
                    JOptionPane.QUESTION_MESSAGE, null, names, names[0]);
            if (pick == null) { return; }
            for (Task t : hmis) { if (t.Name.equals(pick)) { target = t; break; } }
        }

        try {
            HmiTransfer.move(fbd, target);
        } catch (IllegalArgumentException ex) {
            JOptionPane.showMessageDialog(App.frame, ex.getMessage(), "Move to HMI", JOptionPane.WARNING_MESSAGE);
            return;
        }
        if (MainWindow.work != null) { MainWindow.work.selectTask(target.Id); }
    }
}
