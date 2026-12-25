// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.System;

import java.awt.event.ActionEvent;
import java.io.File;
import java.util.ArrayList;

import javax.swing.Action;
import javax.swing.JFileChooser;
import javax.swing.KeyStroke;
import javax.swing.filechooser.FileNameExtensionFilter;
import org.wia32ide.App;
import org.wia32ide.AppSession;
import org.wia32ide.Compile.BuildPipeline;
import org.wia32ide.Compile.BuildSettings;
import org.wia32ide.Project.Project;
import org.wia32ide.Project.ProjectXml;
import org.wia32ide.System.StartOpenSystem.Model;
import org.wia32ide.System.StartOpenSystem.ModelXml;
import org.wia32ide.Windows.MainWindow;
import org.wia32ide.Windows.TabPaint;

import com.fasterxml.jackson.databind.ObjectMapper;

public class MenuActionFactory {

    public static Action createNewProjectAction() {
        return new NewProjectAction();
    }

public static Action createCompileAction() {
    return new CompileAction();
}

    public static Action createOpenFileAction() {
        return new OpenFileAction();
    }
    public static Action createSaveFileAction() {
        return new SaveFileAction();
    }
    public static Action createOpenPLCAction() {
        return new OpenPLCAction();
    }
    public static Action createProjectSettingsAction() {
        return new ProjectSettingsAction();
    }

    //---------------------------------------------------------Project Settings -------------------------------
    public static class ProjectSettingsAction extends MenuAction
    {
        public ProjectSettingsAction()
        {
            super("Project Settings...");
            putValue(Action.SHORT_DESCRIPTION, "Target device and other settings of the open project");
        }

        @Override
        public void actionPerformed(ActionEvent e)
        {
            openProjectSettings();
        }
    }

