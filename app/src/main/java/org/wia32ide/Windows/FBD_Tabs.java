// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.Windows;

import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.Font;
import java.util.List;

import javax.swing.JTabbedPane;

import org.wia32ide.GUI.IconButton;
import org.wia32ide.System.StartOpenSystem.LD_Unit;

public class FBD_Tabs extends JTabbedPane {  // Should extend JTabbedPane, not implement
    
    private List<List<LD_Unit>> ldUnits;
    
    public FBD_Tabs(List<List<LD_Unit>> ldUnits)
    {
        this.ldUnits = ldUnits;
        // one row on every system: wider fonts (Linux) would wrap the tabs and the fixed height cuts them
        this.setTabLayoutPolicy(JTabbedPane.SCROLL_TAB_LAYOUT);
        this.setFont(getFont().deriveFont(Font.PLAIN, 11f));
    }
    
    public void initializeTabs()
    {
        
        this.removeAll();
        
        this.setBounds(Math.max(MainWindow.workx, 170),0, 700, 65);
        
          
        
        for (int i = 0; i < ldUnits.size(); i++) {
            List<LD_Unit> unitGroup = ldUnits.get(i);
            if (unitGroup == null || unitGroup.isEmpty()) { continue; }   // never create an empty tab

            String tabName = unitGroup.get(0).Group;
            if (tabName == null || tabName.isBlank()) { continue; }       // unit without a group: no tab
    
            FBD_Panel fbdPanel = new FBD_Panel(unitGroup);
            
            this.addTab(tabName, fbdPanel);
        }

                this.repaint();

    }
    

    
    public void setLdUnits(List<List<LD_Unit>> ldUnits) {
        this.ldUnits = ldUnits;
        initializeTabs(); 
    }
    
    public List<List<LD_Unit>> getLdUnits() {
        return ldUnits;
    }
}










//-----------------------------------------------PANEL------------------------------------------------------------------
class FBD_Panel extends javax.swing.JPanel {
    private List<LD_Unit> units;
    
    public FBD_Panel(List<LD_Unit> units) {
        this.units = units;
        this.setBackground(Color.WHITE);
        this.setBounds(0,0,200,70);
        this.setLayout(new FlowLayout(FlowLayout.LEFT, 20, 10));
        initializeComponents();
    }
    
    private void initializeComponents() {

       
               
               for (LD_Unit item : units) 
               {              
                        IconButton button = new IconButton(item);
                        
                        this.add(button);
               }

    }
}
