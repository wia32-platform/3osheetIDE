// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.CreateFBD;

import java.awt.*;
import java.awt.event.*;
import javax.swing.*;
import javax.swing.border.TitledBorder;
import javax.swing.event.ListSelectionEvent;
import javax.swing.event.ListSelectionListener;
import org.wia32ide.App;
import org.wia32ide.CreateFBD.RPanel.RPanel;
import org.wia32ide.FBD.FBD;
import org.wia32ide.GraphicsLib.FigureType;
import org.wia32ide.GraphicsLib.Figures;

public class CreateFBD extends JFrame {
    public DrawingPanel drawingPanel;
    private RPanel rightPanel;
    private Timer animationTimer;
    private Color currentColor = Color.GRAY;
    private JPanel colorPreviewPanel;
    public PropertiesPanel propertiesPanel;
    public String GScriptText;

    private JTextField groupField;


    public FBD fbd;

    /** Called after the block has been written to the library file (the project tree refreshes itself here). */
    public Runnable onSaved;

    /** HMI (SCH) task being edited, or null when a function block is edited. */
    private org.wia32ide.Project.Task hmiTask;

    public CreateFBD(FBD fbd) {
        this.fbd=fbd;
        initializeUI();
        startAnimation();
    }

    private CreateFBD(org.wia32ide.Project.Task hmi) {
        this.hmiTask = hmi;
        initializeUI();
        startAnimation();
    }

    /**
     * Opens the HMI scheme of an SCH task in this editor: the blocks moved from the ladder can be
     * completed with pipes, connections, labels and so on. "OK" writes the drawing back to the task,
     * "Cancel" leaves the task unchanged.
     *
     * @param onSaved called after the drawing was written back (the HMI tab repaints itself here)
     */
    public static CreateFBD editHmi(org.wia32ide.Project.Task hmi, Runnable onSaved) {
        if (hmi == null || !"SCH".equals(hmi.Type)) {
            throw new IllegalArgumentException("The task is not an HMI (SCH) task.");
        }
        CreateFBD w = new CreateFBD(hmi);
        w.onSaved = onSaved;
        return w;
    }

    /** "OK" of the window: saves to the HMI task or to the function block library. */
    public void save() {
        if (hmiTask != null) saveToHmi(); else saveToLibrary();
    }

    /** Free space kept right of and below the scheme on the HMI canvas. */
    private static final int HMI_MARGIN = 30;

    /**
     * Writes the edited drawing back to the HMI task and closes the window.
     *
     * <p>All figures are measured first (minimum and maximum of every coordinate). The canvas cannot
     * show negative coordinates, so a scheme drawn left of / above the origin is moved back into view;
     * then the size of the whole scheme (maximum minus minimum) is stored in the task.
     */
    private void saveToHmi() {
        java.util.List<Figures> edited = new java.util.ArrayList<>();
        if (drawingPanel.figures != null) {
            for (Figures f : drawingPanel.figures) { if (f != null) edited.add(f); }
        }

        java.awt.geom.Rectangle2D.Double box = org.wia32ide.GraphicsLib.FigureBounds.of(edited);
        if (box != null) {
            int dx = box.getMinX() < 0 ? (int) Math.ceil(HMI_MARGIN - box.getMinX()) : 0;
            int dy = box.getMinY() < 0 ? (int) Math.ceil(HMI_MARGIN - box.getMinY()) : 0;
            if (dx != 0 || dy != 0) {
                for (Figures f : edited) { f.translate(dx, dy); }
                box = org.wia32ide.GraphicsLib.FigureBounds.of(edited);
            }
        }
        hmiTask.Width  = box == null ? 0 : (int) Math.ceil(box.getWidth());
        hmiTask.Height = box == null ? 0 : (int) Math.ceil(box.getHeight());

        if (hmiTask.lists == null) hmiTask.lists = new java.util.ArrayList<>();
        hmiTask.lists.clear();
        hmiTask.lists.addAll(edited);
        // clones carry no live symbol: bind the figures to the PLC data again
        org.wia32ide.Project.DataBinding.bindHmi(hmiTask);
        if (onSaved != null) onSaved.run();
        dispose();
    }