    /** Opens the settings of the open project (the target device can be chosen or changed here). */
    public static void openProjectSettings() {
        if (App.session().project == null) {
            javax.swing.JOptionPane.showMessageDialog(App.frame, "Open or create a project first.",
                    "Project Settings", javax.swing.JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        org.wia32ide.Childwindows.ProjectSettingsDialog dialog =
                new org.wia32ide.Childwindows.ProjectSettingsDialog(App.frame);
        dialog.setVisible(true);   // modal
        if (dialog.isChanged()) {
            MainWindow.work.refreshTargetInTree();
        }
    }

    public static class CompileAction extends MenuAction 
    {
        public CompileAction() 
        {
            super("Compile");
            putValue(Action.SHORT_DESCRIPTION, "LD: translate to ASM; ASM: take the program text. Save it to a file and run the compiler");
            putValue(Action.ACCELERATOR_KEY,   KeyStroke.getKeyStroke("control F7"));
        }

        @Override
        public void actionPerformed(ActionEvent e) 
        {
            if (App.session().project == null) { return; }
            if (!BuildPipeline.isBuildable(App.session().project)) { return; }

            final BuildSettings settings = BuildSettings.load();
            final String err = settings.validate();
            if (err != null) {
                javax.swing.JOptionPane.showMessageDialog(null, err, "Compile", javax.swing.JOptionPane.ERROR_MESSAGE);
                return;
            }

            // 1) translation on the UI thread (reads the tab graphics)
            final String code;
            try {
                code = BuildPipeline.sourceCode();     // LD: translation, ASM: program text; fills App.session().generatedCode
            } catch (RuntimeException ex) {
                javax.swing.JOptionPane.showMessageDialog(null, ex.getMessage(), "Translate", javax.swing.JOptionPane.ERROR_MESSAGE);
                return;
            }

            // 2) write the file + 3) run the compiler in the background, so the window does not freeze
            new javax.swing.SwingWorker<BuildPipeline.Result, Void>() {
                @Override
                protected BuildPipeline.Result doInBackground() throws Exception {
                    BuildPipeline.Result r = new BuildPipeline.Result();
                    return BuildPipeline.compileFile(code, settings, line -> r.log.append(line).append('\n'), r);
                }

                @Override
                protected void done() {
                    try {
                        BuildPipeline.Result r = get();
                        if (!r.ok) {
                            javax.swing.JOptionPane.showMessageDialog(null,
                                    r.error + "\n\n" + r.log, "Compile failed", javax.swing.JOptionPane.ERROR_MESSAGE);
                        }
                    } catch (Exception ex) {
                        javax.swing.JOptionPane.showMessageDialog(null, ex.toString(), "Compile failed", javax.swing.JOptionPane.ERROR_MESSAGE);
                    }
                }
            }.execute();
        }
    }

    //---------------------------------------------------------New Project -----------------------------------
    public static class NewProjectAction extends MenuAction
    {
        public NewProjectAction()
        {
            super("New Project");
            putValue(Action.SHORT_DESCRIPTION, "Create a new project: LD (ladder diagram) or ASM (assembler)");
            putValue(Action.ACCELERATOR_KEY, KeyStroke.getKeyStroke("control N"));
        }

        @Override
        public void actionPerformed(ActionEvent e)
        {
            newProject();
        }
    }

    /**
     * Asks for the name, type (LD or ASM), description and project folder, creates the project with its first
     * task (the first rung or the program skeleton), saves it as {@code <folder>/<name>.xml} and opens it in the work area. The build
     * files (.asm, .wia, dump) go to the same folder by default, see {@link BuildSettings}.
     */
    public static void newProject() {
        AppSession session = App.session();

        if (session.project != null) {
            int answer = javax.swing.JOptionPane.showConfirmDialog(App.frame,
                    "The current project will be closed.\nUnsaved changes will be lost. Continue?",
                    "New Project", javax.swing.JOptionPane.OK_CANCEL_OPTION,
                    javax.swing.JOptionPane.WARNING_MESSAGE);
            if (answer != javax.swing.JOptionPane.OK_OPTION) { return; }
        }

        org.wia32ide.Childwindows.NewProjectDialog dialog =
                new org.wia32ide.Childwindows.NewProjectDialog(App.frame);
        dialog.setVisible(true);   // modal
        if (!dialog.isConfirmed()) { return; }

        try {
            // a target file is stored relative to the project file when possible
            String targetRef = dialog.getTargetRef();
            if (targetRef != null
                    && !org.wia32ide.System.StartOpenSystem.Targets.isNone(targetRef)
                    && !targetRef.startsWith(org.wia32ide.System.StartOpenSystem.Targets.BUILTIN_PREFIX)) {
                targetRef = org.wia32ide.System.StartOpenSystem.Targets.refForFile(
                        java.nio.file.Paths.get(targetRef),
                        org.wia32ide.Project.ProjectFactory
                                .projectFile(dialog.getSaveDirectory(), dialog.getProjectName()).toString());
            }
            Project created = org.wia32ide.Project.ProjectFactory
                    .create(dialog.getProjectType(), dialog.getProjectName(), dialog.getProjectDescription(), targetRef, dialog.getOsId());
            java.nio.file.Path file = org.wia32ide.Project.ProjectFactory
                    .save(created, dialog.getSaveDirectory());
            Model loadedModel = IO.loadGUnitModel();

            session.project = created;
            session.model = loadedModel;
            session.projectPath = file.toAbsolutePath().toString();
            // the build of a new project goes to the project folder, not where the last project was built
            BuildSettings.resetForCurrentProject();
            session.generatedCode = null;
            session.selectedFbdStart = null;
            session.selectedFbdEnd = null;
            session.state = 0;

            MainWindow.work.initUI();
            org.wia32ide.Project.DataBinding.bindProject(created);
        } catch (java.io.IOException | RuntimeException ex) {
            ex.printStackTrace();
            javax.swing.JOptionPane.showMessageDialog(App.frame,
                    "Unable to create project:\n" + ex.getMessage(),
                    "New Project", javax.swing.JOptionPane.ERROR_MESSAGE);
        }
    }

    //---------------------------------------------------------Open File -------------------------------------
    public static class OpenFileAction extends MenuAction 
    {
        public OpenFileAction()
        {
            super("Open");
            putValue(Action.ACCELERATOR_KEY, KeyStroke.getKeyStroke("control O"));
        }

        @Override
        public void actionPerformed(ActionEvent e) 
        {
            Action();
        }
    }

  public static void Action() {
    JFileChooser fileChooser = new JFileChooser();
    fileChooser.addChoosableFileFilter(new FileNameExtensionFilter("Project Files (*.xml, *.json)", "xml", "json"));
    
    if (fileChooser.showOpenDialog(null) != JFileChooser.APPROVE_OPTION) {
        return;
    }

    File selectedFile = fileChooser.getSelectedFile();
    try {
        String content = java.nio.file.Files.readString(selectedFile.toPath(),
                java.nio.charset.StandardCharsets.UTF_8);
        
        Project loadedProject;
        if (content.strip().startsWith("<")) {
            loadedProject = ProjectXml.read(content);
        } else {
            ObjectMapper jsonMapper = new ObjectMapper();
            // Needed for old JSON files:
            jsonMapper.enable(com.fasterxml.jackson.databind.DeserializationFeature.ACCEPT_FLOAT_AS_INT);
            
            loadedProject = jsonMapper.readValue(content, Project.class);
        }

        Model loadedModel = IO.loadGUnitModel();
        App.session().project = loadedProject;
        App.session().model = loadedModel;
        App.session().projectPath = selectedFile.getAbsolutePath();
        // a project file made before the OS was part of the project: it gets the OS it was built with (or the default)
        String legacyOs = BuildSettings.legacyOsRef();
        org.wia32ide.System.StartOpenSystem.OsCatalog.migrateProject(loadedProject, loadedModel, legacyOs,
                legacyOs.isBlank() ? null : BuildSettings.osParamsFor(legacyOs));
        MainWindow.work.initUI();
        // the memory map came from the file: bind all graphics to it
        org.wia32ide.Project.DataBinding.bindProject(loadedProject);
    } catch (java.io.IOException | IllegalStateException ex) {
        javax.swing.JOptionPane.showMessageDialog(null,
                "Unable to open project:\n" + ex.getMessage(),
                "Open project", javax.swing.JOptionPane.ERROR_MESSAGE);
    }
}


    public static class SaveFileAction extends MenuAction 
    {
        public SaveFileAction()
        {
            super("Save");
            putValue(Action.ACCELERATOR_KEY, KeyStroke.getKeyStroke("control S"));
        }

        @Override
        public void actionPerformed(ActionEvent e) 
        {
            saveProject();
        }
    }

    /**
     * Saves the active project as XML. A project that already has its file (created with
     * "New Project" or opened) is written back to that file; otherwise the target folder is asked.
     */
    public static void saveProject() 
    {
        if (App.session().project == null) {
            return;
        }
        try {
            // ASM editors keep Task.Program in sync themselves (CodeText), nothing to copy here
            String xml = ProjectXml.write(App.session().project);
            AppSession aps = App.session();
            String name = (aps.project.Name == null || aps.project.Name.isBlank()) ? "project" : aps.project.Name;

            java.nio.file.Path existing = projectFileInPlace(aps);
            if (existing != null) {
                java.nio.file.Files.writeString(existing, xml, java.nio.charset.StandardCharsets.UTF_8);
            } else {
                IO.put(name + ".xml", xml);
            }
        } catch (java.io.IOException | RuntimeException ex) {
            ex.printStackTrace();
            javax.swing.JOptionPane.showMessageDialog(null,
                    "Unable to save project:\n" + ex.getMessage(),
                    "Save project", javax.swing.JOptionPane.ERROR_MESSAGE);
        }
    }

    /**
     * The file the open project was loaded from / created in, when it can be saved back there
     * without asking; null otherwise. {@code projectPath} is also set by "Open PLC" (to the
     * instruction model), so only an .xml/.json project file in an existing folder counts.
     */
    private static java.nio.file.Path projectFileInPlace(AppSession aps) {
        if (aps.projectPath == null || aps.projectPath.isBlank()) return null;
        try {
            java.nio.file.Path file = java.nio.file.Paths.get(aps.projectPath).toAbsolutePath().normalize();
            String fn = file.getFileName() == null ? "" : file.getFileName().toString();
            String expected = (aps.project.Name == null ? "" : aps.project.Name.strip())
                    + org.wia32ide.Project.ProjectFactory.FILE_EXTENSION;
            // a legacy .json project is not overwritten with XML: that goes through Save As
            if (!fn.equalsIgnoreCase(expected)) return null;
            if (file.getParent() == null || !java.nio.file.Files.isDirectory(file.getParent())) return null;
            return file;
        } catch (RuntimeException e) {
            return null;
        }
    }

    public static class OpenPLCAction extends MenuAction 
    {
        public OpenPLCAction()
        {
            super("Open PLC");
            putValue(Action.ACCELERATOR_KEY, KeyStroke.getKeyStroke("control P"));
        }

        @Override
        public void actionPerformed(ActionEvent e) 
        {
            JFileChooser fileChooser = new JFileChooser();
            fileChooser.addChoosableFileFilter(new FileNameExtensionFilter("Function block model (*.xml)", "xml"));
            
            if (fileChooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) 
            {
                File selectedFile = fileChooser.getSelectedFile();
                String filePath = selectedFile.getAbsolutePath();
                try {
                    String instructionContent = IO.get(filePath);
                    
                    Model loadedModel = ModelXml.read(instructionContent);
                    
                    App.session().instructionViews = instructionContent;
                    App.session().model = loadedModel;
                    App.session().projectPath = filePath;
                } catch (IllegalStateException | java.io.IOException ex) {
                    javax.swing.JOptionPane.showMessageDialog(null,
                            "Unable to open PLC instruction file:\n" + ex.getMessage(),
                            "Open PLC", javax.swing.JOptionPane.ERROR_MESSAGE);
                }
            }
        }
    }
}
