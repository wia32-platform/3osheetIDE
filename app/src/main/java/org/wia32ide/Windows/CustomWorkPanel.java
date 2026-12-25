// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.Windows;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import javax.swing.BorderFactory;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.SwingUtilities;
import javax.swing.event.ChangeEvent;
import javax.swing.event.ChangeListener;

import org.wia32ide.App;
import org.wia32ide.GUI.GraphicGUIType;
import org.wia32ide.GUI.IconButton;
import org.wia32ide.GUI.IconFactory;
import org.wia32ide.Models.LD_UnitGrouper;
import org.wia32ide.Project.Task;

public class CustomWorkPanel extends JPanel {

    public JTabbedPane tabbedPane;
    private int w, h, x, y;
    private int rightInset = 0;

    /** Width of the project tree panel on the left (the work area is pushed to the right while it is open). */
    public static final int TREE_WIDTH = 300;
    private static final int LEFT_MARGIN = 10;
    private static final int TREE_GAP = 6;
    /** Open or collapsed; kept when another project is opened. */
    private static boolean treeOpen = true;
    public  JScrollPane scrollPane;

    /** Header components added for the open project (block tabs, buttons); removed on re-init. */
    private final java.util.List<Component> headerExtras = new java.util.ArrayList<>();
    /** Left project tree of the open project; removed when another project is opened. */
    private ProjectTreePanel projectTree;
    
    public CustomWorkPanel(int w, int h, int x, int y) {
        this.w = w;
        this.h = h;
        this.x = x;
        this.y = y;

    }
    
    /** Narrows the work area on the right (room for the embedded programmer panel). */
    public void setRightInset(int inset) {
        this.rightInset = Math.max(0, inset);
        if (tabbedPane != null) {   // the UI already exists, apply immediately
            applyBounds();
            this.revalidate();
            this.repaint();
        }
    }

    /** Position of the work area: between the project tree (when it is open) and the programmer panel (when it is open). */
    private void applyBounds() {
        int left  = LEFT_MARGIN + (treeOpen ? TREE_WIDTH + TREE_GAP : 0);
        int right = x + w - rightInset;
        setBounds(left, y, Math.max(200, right - left), h);
        if (projectTree != null) {
            projectTree.setBounds(LEFT_MARGIN, y + 20, TREE_WIDTH, h - 20);
            projectTree.setVisible(treeOpen);
        }
    }

    /** Opens / collapses the project tree. */
    public void toggleProjectTree() {
        if (projectTree == null) return;
        treeOpen = !treeOpen;
        applyBounds();
        revalidate();
        repaint();
        MainWindow.mframe.revalidate();
        MainWindow.mframe.repaint();
    }

    public boolean isProjectTreeOpen() { return treeOpen && projectTree != null; }

    /** Removes what the previous project left in the header and on the left of the frame. */
    private void clearPreviousProject()
    {
        for (Component c : headerExtras) { MainWindow.header.remove(c); }
        headerExtras.clear();
        MainWindow.header.revalidate();
        MainWindow.header.repaint();

        if (projectTree != null) {
            MainWindow.mframe.remove(projectTree);
            projectTree = null;
        }
    }

