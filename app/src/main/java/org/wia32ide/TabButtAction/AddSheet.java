// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.TabButtAction;

import org.wia32ide.App;

import org.wia32ide.Project.Task;
import org.wia32ide.System.MenuActionFactory;
import org.wia32ide.Windows.MainWindow;

public class AddSheet {



    public void Action(String name,String Type)
    {
           Task task = new Task();
           task.Name=name;
           task.Type=Type;
           task.Program="@START(); @SRG();    @ENRG();  @END();";
           if ("SCH".equals(Type)) { task.lists = new java.util.ArrayList<>(); }
           App.session().project.addTask(task);
         //  MenuActionFactory.saveProject();
           if (MainWindow.work != null) { MainWindow.work.addSheet(task); }


    }

    public void Edit(String Name, String Type)
    {
           Task task = App.session().currentTask();
           if (task == null) { return; }
           task.Name=Name;
           task.Type=Type;
           if ("SCH".equals(Type) && task.lists == null) { task.lists = new java.util.ArrayList<>(); }

           if (MainWindow.work != null) { MainWindow.work.refreshTabTitle(task); }

    }
    
    
}
