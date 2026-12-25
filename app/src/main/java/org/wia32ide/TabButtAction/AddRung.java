// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.TabButtAction;

import org.wia32ide.App;
import org.wia32ide.LDscript.LDRange;
import org.wia32ide.Project.Task;

public class AddRung {


    public AddRung()
    {

        Add();
    }

    private void Add()
    {

            Task task = App.session().currentTask();
            if (task == null || task.Program == null) { return; }
            String program = task.Program;

            if(App.session().selectedFbdStart!=null)
            {
                StringBuilder sb = new StringBuilder(task.Program);
                int undexchar = App.session().selectedFbdStart.instruction.StartIndex;
                if(App.session().selectedFbdStart.instruction.name.equals("ENRG"))
                {
                    undexchar = App.session().selectedFbdStart.instruction.EndIndex;
                }
                sb.insert(undexchar,"@SRG(); @NOP();  @ENRG(); "); 
                if(LDRange.keepsInfFirst(program, sb.toString())){task.updateProgram(sb.toString());}
                
            }
            App.session().selectedFbdStart=null;

    }

    
}
