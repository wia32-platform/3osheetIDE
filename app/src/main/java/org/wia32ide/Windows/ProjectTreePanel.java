// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.Windows;

import java.awt.BorderLayout;
import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.event.TreeSelectionEvent;
import javax.swing.event.TreeSelectionListener;
import javax.swing.tree.*;

import org.wia32ide.App;
import org.wia32ide.CreateFBD.CreateFBD;
import org.wia32ide.Project.Task;
import org.wia32ide.Project.UserLibrary;
import org.wia32ide.System.StartOpenSystem.LD_Unit;
import org.wia32ide.TabButtAction.AddFBD;

public class ProjectTreePanel extends JPanel {

    /** Tree node holding a function block from the user library. */
    private static final class FunctionBlockNode {
        final LD_Unit unit;
        FunctionBlockNode(LD_Unit unit) { this.unit = unit; }
        @Override public String toString() {
            return unit.Name == null || unit.Name.isBlank() ? "(unnamed)" : unit.Name;
        }
    }

    /** Informational (non-clickable) line, e.g. "library not set" or a load error. */
    private static final class MessageNode {
        final String text;
        MessageNode(String text) { this.text = text; }
        @Override public String toString() { return text; }
    }

    private JTree tree;
    private DefaultTreeModel treeModel;
    private DefaultMutableTreeNode blocks;
    private DefaultMutableTreeNode tasksNode;
    private DefaultMutableTreeNode sysNode;
    private DefaultMutableTreeNode varsNode;
    private final org.wia32ide.LinkUtil.DeviceListener deviceListener = new org.wia32ide.LinkUtil.DeviceListener() {
        @Override public void onStateChanged() { SwingUtilities.invokeLater(ProjectTreePanel.this::refreshSystemInfo); }
    };