    public void initUI() 
    {
        clearPreviousProject();
        this.removeAll();
        this.revalidate();
        this.repaint();

        Runtime.getRuntime().gc();
        this.setLayout(new BorderLayout());
        applyBounds();
        
        tabbedPane = new JTabbedPane();


        tabbedPane.addChangeListener(new ChangeListener() {
            @Override
            public void stateChanged(ChangeEvent e) {
                App.session().setCurrentTask(taskOfTab(tabbedPane.getSelectedIndex()));

                App.session().selectedFbdStart=null;
                App.session().selectedFbdEnd=null;
        
            }
        });
                

        
        this.add(tabbedPane, BorderLayout.CENTER);

        if(App.session().project.Type.equals("LD"))
        {
                    LD_UnitGrouper ldg = new LD_UnitGrouper();
                    FBD_Tabs fbdtabs = new FBD_Tabs(    ldg.groupByGroupField(App.session().model.LD)        );
                    fbdtabs.initializeTabs();

                 
                    IconButton icbt = new IconButton(GraphicGUIType.VARS,
                        IconFactory.getIcon(GraphicGUIType.VARS),
                        fbdtabs.getX()+fbdtabs.getWidth()+5,30, 29, 29);


                    IconButton scriptbt = new IconButton(GraphicGUIType.SCRIPT,
                        IconFactory.getIcon(GraphicGUIType.SCRIPT),
                        fbdtabs.getX()+fbdtabs.getWidth()+40,30, 40, 29);


                    IconButton infobt = new IconButton(GraphicGUIType.INFO,
                        IconFactory.getIcon(GraphicGUIType.INFO),
                        scriptbt.getX()+scriptbt.getWidth()+5,30, 29, 29);





                    IconButton mapbt = new IconButton(GraphicGUIType.ADDRMAP,
                        IconFactory.getIcon(GraphicGUIType.ADDRMAP),
                        infobt.getX()+infobt.getWidth()+5,30, 29, 29);

                     MainWindow.header.add(fbdtabs);


                    MainWindow.header.add(icbt);
                    MainWindow.header.add(infobt);
                    MainWindow.header.add(scriptbt);
                    headerExtras.add(fbdtabs);
                    headerExtras.add(icbt);
                    headerExtras.add(infobt);
                    headerExtras.add(scriptbt);
                    MainWindow.header.add(mapbt);
                    headerExtras.add(mapbt);
                
                    MainWindow.header.repaint();

            for(int i = 0; i < App.session().project.Tasks.size(); i++) { addNewPaintTab(App.session().project.Tasks.get(i)); }
   
        }
        else if(App.session().project.Type.equals("ASM"))
        {

            for(int i = 0; i < App.session().project.Tasks.size(); i++) { addNewCodeTab(App.session().project.Tasks.get(i)); }

        }


        App.session().setCurrentTask(taskOfTab(tabbedPane.getSelectedIndex()));

        LeftPanelThrees();



    }


    /** Opens a tab for a task just added to the project, selects it and lists it in the tree. */
    public void addSheet(Task task) {
        if (tabbedPane == null) return;
        // The kind of editor depends on the project type, as in initUI().
        if ("LD".equals(App.session().project.Type)) { addNewPaintTab(task); }
        else if ("ASM".equals(App.session().project.Type)) { addNewCodeTab(task); }
        selectTask(task.Id);
        App.session().setCurrentTask(taskOfTab(tabbedPane.getSelectedIndex()));
        if (projectTree != null) { projectTree.addTaskNode(task); }
        revalidate();
        repaint();
    }

    /** Closes the tab of a task removed from the project; index is its former place in the task list. */
    public void removeSheet(Task task, int index) {
        if (tabbedPane == null) return;
        App.session().selectedFbdStart = null;
        App.session().selectedFbdEnd = null;
        App.session().state = 0;
        for (int i = 0; i < tabbedPane.getTabCount(); i++) {
            if (taskOfTab(i) == task) { tabbedPane.removeTabAt(i); break; }
        }
        App.session().setCurrentTask(taskOfTab(tabbedPane.getSelectedIndex()));
        if (projectTree != null) { projectTree.removeTaskNode(index); }
        revalidate();
        repaint();
    }

