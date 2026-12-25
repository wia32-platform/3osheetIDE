// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.TabButtAction;

import org.wia32ide.App;
import org.wia32ide.Project.Task;

public class AddBranch {


    public AddBranch()
    {
        Task task = App.session().currentTask();
        if (task == null || task.Program == null) { return; }

        StringBuilder sb = new StringBuilder(task.Program);
        sb.insert(App.session().selectedFbdEnd.instruction.StartIndex,"@NXB();  @BND(); "); 
        sb.insert(App.session().selectedFbdStart.instruction.StartIndex,"@BST();"); 

        App.session().selectedFbdStart=null;
        App.session().selectedFbdEnd=null;
        
        task.updateProgram(sb.toString());

        App.session().state=0;

    }
    
}