    public ProjectTreePanel() {
        setLayout(new BorderLayout());

        // Tree root
        DefaultMutableTreeNode root = new DefaultMutableTreeNode(App.session().project.Name);

        // Branches
        DefaultMutableTreeNode vars = new DefaultMutableTreeNode("Global Variables");
        DefaultMutableTreeNode tasks = new DefaultMutableTreeNode("Tasks");
        blocks = new DefaultMutableTreeNode("Function Blocks");
        DefaultMutableTreeNode libs = new DefaultMutableTreeNode("Libraries");
        DefaultMutableTreeNode sys = new DefaultMutableTreeNode("System Info");
        varsNode = vars;
        tasksNode = tasks;
        sysNode = sys;

        tasks.add(new DefaultMutableTreeNode("New"));
        for (Task iter : App.session().project.Tasks) {
            tasks.add(new DefaultMutableTreeNode(iter.Name));
        }

        fillBlocks();

        libs.add(new DefaultMutableTreeNode("Standard"));
        libs.add(new DefaultMutableTreeNode("User Defined"));

        // Global Variables (inputs, outputs, system) and System Info are built from the project, the target and the OS
        fillInfo(vars, ProjectInfo.globalVariables());
        fillInfo(sys, ProjectInfo.systemInfo());

        root.add(vars);
        root.add(tasks);
        root.add(blocks);
        root.add(libs);
        root.add(sys);

        // Create the tree
        treeModel = new DefaultTreeModel(root);
        tree = new JTree(treeModel) {
            @Override public String getToolTipText(java.awt.event.MouseEvent ev) {
                TreePath p = getPathForLocation(ev.getX(), ev.getY());
                return p == null ? null : String.valueOf(((DefaultMutableTreeNode) p.getLastPathComponent()).getUserObject());
            }
        };
        ToolTipManager.sharedInstance().registerComponent(tree);
        tree.setRootVisible(true);
        tree.setShowsRootHandles(true);

        // the two information branches are read again each time they are opened
        tree.addTreeWillExpandListener(new javax.swing.event.TreeWillExpandListener() {
            @Override public void treeWillExpand(javax.swing.event.TreeExpansionEvent e) {
                Object last = e.getPath().getLastPathComponent();
                if (last == varsNode) refreshVariables();
                else if (last == sysNode) refreshSystemInfo();
            }
            @Override public void treeWillCollapse(javax.swing.event.TreeExpansionEvent e) { }
        });

        // Add the selection event handler
        tree.addTreeSelectionListener(new TreeSelectionListener() {
            @Override
            public void valueChanged(TreeSelectionEvent e) {
                // Get the selected node
                DefaultMutableTreeNode selectedNode = (DefaultMutableTreeNode) tree.getLastSelectedPathComponent();
                
                if (selectedNode == null) {
                    return; // Nothing selected
                }
                
                // Get the node object and its path
                Object nodeObject = selectedNode.getUserObject();
                TreePath path = e.getPath();
                
                // Handle the selection
                handleTreeSelection(selectedNode, nodeObject, path);
            }
        });

        // A MouseListener can be added to handle double clicks
        tree.addMouseListener(new java.awt.event.MouseAdapter() {
            public void mouseClicked(java.awt.event.MouseEvent evt) {
                if (evt.getClickCount() == 2) { // Double click
                    TreePath path = tree.getPathForLocation(evt.getX(), evt.getY());
                    if (path != null) {
                        DefaultMutableTreeNode node = (DefaultMutableTreeNode) path.getLastPathComponent();
                        Object nodeObject = node.getUserObject();
                        handleDoubleClick(node, nodeObject, path);
                    }
                }
            }
        });

        // Context menu of the Function Blocks branch: choosing the library file
        tree.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override public void mousePressed(java.awt.event.MouseEvent evt) { maybeShowPopup(evt); }
            @Override public void mouseReleased(java.awt.event.MouseEvent evt) { maybeShowPopup(evt); }
        });

        // Add to the scroll pane and the panel
        // No visible scroll bars: the tree is wide enough, long lines show in a tooltip, the mouse wheel still scrolls
        JScrollPane scroll = new JScrollPane(tree);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setVerticalScrollBarPolicy(ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED);
        scroll.getVerticalScrollBar().setPreferredSize(new java.awt.Dimension(0, 0));   // hidden, but the wheel keeps working
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        add(scroll, BorderLayout.CENTER);
    }

    /** Adds a new task to the "Tasks" branch without rebuilding the tree. */
    public void addTaskNode(org.wia32ide.Project.Task task) {
        treeModel.insertNodeInto(new DefaultMutableTreeNode(task.Name), tasksNode, tasksNode.getChildCount());
    }

    /** Removes a task from the "Tasks" branch. */
    public void removeTaskNode(int index) {
        int child = index + 1;   // the first child is "New"
        if (child < tasksNode.getChildCount()) {
            treeModel.removeNodeFromParent((DefaultMutableTreeNode) tasksNode.getChildAt(child));
        }
    }

    /** Puts the lines of {@link ProjectInfo} under the node (the old children are removed). */
    private static void fillInfo(DefaultMutableTreeNode parent, List<ProjectInfo.Item> items) {
        parent.removeAllChildren();
        for (ProjectInfo.Item item : items) parent.add(infoNode(item));
    }

    private static DefaultMutableTreeNode infoNode(ProjectInfo.Item item) {
        DefaultMutableTreeNode n = new DefaultMutableTreeNode(item);
        for (ProjectInfo.Item c : item.children) n.add(infoNode(c));
        return n;
    }

    /** The branches below the node that are open now, as paths of keys ("Target/Device"), so they can be opened again. */
    private java.util.Set<String> openBranches(DefaultMutableTreeNode node) {
        java.util.Set<String> open = new java.util.HashSet<>();
        var e = tree.getExpandedDescendants(new TreePath(node.getPath()));
        while (e != null && e.hasMoreElements()) open.add(keyPath(e.nextElement(), node));
        return open;
    }

    /** The keys of the nodes of the path below {@code from}: "OS/Settings". */
    private static String keyPath(TreePath p, DefaultMutableTreeNode from) {
        StringBuilder sb = new StringBuilder();
        boolean in = false;
        for (Object o : p.getPath()) {
            if (in) {
                Object u = ((DefaultMutableTreeNode) o).getUserObject();
                sb.append('/').append(u instanceof ProjectInfo.Item it ? it.key() : String.valueOf(u));
            }
            if (o == from) in = true;
        }
        return sb.toString();
    }

    private void reopen(DefaultMutableTreeNode branch, DefaultMutableTreeNode node, java.util.Set<String> open) {
        for (int i = 0; i < node.getChildCount(); i++) {
            DefaultMutableTreeNode c = (DefaultMutableTreeNode) node.getChildAt(i);
            if (c.isLeaf()) continue;
            if (open.contains(keyPath(new TreePath(c.getPath()), branch))) tree.expandPath(new TreePath(c.getPath()));
            reopen(branch, c, open);
        }
    }

    private static boolean isUnder(DefaultMutableTreeNode node, DefaultMutableTreeNode branch) {
        for (TreeNode n = node; n != null; n = n.getParent()) if (n == branch) return true;
        return false;
    }

    /** Reads "Global Variables" again (the target or the OS may have changed); the open branches stay open. */
    public void refreshVariables() {
        var open = openBranches(varsNode);
        fillInfo(varsNode, ProjectInfo.globalVariables());
        treeModel.nodeStructureChanged(varsNode);
        reopen(varsNode, varsNode, open);
    }

    /** Reads "System Info" again; the open branches stay open. */
    public void refreshSystemInfo() {
        var open = openBranches(sysNode);
        fillInfo(sysNode, ProjectInfo.systemInfo());
        treeModel.nodeStructureChanged(sysNode);
        reopen(sysNode, sysNode, open);
    }

    @Override
    public void addNotify() {
        super.addNotify();
        org.wia32ide.App.device().addListener(deviceListener);
    }

    @Override
    public void removeNotify() {
        org.wia32ide.App.device().removeListener(deviceListener);
        super.removeNotify();
    }

    /** Fills "Function Blocks": "New" + blocks from the project's library file. */
    private void fillBlocks() {
        blocks.add(new DefaultMutableTreeNode("New"));

        var project = App.session().project;
        String libraryPath = project == null ? null : project.LibraryPath;
        if (libraryPath == null || libraryPath.isBlank()) {
            blocks.add(new DefaultMutableTreeNode(new MessageNode("(no library: right-click to set)")));
            return;
        }
        String error = App.session().userLibraryError();
        if (error != null) {
            blocks.add(new DefaultMutableTreeNode(new MessageNode("(library error: " + error + ")")));
            return;
        }
        List<LD_Unit> units = App.session().userUnits();
        if (units.isEmpty()) {
            blocks.add(new DefaultMutableTreeNode(new MessageNode("(library is empty)")));
        }
        for (LD_Unit unit : units) {
            blocks.add(new DefaultMutableTreeNode(new FunctionBlockNode(unit)));
        }
    }

    /** Re-reads the library file and refreshes the "Function Blocks" branch. */
    public void reloadBlocks() {
        App.session().reloadUserUnits();
        blocks.removeAllChildren();
        fillBlocks();
        treeModel.nodeStructureChanged(blocks);
        tree.expandPath(new TreePath(blocks.getPath()));
    }

    private void maybeShowPopup(java.awt.event.MouseEvent evt) {
        if (!evt.isPopupTrigger()) return;
        TreePath path = tree.getPathForLocation(evt.getX(), evt.getY());
        if (path == null) return;
        DefaultMutableTreeNode node = (DefaultMutableTreeNode) path.getLastPathComponent();
        if (isUnder(node, sysNode)) {
            tree.setSelectionPath(path);
            showTargetMenu(evt);
            return;
        }
        if (isUnder(node, varsNode)) {
            tree.setSelectionPath(path);
            showVariablesMenu(evt, node);
            return;
        }
        if (node != blocks && node.getParent() != blocks) return;

        tree.setSelectionPath(path);
        JPopupMenu menu = new JPopupMenu();
        if (node.getUserObject() instanceof FunctionBlockNode fb) {
            JMenuItem insert = new JMenuItem("Insert into diagram");
            insert.addActionListener(e -> insertBlock(fb.unit));
            menu.add(insert);
            JMenuItem replace = new JMenuItem("Replace view");
            replace.setToolTipText("Redraw the block selected on the HMI with this block's graphics");
            replace.setEnabled(selectedHmiPanel() != null);
            replace.addActionListener(e -> replaceView(fb.unit));
            menu.add(replace);
            menu.addSeparator();
        }
        JMenuItem set = new JMenuItem("Set library...");
        set.addActionListener(e -> chooseLibrary());
        menu.add(set);

        boolean hasLibrary = App.session().project != null
                && App.session().project.LibraryPath != null
                && !App.session().project.LibraryPath.isBlank();
        if (hasLibrary) {
            JMenuItem reload = new JMenuItem("Reload library");
            reload.addActionListener(e -> reloadBlocks());
            menu.add(reload);
            JMenuItem clear = new JMenuItem("Clear library");
            clear.addActionListener(e -> {
                App.session().project.LibraryPath = null;
                reloadBlocks();
            });
            menu.add(clear);
        }
        menu.show(tree, evt.getX(), evt.getY());
    }

    /** Redraws what depends on the target and the OS: the inputs and outputs and the System Info. */
    public void refreshTargetNode() {
        refreshVariables();
        refreshSystemInfo();
    }

    /** Context menu of a variable of "Global Variables": copy its name. */
    private void showVariablesMenu(java.awt.event.MouseEvent evt, DefaultMutableTreeNode node) {
        JPopupMenu menu = new JPopupMenu();
        if (node.getUserObject() instanceof ProjectInfo.Item it && it.copy != null) {
            JMenuItem copy = new JMenuItem("Copy name: " + it.copy);
            copy.addActionListener(e -> copyName(it.copy));
            menu.add(copy);
            menu.addSeparator();
        }
        JMenuItem refresh = new JMenuItem("Refresh");
        refresh.addActionListener(e -> refreshVariables());
        menu.add(refresh);
        menu.show(tree, evt.getX(), evt.getY());
    }

    private void copyName(String name) {
        java.awt.Toolkit.getDefaultToolkit().getSystemClipboard()
                .setContents(new java.awt.datatransfer.StringSelection(name), null);
    }

    /** Context menu of "System Info": choose the target device of the project. */
    private void showTargetMenu(java.awt.event.MouseEvent evt) {
        var project = App.session().project;
        if (project == null) return;
        JPopupMenu menu = new JPopupMenu();
        JMenuItem refresh = new JMenuItem("Refresh");
        refresh.addActionListener(e -> refreshTargetNode());
        menu.add(refresh);
        menu.addSeparator();
        for (String name : org.wia32ide.System.StartOpenSystem.Targets.builtinNames()) {
            JMenuItem item = new JMenuItem("Target: " + name);
            item.addActionListener(e -> {
                project.TargetRef = org.wia32ide.System.StartOpenSystem.Targets.BUILTIN_PREFIX + name;
                refreshTargetNode();
            });
            menu.add(item);
        }
        JMenuItem file = new JMenuItem("Load target from file...");
        file.addActionListener(e -> chooseTargetFile());
        menu.add(file);
        menu.addSeparator();
        JMenuItem settings = new JMenuItem("Project settings...");
        settings.addActionListener(e -> org.wia32ide.System.MenuActionFactory.openProjectSettings());
        menu.add(settings);
        menu.show(tree, evt.getX(), evt.getY());
    }

    /** Lets the user pick a target XML; the path is stored in the project (saved with it). */
    private void chooseTargetFile() {
        var project = App.session().project;
        if (project == null) return;
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Target device file");
        chooser.addChoosableFileFilter(new FileNameExtensionFilter("Target device (*.xml)", "xml"));
        if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;

        String ref = org.wia32ide.System.StartOpenSystem.Targets
                .refForFile(chooser.getSelectedFile().toPath(), App.session().projectPath);
        try {
            org.wia32ide.System.StartOpenSystem.Targets.resolve(ref, App.session().projectPath);
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Target device", JOptionPane.WARNING_MESSAGE);
            return;
        }
        project.TargetRef = ref;
        refreshTargetNode();
    }

    /** The HMI tab that is open and has a block selected, or null. */
    private static org.wia32ide.Windows.TabPaint selectedHmiPanel() {
        Task t = App.session().currentTask();
        if (t == null || !"SCH".equals(t.Type) || org.wia32ide.Windows.MainWindow.work == null) return null;
        try {
            var panel = org.wia32ide.Windows.MainWindow.work.getCurrentPaintPanel();
            return panel != null && panel.mousemenu.selectedHmiBlock() != null ? panel : null;
        } catch (RuntimeException ex) {
            return null;   // the selected tab is not a drawing tab
        }
    }

    /** "Replace view": the block selected on the HMI gets the graphics of the chosen library block. */
    private void replaceView(LD_Unit unit) {
        var panel = selectedHmiPanel();
        if (panel == null) {
            JOptionPane.showMessageDialog(this,
                    "Open an HMI (SCH) sheet and select a block on it first.",
                    "Replace view", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        panel.mousemenu.replaceSelectedView(unit);
    }

    private static boolean hasPaintPanel() {
        Task t = App.session().currentTask();
        return t != null && "LD".equals(t.Type);
    }

    /**
     * Inserts the block after the element selected in the ladder diagram, exactly like the
     * function block buttons of the tabs do.
     */
    private void insertBlock(LD_Unit unit) {
        var project = App.session().project;
        if (project == null || !"LD".equals(project.Type) || !hasPaintPanel()) {
            JOptionPane.showMessageDialog(this, "Open a ladder (LD) task first.",
                    "Function block", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        if (unit.Name == null || !unit.Name.matches("[A-Za-z0-9_]+")) {
            JOptionPane.showMessageDialog(this,
                    "The block name \"" + unit.Name + "\" cannot be used in a ladder script:\n"
                    + "only letters, digits and '_' are allowed.",
                    "Function block", JOptionPane.WARNING_MESSAGE);
            return;
        }
        if (App.session().selectedFbdStart == null) {
            JOptionPane.showMessageDialog(this, "Select an element in the diagram first.",
                    "Function block", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        new AddFBD().Action(unit);
    }

    /** Lets the user pick the library XML; the path is stored in the project (saved with it). */
    private void chooseLibrary() {
        var project = App.session().project;
        if (project == null) return;

        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Function block library");
        chooser.addChoosableFileFilter(new FileNameExtensionFilter("Function block library (*.xml)", "xml"));
        Path current = UserLibrary.resolve(project.LibraryPath, App.session().projectPath);
        if (current != null && current.getParent() != null) {
            chooser.setCurrentDirectory(current.getParent().toFile());
        }
        if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;

        File file = chooser.getSelectedFile();
        project.LibraryPath = UserLibrary.toStoredPath(file.toPath(), App.session().projectPath);
        reloadBlocks();
    }


    private void handleTreeSelection(DefaultMutableTreeNode node, Object nodeObject, TreePath path) {

        if (nodeObject instanceof String) {
            String nodeName = (String) nodeObject;
            
            switch (nodeName) {
                case "New":

                    break;

            }
            

            for (Task task : App.session().project.Tasks) {
                if (task.Name.equals(nodeName)) {

                    break;
                }
            }
        }
    }


    private void handleDoubleClick(DefaultMutableTreeNode node, Object nodeObject, TreePath path) {

        if ("New".equals(nodeObject)) {
 
            CreateFBD dialog = new CreateFBD(null);
            dialog.onSaved = this::reloadBlocks;
            dialog.setVisible(true);


        } else if (nodeObject instanceof FunctionBlockNode fb) {

            insertBlock(fb.unit);

        } else if (nodeObject instanceof ProjectInfo.Item it && it.copy != null) {

            copyName(it.copy);      // a variable of Global Variables: double click copies its name
        }
    }
}