    private void addNewCodeTab(Task task) {
    CodeText textArea = new CodeText(task);
    
    JScrollPane rTextScrollPane = CodeText.inScrollPane(textArea);   // with the line numbers
    
    tabbedPane.addTab(task.Name, null, rTextScrollPane, "Assembly code editor");
    
    SwingUtilities.invokeLater(() -> {
        rTextScrollPane.revalidate();
        rTextScrollPane.repaint();
    });
}




    
    private void addNewPaintTab(Task task) {

        TabPaint paintPanel = new TabPaint(task,w+100, h+100);

        scrollPane = new JScrollPane(paintPanel);
        scrollPane.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_ALWAYS);
        scrollPane.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_ALWAYS);
        scrollPane.getVerticalScrollBar().setUnitIncrement(32);
        scrollPane.getVerticalScrollBar().setBlockIncrement(64);
        scrollPane.getViewport().setPreferredSize(new Dimension(w - rightInset - 40, h-90));

        paintPanel.ScrollPoint(scrollPane);

        // scroll pane + zoom bar underneath
        JPanel tab = new JPanel(new BorderLayout());
        tab.add(scrollPane, BorderLayout.CENTER);
        tab.add(new LdZoomBar(paintPanel), BorderLayout.SOUTH);
        
        tabbedPane.addTab(task.Name, null, tab, "Paint area with scrolling");
    }
    

    
    /** The task shown in the tab (LD/SCH paint panel or ASM editor), or null. */
    private Task taskOfTab(int index) {
        if (tabbedPane == null || index < 0 || index >= tabbedPane.getTabCount()) return null;
        JScrollPane sp = scrollOf(tabbedPane.getComponentAt(index));
        if (sp == null) return null;
        java.awt.Component view = sp.getViewport().getView();
        if (view instanceof TabPaint) return ((TabPaint) view).task;
        if (view instanceof CodeText) return ((CodeText) view).task;
        return null;
    }

    /** The scroll pane of a tab: the tab itself (ASM) or its child (LD, next to the zoom bar). */
    private static JScrollPane scrollOf(Component c) {
        if (c instanceof JScrollPane) return (JScrollPane) c;
        if (c instanceof Container) {
            for (Component ch : ((Container) c).getComponents()) {
                if (ch instanceof JScrollPane) return (JScrollPane) ch;
            }
        }
        return null;
    }

    /** Switches to the tab of the task with this ID. */
    public void selectTask(int taskId) {
        for (int i = 0; i < tabbedPane.getTabCount(); i++) {
            Task t = taskOfTab(i);
            if (t != null && t.Id == taskId) { tabbedPane.setSelectedIndex(i); return; }
        }
    }

    /** Updates the tab title after the task was renamed. */
    public void refreshTabTitle(Task task) {
        for (int i = 0; i < tabbedPane.getTabCount(); i++) {
            if (taskOfTab(i) == task) { tabbedPane.setTitleAt(i, task.Name); return; }
        }
    }

    public TabPaint getCurrentPaintPanel() 
    {  
        
        JScrollPane scrollPane = scrollOf(tabbedPane.getSelectedComponent());
        
        return (TabPaint)scrollPane.getViewport().getView();
    }
        
public void changeCurrentPaintPanel(String name) 
{  
    int selectedIndex = tabbedPane.getSelectedIndex();
    
    if (selectedIndex != -1) {
        tabbedPane.setTitleAt(selectedIndex, name);
    }
}


    public CodeText getCurrentText() 
    {  
        
        JScrollPane scrollPane = scrollOf(tabbedPane.getSelectedComponent());
        
        return (CodeText)scrollPane.getViewport().getView();
    }


    /** Redraws the "Target: ..." line of the project tree after the target was changed. */
    public void refreshTargetInTree()
    {
        if (projectTree != null) { projectTree.refreshTargetNode(); }
    }

    private void LeftPanelThrees()
    {


                    SwingUtilities.invokeLater(() -> {
                    MainWindow.header.repaint();

                    if(App.session().project.Type.equals("LD"))
                    {MainWindow.work.getCurrentPaintPanel().repaint();}

                    ProjectTreePanel prj = new ProjectTreePanel();
                    MainWindow.mframe.add(prj);
                    projectTree = prj;
                    applyBounds();      // places the tree and the work area according to open / collapsed


                    MainWindow.mframe.revalidate(); 
                    MainWindow.mframe.repaint();

                   
                });

    }


        
}