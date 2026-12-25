// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.Childwindows;

import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPopupMenu;

import org.w3c.dom.events.MouseEvent;
import org.wia32ide.App;
import org.wia32ide.CreateFBD.CreateFBD;
import org.wia32ide.TabButtAction.DeleteSheet;
import org.wia32ide.Project.HmiTransfer;
import org.wia32ide.Project.Task;

public class MenuMouse extends JPopupMenu{
    // HMI: block being dragged (all figures with this Block move together)
    public String dragBlock;
    public  int dragX, dragY;
    // HMI: block selected with the mouse (highlighted, can be deleted)
    public String selectedBlock;
    Task task;
      public MenuMouse(Task task)
      {

            this.task=task;

      }


    private void fillHmiMenu(JPopupMenu menu)
    {
        JMenuItem sheet = new JMenuItem("Sheet");
        sheet.addActionListener(a -> new SheetDialog(App.frame).setVisible(true));
        menu.add(sheet);
        menu.add(DeleteSheet.menuItem());
        menu.addSeparator();
        JMenuItem edit = new JMenuItem("Edit scheme...");
        edit.addActionListener(a -> editHmiScheme());
        menu.add(edit);
        if (selectedBlock != null)
        {
            menu.addSeparator();
            JMenuItem del = new JMenuItem("Delete \"" + selectedBlock + "\" from HMI");
            del.addActionListener(a -> deleteSelectedBlock());
            menu.add(del);
        }
    }


    public void editHmiScheme()
    {
        if (task == null || !"SCH".equals(task.Type)) { return; }
        CreateFBD.editHmi(task, () -> { dragBlock = null; repaint(); });
    }

        /** HMI: id of the block selected with the mouse, or null (also null on a non-HMI tab). */
    public String selectedHmiBlock()
    {
        return task != null && "SCH".equals(task.Type) ? selectedBlock : null;
    }



        /** HMI: removes the selected block (all its figures) after a confirmation. */
    public void deleteSelectedBlock()
    {
        if (!"SCH".equals(task.Type) || selectedBlock == null) { return; }
        String id = selectedBlock;
        int ok = JOptionPane.showConfirmDialog(this,
                "Delete block \"" + id + "\" from the HMI?\nThe ladder block it was taken from stays unchanged.",
                "Delete from HMI", JOptionPane.OK_CANCEL_OPTION, JOptionPane.QUESTION_MESSAGE);
        if (ok != JOptionPane.OK_OPTION) { return; }
        HmiTransfer.deleteBlock(task, id);
        selectedBlock = null;
        dragBlock = null;
        repaint();
    }


        /**
     * HMI: "Replace view" - redraws the selected block with the graphics of a function block;
     * its variables are copied to the new view.
     */
    public void replaceSelectedView(org.wia32ide.System.StartOpenSystem.LD_Unit unit)
    {
        String id = selectedHmiBlock();
        if (id == null)
        {
            JOptionPane.showMessageDialog(this, "Select a block on the HMI first.",
                    "Replace view", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        try
        {
            int missing = HmiTransfer.replaceView(task, id, unit);
            if (missing > 0)
            {
                JOptionPane.showMessageDialog(this,
                        "The new view has " + missing + " more variable(s) than the block;\n"
                        + "they are left empty.", "Replace view", JOptionPane.INFORMATION_MESSAGE);
            }
        }
        catch (IllegalArgumentException ex)
        {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Replace view", JOptionPane.WARNING_MESSAGE);
        }
        dragBlock = null;
        repaint();
    }

    public void showHmiMenu(java.awt.event.MouseEvent e, int mouseX,int  mouseY)
    {
        selectedBlock = HmiTransfer.blockAt(task, mouseX, mouseY);
        repaint();
        JPopupMenu menu = new JPopupMenu();
        fillHmiMenu(menu);
        menu.show(e.getComponent(), e.getX(), e.getY());
    }





    
}
