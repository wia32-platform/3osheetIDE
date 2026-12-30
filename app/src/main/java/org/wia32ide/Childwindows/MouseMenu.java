// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.Childwindows;

import java.awt.event.ActionListener;

import javax.swing.JMenuItem;
import javax.swing.JPopupMenu;

import org.wia32ide.App;
import org.wia32ide.CreateFBD.CreateFBD;
import org.wia32ide.FBD.FBD;
import org.wia32ide.LDscript.LDRange;
import org.wia32ide.Project.HmiTransfer;
import org.wia32ide.Project.Task;
import org.wia32ide.TabButtAction.AddFBD;
import org.wia32ide.TabButtAction.MoveToHmi;
import org.wia32ide.TabButtAction.DeleteSheet;



import java.awt.Toolkit;
import java.awt.datatransfer.Clipboard;
import java.awt.datatransfer.StringSelection;



public class MouseMenu extends JPopupMenu {
    
    public MouseMenu() {
        super();
        
    
        JMenuItem shetItem = new JMenuItem("Sheet");
        JMenuItem copyItem = new JMenuItem("Copy");
        JMenuItem pasteItem = new JMenuItem("Paste");
        JMenuItem cutItem = new JMenuItem("Cut");
        JMenuItem deleteItem = new JMenuItem(deleteTitle(App.session().selectedFbdStart));
        JMenuItem vars = new JMenuItem("Vars");
        JMenuItem Setting = new JMenuItem("Setting");
        
        
        this.addSeparator();
        
    
        // These actions have no implementation yet. Keep them visibly unavailable
        // instead of presenting menu commands that only write debug output.
        shetItem.setEnabled(true);
        copyItem.setEnabled(false);
        pasteItem.setEnabled(false);
        cutItem.setEnabled(false);
        deleteItem.setEnabled(false);

            shetItem.addActionListener(e ->Sheet());
            cutItem.addActionListener(e ->CutItem());
            deleteItem.addActionListener(e ->DeleteItem());
            pasteItem.addActionListener(e ->Paste());
            vars.addActionListener(e ->     Vars());

            Setting.addActionListener(e ->Setting());
           
            
        
        this.add(shetItem);
        this.add(DeleteSheet.menuItem());
        this.addSeparator(); 
        this.add(copyItem);
        this.add(pasteItem);
        this.addSeparator(); 
        this.add(cutItem);
        this.add(deleteItem);
        this.addSeparator(); 
        if(App.session().selectedFbdStart!=null)
        {
            this.add(vars);
            cutItem.setEnabled(true);
            deleteItem.setEnabled(true);
            pasteItem.setEnabled(true);
        }
        if(hasView(App.session().selectedFbdStart))
        {
            JMenuItem toHmi = new JMenuItem("Move to HMI");
            if (!HmiTransfer.canMove(App.session().selectedFbdStart)) {
                toHmi.setEnabled(false);
                toHmi.setToolTipText("Fill in the block's variables first (Vars)");
            }
            toHmi.addActionListener(e -> new MoveToHmi().Action());
            this.addSeparator();
            this.add(toHmi);
        }
        this.addSeparator();
        if (isBuiltIn(App.session().selectedFbdStart)) {
            Setting.setEnabled(false);
            Setting.setToolTipText("Built-in block (GUnits.xml): its view cannot be edited");
        }
        this.add(Setting);
    }
    
    
    /** A block with graphics and variables: "Move to HMI" is listed for it. */
    private static boolean hasView(FBD fbd) {
        return fbd != null && fbd.lists != null && !fbd.lists.isEmpty()
                && fbd.instruction != null && fbd.instruction.operands != null
                && !fbd.instruction.operands.isEmpty();
    }

    public void addMenuItem(String title, ActionListener action) {
        JMenuItem item = new JMenuItem(title);
        item.addActionListener(action);
        this.add(item);
    }

    public void Vars()
    {
        new FBDVariales(App.frame,App.session().selectedFbdStart).setVisible(true);
    }

    public void Sheet()
    {
        SheetDialog dialog = new SheetDialog(App.frame);
        dialog.setVisible(true);
    }


    public void Paste()
    {
        new AddFBD().Paste();
    }


    public void CutItem() {
        remove(true);
    }

    public void DeleteItem() {
        remove(false);
    }

    /** Removes the selected element, or the whole rung / branch block it opens or closes. */
    private void remove(boolean toClipboard) {
        FBD slct = App.session().selectedFbdStart;
        Task task = App.session().currentTask();

        if (slct == null || slct.instruction == null || task == null || task.Program == null) {
            return;
        }

        LDRange range = LDRange.of(task.Program, slct.instruction.StartIndex);
        if (range == null) {
            return;
        }

        if (toClipboard) {
            String cutText = task.Program.substring(range.start, range.end);
            Clipboard clipboard = Toolkit.getDefaultToolkit().getSystemClipboard();
            clipboard.setContents(new StringSelection(cutText), null);
        }

        App.session().selectedFbdStart = null;
        App.session().selectedFbdEnd = null;
        App.session().state = 0;

        task.updateProgram(range.removeFrom(task.Program));
    }

    private static String deleteTitle(FBD fbd) {
        String name = (fbd == null || fbd.instruction == null) ? "" : fbd.instruction.name;
        if ("SRG".equals(name) || "ENRG".equals(name)) { return "Delete rung"; }
        if ("BST".equals(name) || "BND".equals(name)) { return "Delete branch"; }
        return "Delete";
    }


    public void Setting()
    {
            if (isBuiltIn(App.session().selectedFbdStart)) { return; }
            CreateFBD dialog = new CreateFBD(App.session().selectedFbdStart);
            dialog.setVisible(true);
    }

    /** A block of GUnits.xml. These take precedence over user library blocks with the same name. */
    private static boolean isBuiltIn(FBD fbd) {
        var model = App.session().model;
        if (fbd == null || fbd.instruction == null || model == null || model.LD == null) { return false; }
        return model.LD.stream().anyMatch(u -> u != null && u.Name != null && u.Name.equals(fbd.instruction.name));
    }
}
