// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.Windows;
import javax.swing.JFrame;
import javax.swing.JMenuBar;
import javax.swing.JPanel;
import javax.swing.border.Border;

import org.wia32ide.App;
import org.wia32ide.LinkUtil.ComPortPanel;
import org.wia32ide.System.MainMenu;


public class MainWindow {
    public static JPanel header;
    public static CustomWorkPanel work;
    public static JMenuBar menuBar;
    public static JFrame mframe;
    Border border;
    static public int workw,workh,workx,worky;

    public static final int PROGRAMMER_WIDTH = 340;
    private static ComPortPanel programmer;
    
    
   
    
    
    public static void EmptyInit(JFrame frame) {

        workw = App.screenWidth-(App.screenWidth/10);
        workh = App.screenHeight-(App.screenHeight/6);

        workx =(App.screenWidth/11);
        worky =(App.screenHeight / 12)+3;
        
        
    	  mframe = frame;
 
        menuBar = MainMenu.build();      // File, Edit, Project, Build, Tools, About
        
        mframe.setJMenuBar(menuBar);
        mframe.setSize(App.screenWidth, App.screenHeight);

        
         header = new Header(App.screenWidth, App.screenHeight / 12,0, menuBar.getHeight() + 2);
         mframe.add(header);

         MainWindow.work=new CustomWorkPanel(workw,workh,workx,worky);
         MainWindow.mframe.add(work);
         
         



    }



    
    
    


    /** COM port panel; null until it is opened for the first time. */
    public static ComPortPanel getProgrammer() {
        return programmer;
    }

    /** Shows / hides the project tree on the left; the work area gets wider or narrower. */
    public static void toggleProjectTree() {
        if (work != null) work.toggleProjectTree();
    }

    public static boolean isProjectTreeOpen() {
        return work != null && work.isProjectTreeOpen();
    }

    /** Shows or hides the programmer panel on the right; the work area narrows accordingly. */
    public static void toggleProgrammer() {
        if (mframe == null || work == null) return;

        if (programmer == null) {
            programmer = new ComPortPanel(App.device());
        }

        if (programmer.getParent() == null) {
            work.setRightInset(PROGRAMMER_WIDTH);
            programmer.setBounds(workx + workw - PROGRAMMER_WIDTH, worky, PROGRAMMER_WIDTH, workh);
            mframe.add(programmer);
        } else {
            mframe.remove(programmer);
            work.setRightInset(0);
        }
        mframe.revalidate();
        mframe.repaint();
    }

}
