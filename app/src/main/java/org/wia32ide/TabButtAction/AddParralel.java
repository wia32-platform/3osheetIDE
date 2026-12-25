// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.TabButtAction;

import org.wia32ide.App;
import org.wia32ide.FBD.FBD;
import org.wia32ide.LDscript.LDRange;
import org.wia32ide.Project.Task;

public class AddParralel {

    public AddParralel()
    {
        Add();
    }

    private void Add()
    {
        FBD sel = App.session().selectedFbdStart;
        if(sel==null || sel.instruction==null){return;}
        if(sel.instruction.name.equals("NXB"))
        {
                                    Task task = App.session().currentTask();
                                    if(task==null || task.Program==null){return;}
                                    StringBuilder sb = new StringBuilder(task.Program);
                                    String addFBD = " @NXB(); ";
                                    String result = sb.insert(sel.instruction.StartIndex,addFBD).toString();
                                    if(LDRange.keepsInfFirst(task.Program, result)){task.updateProgram(result);}
                                    return;
        }
        if(sel.instruction.name.equals("BST") || 
        sel.instruction.name.equals("RNG") ||
        sel.instruction.name.equals("ENRG")||
        sel.instruction.name.equals("END")
        ){return;}

        else 
        {
                                    FBD slct = App.session().selectedFbdStart;
                                    Task task = App.session().currentTask();
                                    if(task==null || task.Program==null){return;}
                                    StringBuilder sb = new StringBuilder(task.Program);
                                    String addFBD = " @NXB(); @NOP(); @BND();  @NOP();  ";
                                    sb.insert(slct.instruction.EndIndex,addFBD).toString();
                                    sb.insert(slct.instruction.StartIndex,"@BST();").toString();
                                    if(LDRange.keepsInfFirst(task.Program, sb.toString())){task.updateProgram(sb.toString());}
        }

    }
    
}