    private void initializeUI() {
        setLayout(new BorderLayout());
        setSize(900, 700);
        setLocationRelativeTo(App.frame);
        JPanel mainContainer = new JPanel(new BorderLayout());

        propertiesPanel = new PropertiesPanel();
        drawingPanel = new DrawingPanel(this);
        rightPanel =  new RPanel(this,propertiesPanel,drawingPanel);

        drawingPanel.setPreferredSize(new Dimension(400, 400));
        drawingPanel.setBorder(BorderFactory.createTitledBorder(BorderFactory.createEtchedBorder(), "FBD Preview", TitledBorder.CENTER, TitledBorder.TOP));



        mainContainer.add(propertiesPanel, BorderLayout.WEST);
        mainContainer.add(drawingPanel, BorderLayout.CENTER);
        mainContainer.add(rightPanel, BorderLayout.EAST);
        add(mainContainer, BorderLayout.CENTER);

        if (hmiTask != null)
        {
            setTitle("HMI: " + (hmiTask.Name == null ? "" : hmiTask.Name));
            drawingPanel.setBorder(BorderFactory.createTitledBorder(BorderFactory.createEtchedBorder(),
                    "HMI scheme", TitledBorder.CENTER, TitledBorder.TOP));
            // a scheme has no name, group or code
            propertiesPanel.nameField.setText(hmiTask.Name == null ? "" : hmiTask.Name);
            propertiesPanel.nameField.setEnabled(false);
            propertiesPanel.groupField.setEnabled(false);
            propertiesPanel.editCodeButton.setEnabled(false);
            // work on a copy: "Cancel" must leave the task unchanged
            java.util.List<Figures> copy = new java.util.ArrayList<>();
            if (hmiTask.lists != null) {
                for (Figures f : hmiTask.lists) { if (f != null) copy.add(f.toClone()); }
            }
            drawingPanel.figures = copy;
            rightPanel.refreshFigures();
            SwingUtilities.invokeLater(drawingPanel::fitToContent);
        }
        else if(fbd!=null)
        {
            propertiesPanel.loadUnit(fbd.ld_unit);
            // fbd.lists is the placed instance: its "this"/Tag/Value are already replaced by the variable name
            // (FBD.listsCopy + OnlineTransform). Edit the pristine template from the library instead.
            if (fbd.ld_unit != null && fbd.ld_unit.lists != null) {
                java.util.List<org.wia32ide.GraphicsLib.Figures> template = new java.util.ArrayList<>();
                for (org.wia32ide.GraphicsLib.Figures f : fbd.ld_unit.lists) {
                    if (f != null) template.add(f.toClone());
                }
                drawingPanel.figures = template;
            } else {
                drawingPanel.figures = fbd.lists;
            }
            rightPanel.refreshFigures();
        }
          this.setVisible(true);
    }

























    /**
     * Writes the drawn block into the user library file ({@code Project.LibraryPath}) and closes the window.
     * With no library set yet, asks where to create it and stores that path in the project.
     */
    public void saveToLibrary() {
        String name = propertiesPanel.nameField.getText().trim();
        if (!name.matches("[A-Za-z0-9_]+")) {
            JOptionPane.showMessageDialog(this,
                    "Enter a block name (letters, digits and '_' only).",
                    "Function block", JOptionPane.WARNING_MESSAGE);
            return;
        }
        if (drawingPanel.figures == null || drawingPanel.figures.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Draw the block first.",
                    "Function block", JOptionPane.WARNING_MESSAGE);
            return;
        }

        var session = App.session();
        var project = session.project;
        java.nio.file.Path file = project == null ? null
                : org.wia32ide.Project.UserLibrary.resolve(project.LibraryPath, session.projectPath);
        boolean newLibrary = false;
        if (file == null) {
            JFileChooser chooser = new JFileChooser();
            chooser.setDialogTitle("Create function block library");
            chooser.setFileFilter(new javax.swing.filechooser.FileNameExtensionFilter("Function block library (*.xml)", "xml"));
            chooser.setSelectedFile(new java.io.File("Libs.xml"));
            if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
            file = chooser.getSelectedFile().toPath();
            if (!file.getFileName().toString().toLowerCase().endsWith(".xml")) {
                file = file.resolveSibling(file.getFileName() + ".xml");
            }
            newLibrary = true;
        }

        try {
            if (org.wia32ide.Project.UserLibrary.contains(file, name)) {
                int answer = JOptionPane.showConfirmDialog(this,
                        "The library already has a block named \"" + name + "\". Replace it?",
                        "Function block", JOptionPane.YES_NO_OPTION);
                if (answer != JOptionPane.YES_OPTION) return;
            }

            StringBuilder xml = FBDtoXml.saveAndClose(propertiesPanel.nameField, propertiesPanel.groupField,
               propertiesPanel.DataType,propertiesPanel.InParameters, propertiesPanel.codeText, propertiesPanel.icon, drawingPanel, 0, 0);
            if (xml == null) return;
            var unit = org.wia32ide.System.StartOpenSystem.ModelXml.readUnit(xml.toString());
            unit.Name = name;
            if (unit.Group == null || unit.Group.isBlank()) unit.Group = "User";

            org.wia32ide.Project.UserLibrary.save(file, unit);

            if (newLibrary && project != null) {
                project.LibraryPath = org.wia32ide.Project.UserLibrary.toStoredPath(file, session.projectPath);
            }
            session.reloadUserUnits();
            if (onSaved != null) onSaved.run();
            dispose();
        } catch (java.io.IOException | RuntimeException ex) {
            JOptionPane.showMessageDialog(this,
                    "Unable to save the block:\n" + ex.getMessage(),
                    "Function block", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void startAnimation() {
        animationTimer = new Timer(50, e -> drawingPanel.repaint());
        animationTimer.start();
    }

    @Override
    public void dispose() {
        if (animationTimer != null) animationTimer.stop();
        super.dispose();
    }






}