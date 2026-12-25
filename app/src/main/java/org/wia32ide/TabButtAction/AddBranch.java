// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.TabButtAction;

import org.wia32ide.App;
import org.wia32ide.LDscript.LDRange;
import org.wia32ide.Project.Task;

public class AddBranch {


    public AddBranch()
    {
        Task task = App.session().currentTask();
        if (task == null || task.Program == null) { return; }

        StringBuilder sb = new StringBuilder(task.Program);
        boolean startsAtRungEnd = App.session().selectedFbdStart.instruction.name.equals("ENRG");
        sb.insert(App.session().selectedFbdEnd.instruction.StartIndex,"@NXB();  @BND(); "); 
        sb.insert(App.session().selectedFbdStart.instruction.StartIndex,"@BST();"); 

        App.session().selectedFbdStart=null;
        App.session().selectedFbdEnd=null;
        
        if (!startsAtRungEnd && LDRange.keepsInfFirst(task.Program, sb.toString())) {
            task.updateProgram(sb.toString());
        }

        App.session().state=0;

    }
    
}
