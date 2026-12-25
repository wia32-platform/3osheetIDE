// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.Childwindows;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;

import org.wia32ide.App;
import org.wia32ide.Project.Task;

public class LDVarsWindow extends JFrame {
    
    private JComboBox<String> tasksComboBox;
private TypesPanel typesPanel;
private JTextArea dataTextArea;
    
    /** Main window blocked while this one is open, or null. */
    private final JFrame blockedParent;

    /** A JFrame rather than a JDialog, so that the title bar has the maximize button. */
    public LDVarsWindow(JFrame parent, String title, boolean modal) {
        super(title);
        blockedParent = modal ? parent : null;
        if (parent != null) { setIconImages(parent.getIconImages()); }
        initializeWindow(parent);
        addComponents();
    }

    public LDVarsWindow(JFrame parent, String title) { this(parent, title, false); }

    private void initializeWindow(JFrame parent)
    {
        setSize(900, 600);
        setMinimumSize(new Dimension(600, 400));
        setLocationRelativeTo(parent);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
    }

    @Override
    public void setVisible(boolean visible) {
        if (blockedParent != null) { blockedParent.setEnabled(!visible); }
        super.setVisible(visible);
    }

    @Override
    public void dispose() {
        // Re-enable the main window first, so that it can take the focus back.
        if (blockedParent != null) { blockedParent.setEnabled(true); }
        super.dispose();
        if (blockedParent != null) { blockedParent.toFront(); }
    }

protected void addComponents()
{
    JPanel mainPanel = new JPanel(new BorderLayout(5, 5));

    tasksComboBox = new JComboBox<>(App.session().project.getTasksName());
    tasksComboBox.setPreferredSize(new Dimension(getWidth() - 10, 30));
    tasksComboBox.addActionListener(new ActionListener() {
        @Override
        public void actionPerformed(ActionEvent e) {
            updateVariablesDisplay();
        }
    });

    // Types and Data side by side
    JPanel fieldsPanel = new JPanel(new java.awt.GridLayout(1, 2, 10, 0));

    // Types: a list of the sources (OS, function blocks of GUnits, the user library, the types of the project)
    typesPanel = new TypesPanel(typeSources(), App.session().project.DataTypes);

    JPanel dataPanel = new JPanel(new BorderLayout());
    dataPanel.add(new javax.swing.JLabel("Data:"), BorderLayout.NORTH);
    dataTextArea = new JTextArea();
    dataPanel.add(new JScrollPane(dataTextArea), BorderLayout.CENTER);

    fieldsPanel.add(typesPanel);
    fieldsPanel.add(dataPanel);

    JButton save = new JButton("Save");
    save.setPreferredSize(new Dimension(getWidth() - 10, 30));
    
    save.addActionListener(new ActionListener() {
        @Override
        public void actionPerformed(ActionEvent e) {
            String selectedTask = (String) tasksComboBox.getSelectedItem();
            if (selectedTask != null) {

                
                App.session().project.DataTypes = typesPanel.getProjectText();
                String editedVars = dataTextArea.getText();

                  
                if (selectedTask.equals("Global")) 
                {
                    App.session().project.Variables = editedVars;
                } 
                else 
                {
                    for (Task task : App.session().project.Tasks) 
                    {
                        if (task.Name.equals(selectedTask)) {
                            task.Variables = editedVars;
                            break;
                        }
                    }
                }
                dispose();
            }
        }
    });

    mainPanel.add(tasksComboBox, BorderLayout.NORTH);
    mainPanel.add(fieldsPanel, BorderLayout.CENTER);
    mainPanel.add(save, BorderLayout.SOUTH);

    add(mainPanel);

    updateVariablesDisplay();
}


/**
 * The entries of the Types list. The types that the data of the project can use are the OS types, the types of the
 * function blocks (GUnits.xml and the user library) and the types the user writes; the last ones are the only
 * editable entry.
 */
private java.util.List<TypesPanel.Source> typeSources()
{
    org.wia32ide.AppSession session = App.session();
    // the OS of the project (chosen in the Project Settings, saved in the project file)
    String osName = osDisplayName();
    String osSuffix = osName.isEmpty() ? "" : " (" + osName + ")";

    java.util.List<TypesPanel.Source> list = new java.util.ArrayList<>();
    list.add(new TypesPanel.Source("OS types" + osSuffix, false, this::osTypesText));
    list.add(new TypesPanel.Source("OS data" + osSuffix, false, this::osDataText));
    list.add(new TypesPanel.Source("Function blocks (GUnits)", false, () -> {
        String t = org.wia32ide.System.VarSources.unitTypesText(session.model == null ? null : session.model.LD);
        return t.isEmpty() ? "/* the built-in function blocks have no data types */" : t;
    }));
    list.add(new TypesPanel.Source("User library", false, () -> {
        String err = session.userLibraryError();
        if (err != null) return "/* the library could not be read: " + err.strip() + " */";
        String t = org.wia32ide.System.VarSources.unitTypesText(session.userUnits());
        if (!t.isEmpty()) return t;
        boolean has = session.project != null && session.project.LibraryPath != null && !session.project.LibraryPath.isBlank();
        return has ? "/* the library has no data types */"
                   : "/* no user library is set (the project tree: Blocks > Set library...) */";
    }));
    list.add(new TypesPanel.Source("My types (project)", true, null));
    return list;
}

/** The name of the OS of the project for the titles ("" when it is not known). */
private static String osDisplayName()
{
    org.wia32ide.Project.Project project = App.session().project;
    if (project == null || project.OsId == null || project.OsId.isBlank()) return "";
    org.wia32ide.System.StartOpenSystem.OsCatalog.Entry e = org.wia32ide.System.StartOpenSystem.OsCatalog.find(project.OsId);
    if (e != null) return e.name;
    return project.OsName == null || project.OsName.isBlank() ? project.OsId : project.OsName;
}

/** Why the OS cannot be shown linked with the target (set by {@link #osLinked}), or null. */
private String osLinkNote;

/** The OS of the project as the build sees it: linked with the target of the project; without the target if that fails. */
private org.wia32ide.System.StartOpenSystem.OS osLinked() throws java.io.IOException
{
    org.wia32ide.AppSession session = App.session();
    osLinkNote = null;
    try {
        return org.wia32ide.System.VarSources.linkedOs(session.model, session.project, session.projectPath);
    } catch (java.io.IOException | RuntimeException e) {
        osLinkNote = e.getMessage() == null ? e.toString() : e.getMessage().strip();
        return org.wia32ide.System.VarSources.osWithoutTarget(session.model, session.project);
    }
}

/** The types of the OS of the project. */
private String osTypesText()
{
    try {
        org.wia32ide.System.StartOpenSystem.OS os = osLinked();
        String types = os.types == null ? "" : os.types.strip();
        return osLinkNote == null ? types
                : "/* the target device is not available (" + osLinkNote + "): the places that depend on it are not filled */\n" + types;
    } catch (java.io.IOException | RuntimeException e) {
        return "/* the OS types are not available: " + (e.getMessage() == null ? e.toString() : e.getMessage().strip()) + " */";
    }
}

/** The data of the OS of the project: what the OS declares (variables) and sets up (objects), read only. */
private String osDataText()
{
    try {
        org.wia32ide.System.StartOpenSystem.OS os = osLinked();
        String data = org.wia32ide.System.VarSources.osDataText(os).strip();
        if (data.isEmpty()) data = "/* the OS declares no data */";
        return osLinkNote == null ? data
                : "/* the target device is not available (" + osLinkNote + "): the places that depend on it are not filled */\n" + data;
    } catch (java.io.IOException | RuntimeException e) {
        return "/* the OS data is not available: " + (e.getMessage() == null ? e.toString() : e.getMessage().strip()) + " */";
    }
}

private void updateVariablesDisplay()
{
    String selectedTask = (String)tasksComboBox.getSelectedItem();
    if (selectedTask != null) 
    {   
        String datastr = App.session().project.Variables;//getVariablesForTask(selectedTask);

            dataTextArea.setText(datastr);     // the Types field has its own list and keeps what was typed

    }
}

    
        private String getVariablesForTask(String taskName) 
        {
            String rawVars = "";
            
            if (taskName.equals("Global")) {
                rawVars = App.session().project.Variables != null ? App.session().project.Variables : "";
            }
            else 
            {
                for (Task task : App.session().project.Tasks)
                {
                    if (task.Name.equals(taskName) && task.Variables != null)
                    {
                        rawVars = task.Variables;
                        break;
                    }
                }
            }
            
            if (rawVars.isEmpty() || rawVars.equals("No Vars")) {return rawVars;}
            String formatted = rawVars.replace(";", ";\n");
            return formatted.replaceAll("(?m)^\\s*\\r?\\n", "").trim();
        }

}
