// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.GUI;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;

import java.util.ArrayList;
import java.util.List;
import javax.swing.JButton;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

import org.wia32ide.App;
import org.wia32ide.Childwindows.AddressMapWindow;
import org.wia32ide.Childwindows.LDScript;
import org.wia32ide.Childwindows.LDVarsWindow;
import org.wia32ide.Childwindows.SheetDialog;
import org.wia32ide.Childwindows.BuildDialogs.BuildOptions;
import org.wia32ide.FBD.FBD;
import org.wia32ide.GraphicsLib.Figures;
import org.wia32ide.LDscript.LDInstruction;
import org.wia32ide.LDscript.LDParser;
import org.wia32ide.System.GetCompile;
import org.wia32ide.System.StartOpenSystem.LD_Unit;
import org.wia32ide.TabButtAction.AddFBD;
import org.wia32ide.TabButtAction.AddParralel;
import org.wia32ide.TabButtAction.AddRung;
import org.wia32ide.TabButtAction.AddSheet;
import org.wia32ide.Windows.MainWindow;
import org.wia32ide.Windows.TabPaint;




public class IconButton extends JButton {

    private LD_Unit ldu;
    List<Figures> figures;
    GraphicGUIType type;
    int w,h,x,y;

    /** Undo / redo buttons: grey icon when there is nothing to undo / redo. */
    private List<Figures> figuresOff;
    private Timer stateTimer;
    private boolean stepEnabled;

    private boolean isHistory() { return type == GraphicGUIType.BACKACT || type == GraphicGUIType.FORWACT; }

    /** Buttons that make sense only with an open project (Build, project tree): disabled until a project is open. */
    private boolean isProjectBound() { return type == GraphicGUIType.BUILD || type == GraphicGUIType.PROJTREE; }

    /** The project tree button shows whether the tree is open (a light plate behind the icon). */
    private boolean treeShown;

    private static boolean canStep(boolean undo) {
        org.wia32ide.Project.Task t = App.session().currentTask();
        if (t == null) { return false; }
        return undo ? t.canUndo() : t.canRedo();
    }

    private void historyStep(boolean undo) {
        org.wia32ide.Project.Task t = App.session().currentTask();
        if (t == null) { return; }
        boolean done = undo ? t.undo() : t.redo();
        if (done) {
            // blocks were rebuilt: the old selection points to blocks that no longer exist
            App.session().selectedFbdStart = null;
            App.session().selectedFbdEnd = null;
            App.session().state = 0;
        }
        updateStepState();
    }

    private void updateStepState() {
        boolean on = isHistory() ? canStep(type == GraphicGUIType.BACKACT) : App.session().project != null;
        boolean open = type == GraphicGUIType.PROJTREE && MainWindow.isProjectTreeOpen();
        if (on != stepEnabled || on != isEnabled() || open != treeShown) {
            stepEnabled = on;
            treeShown = open;
            setEnabled(on);
            repaint();
        }
    }


    public IconButton(GraphicGUIType type, List<Figures> figures,int x,int y ,int w,int h) { 
    super();
    setPreferredSize(new Dimension(w,h));
    setBounds(x,y,w,h); 
    setContentAreaFilled(false); 
    this.type = type;
    this.figures = figures;
    ldu=null;

    if (type == GraphicGUIType.ADDRMAP) { setToolTipText("Address map (Modbus)"); }

    if (isHistory() || isProjectBound()) {
        if (isHistory()) {
            figuresOff = IconFactory.getIcon(type, false);
            setToolTipText(type == GraphicGUIType.BACKACT ? "Undo" : "Redo");
        } else {
            setToolTipText(type == GraphicGUIType.BUILD ? "Build" : "Project tree");
        }
        setEnabled(false);
        stateTimer = new Timer(150, ev -> updateStepState());
        stateTimer.start();
    }



                this.addActionListener(new ActionListener() 
                {
                            @Override
                            public void actionPerformed(ActionEvent e) 
                            {           


                                    switch (type) 
                                    {
                                        case VARS: new LDVarsWindow(App.frame,"Vars",true).setVisible(true); break;
                                        case ADDRMAP: new AddressMapWindow(App.frame).setVisible(true);                 break;
                                        case BACKACT:   historyStep(true);                                              break;
                                        case FORWACT:   historyStep(false);                                             break;
                                        case BUILD:        new BuildOptions(App.frame).setVisible(true);                  break;
                                        case SCRIPT:  new LDScript().setVisible(true);                                    break;
                                        case INFO:    App.session().viewState++;  if(App.session().viewState>2){App.session().viewState=0;}                break;
                                        case NEWPROECT: org.wia32ide.System.MenuActionFactory.newProject();               break;
                                        case OPEN:    org.wia32ide.System.MenuActionFactory.Action();                        break;
                                        case SAVE:    org.wia32ide.System.MenuActionFactory.saveProject();                   break;
                                        case PROJTREE:
                                              MainWindow.toggleProjectTree();
                                              updateStepState();
                                        break;
                                        case SETPROG: 
                                        
                                       // org.wia32ide.System.MenuActionFactory.createCompileAction().actionPerformed(null);  
                                       
                                              MainWindow.toggleProgrammer();
                                        
                                        break;
                                        default:
                                        break;                    
                                      }                      
 
                            }
                 });
















}
    
    public IconButton(LD_Unit ldu) {
        super();
        setPreferredSize(new Dimension(20, 20));
        setContentAreaFilled(false); 
        this.ldu = ldu;
        
        
        this.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) 
            {

                           // if(App.session().project.Type.equals("LD")){return;}

                                if(ldu!=null)
                                {
                                    if(ldu.Name.equals("SHEET"))
                                    {
                                       // new AddSheet().Action();
                                        new SheetDialog(App.frame).setVisible(true);
                                        return;
                                    }
                                    if(ldu.Name.equals("RNG"))
                                    {
                                        new AddRung();
                                        return;
                                    }


                                    if(ldu.Name.equals("BRANCH"))
                                    {
                                        App.session().selectedFbdStart=null;
                                        App.session().selectedFbdEnd=null;
                                        App.session().state=1;
                                        return;
                                    }
                                      if(ldu.Name.equals("PARALLEL"))
                                    {
                                        new AddParralel();
                                        return;
                                    }
                                    else
                                    {

                                             new AddFBD().Action(ldu);
                              

                                    }


                                        return;
                                }

                                


                                        
                                    

                                    
                                
                                        
                                            
                                            

                                            
                      

            }
        });
    }
    
    @Override
    public void removeNotify() {
        if (stateTimer != null) { stateTimer.stop(); }
        super.removeNotify();
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics g2 = g.create();

        if (treeShown) {
            g2.setColor(new Color(255, 255, 255, 60));
            g2.fillRoundRect(0, 0, getWidth(), getHeight(), 8, 8);
        }
        if (isProjectBound() && !isEnabled()) {      // unavailable: faded icon
            ((Graphics2D) g2).setComposite(AlphaComposite.SrcOver.derive(0.35f));
        }

        if (ldu!=null && ldu.icon != null) {
            for (Figures figure : ldu.icon) {
                figure.Draw(g2, 0, 0);
            }
        }
        else if (figures!=null) {

            List<Figures> src = (isHistory() && !stepEnabled && figuresOff != null) ? figuresOff : figures;

            for (Figures figure : src) {

                if(figure==null){continue;}
              
                figure.Draw(g2, 0, 0);
            }
            
        }
    }
    
    
}