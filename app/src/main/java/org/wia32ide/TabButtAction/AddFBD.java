// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.TabButtAction;

import org.wia32ide.App;
import org.wia32ide.FBD.FBD;
import org.wia32ide.LDscript.LDRange;
import org.wia32ide.Project.Task;
import org.wia32ide.System.StartOpenSystem.LD_Unit;


import java.awt.Toolkit;
import java.awt.datatransfer.Clipboard;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.Transferable;




public class AddFBD {


    public void Action(LD_Unit ldu)
    {
                                   if(App.session().selectedFbdStart==null){return;}
                                    FBD slct = App.session().selectedFbdStart;
                                    Task task = App.session().currentTask();
                                    if(task==null || task.Program==null){return;}
                                    StringBuilder sb = new StringBuilder(task.Program);
                                    String addFBD = "@"+ldu.Name+"({insertoperands});";
                                    String operands="";
                                    int varCount = ldu.InParameter == null ? 0 : ldu.InParameter.length;
                                    for(int i=0; i<varCount;i++){operands+="null";}
                                    operands = operands.replace("ln", "l,n");
                                    addFBD = addFBD.replace("{insertoperands}", operands);
                                    if(slct.instruction.name.equals("ENRG")){return;}
                                    String result = sb.insert(slct.instruction.EndIndex,addFBD).toString();
                                    if(!LDRange.keepsInfFirst(task.Program, result)){return;}
                                    task.updateProgram(result);
    }

        public void Paste()
    {
        String addFBD="";
                                   if(App.session().selectedFbdStart==null){return;}
                                    FBD slct = App.session().selectedFbdStart;
                                    Task task = App.session().currentTask();
                                    if(task==null || task.Program==null){return;}
                                    
                                    



                                try {
                                    Clipboard clipboard = Toolkit.getDefaultToolkit().getSystemClipboard();
                                    Transferable contents = clipboard.getContents(null);
                                    
                                    if (contents != null && contents.isDataFlavorSupported(DataFlavor.stringFlavor)) {
                                        addFBD = (String) contents.getTransferData(DataFlavor.stringFlavor);
                                    }
                                }
                                catch (Exception e) {    e.printStackTrace();    return;              }
                                StringBuilder sb = new StringBuilder(task.Program);
                                int at = LDRange.pasteIndex(task.Program, slct.instruction.StartIndex, addFBD);
                                if(at<0){return;}
                                task.updateProgram(sb.insert(at,addFBD).toString());
    }
    
}
