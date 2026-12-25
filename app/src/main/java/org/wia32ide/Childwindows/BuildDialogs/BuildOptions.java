// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.Childwindows.BuildDialogs;

import javax.swing.*;
import org.wia32ide.App;
import org.wia32ide.Childwindows.CompilerPicker;
import org.wia32ide.Compile.BuildPipeline;
import org.wia32ide.Compile.BuildSettings;
import org.wia32ide.System.IO;
import org.wia32ide.System.StartOpenSystem.OsCatalog;
import org.wia32ide.Windows.CodeText;
import org.wia32ide.Windows.MainWindow;
import java.awt.*;

public class BuildOptions extends JDialog {


    /** The DME mode: the build goes through the DME compiler {@link #DME_COMPILER} and the DME settings apply. */
    private JCheckBox dmeModeCheck;
    private JButton dmeSettingsButton;

    /** The compiler that builds in the DME mode (the Compiler field shows it and is locked while DME is on). */
    public static final String DME_COMPILER = "wia_dme_1.2";
    /** The text of the Compiler field of the standard build: it comes back when DME is switched off. */
    private String normalCompiler = "wia32";

    private JButton okButton;
    private JButton cancelButton;
    private JLabel previewLabel;
    private JTextField asmPathField, outDirField, binNameField, compilerField;
    private JButton browseCompilerButton;
    private JTextArea outputArea;
    private JScrollPane outputScroll;

    private boolean confirmed = false;
    private String selectedMode = "STANDARD";
    
    private final DmeParam dmeParam = new DmeParam();



    public BuildOptions(Frame parent) 
    {
        super(parent, "Build Options", true);


    if (App.session().project == null) {
        JOptionPane.showMessageDialog(parent,
                "Open or create a project first.",
                "Build Options",
                JOptionPane.WARNING_MESSAGE);
        SwingUtilities.invokeLater(this::dispose);
        return;
    }
    setDefaultCloseOperation(DISPOSE_ON_CLOSE);









        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setSize(1000, 600);
        setMinimumSize(new Dimension(1100, 500));
        setLocationRelativeTo(parent);
        setLayout(new BorderLayout(10, 10));

        JPanel centerPanel = new JPanel(new BorderLayout(0, 8));
        centerPanel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        JPanel topPanel = new JPanel();
        topPanel.setLayout(new BoxLayout(topPanel, BoxLayout.Y_AXIS));

        // ===== DME =====
        dmeModeCheck = new JCheckBox("DME");
        dmeModeCheck.setToolTipText("Build with the DME compiler " + DME_COMPILER);
        dmeSettingsButton = new JButton("⚙");
        dmeSettingsButton.setToolTipText("DME settings...");
        Dimension btnSize = new Dimension(24, 24);
        dmeSettingsButton.setPreferredSize(btnSize);
        dmeSettingsButton.setMinimumSize(btnSize);
        dmeSettingsButton.setMaximumSize(btnSize);
        dmeSettingsButton.setMargin(new Insets(0, 0, 0, 0));
        dmeSettingsButton.setEnabled(false);

        JPanel dmePanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 5));
        dmePanel.add(dmeModeCheck);
        dmePanel.add(dmeSettingsButton);
        dmePanel.setAlignmentX(Component.LEFT_ALIGNMENT);
        topPanel.add(dmePanel);

        // ===== Files =====
        BuildSettings saved = BuildSettings.load();
        asmPathField  = new JTextField(saved.asmPath, 30);
        outDirField   = new JTextField(saved.outputDir, 30);
        binNameField  = new JTextField(saved.binName, 30);
        compilerField = new JTextField(saved.compilerCommand, 30);

        compilerField.setEditable(false);
        compilerField.setToolTipText("Chosen by hand: press \"...\" (it is saved in the project file, Ctrl+S)");






        normalCompiler = saved.compilerCommand;
        dmeModeCheck.setSelected(saved.dme);
        applyDmeMode();

        // ===== OS: it is part of the project (Project Settings), here it is only shown =====
        JLabel osInfoLabel = new JLabel(osSummary());
        osInfoLabel.setToolTipText("The OS is chosen in the Project Settings and is saved in the project file");

        JPanel filesPanel = new JPanel(new GridBagLayout());
        filesPanel.setBorder(BorderFactory.createTitledBorder("Files"));
        GridBagConstraints fgbc = new GridBagConstraints();
        fgbc.insets = new Insets(3, 5, 3, 5);
        fgbc.anchor = GridBagConstraints.WEST;
        fgbc.gridx = 0; fgbc.gridy = 0; fgbc.weightx = 0; fgbc.fill = GridBagConstraints.NONE;
        filesPanel.add(new JLabel("OS:"), fgbc);
        fgbc.gridx = 1; fgbc.weightx = 1; fgbc.fill = GridBagConstraints.HORIZONTAL;
        filesPanel.add(osInfoLabel, fgbc);
        String[] flabels = {"ASM:", "Output:", "Image (.wia):", "Compiler:"};
        JTextField[] ffields = {asmPathField, outDirField, binNameField, compilerField};
        for (int i = 0; i < flabels.length; i++) {
            fgbc.gridx = 0; fgbc.gridy = i + 1; fgbc.weightx = 0; fgbc.fill = GridBagConstraints.NONE;
            filesPanel.add(new JLabel(flabels[i]), fgbc);
            fgbc.gridx = 1; fgbc.weightx = 1; fgbc.fill = GridBagConstraints.HORIZONTAL;
            filesPanel.add(ffields[i], fgbc);
            if (ffields[i] == compilerField) {
                browseCompilerButton = new JButton("...");
                browseCompilerButton.setMargin(new Insets(2, 8, 2, 8));
                browseCompilerButton.setToolTipText("Select the compiler: open its folder and choose the file");
                browseCompilerButton.addActionListener(ev -> chooseCompiler());
                fgbc.gridx = 2; fgbc.weightx = 0; fgbc.fill = GridBagConstraints.NONE;
                filesPanel.add(browseCompilerButton, fgbc);
            }
        }
        topPanel.add(Box.createVerticalStrut(8));
        filesPanel.setAlignmentX(Component.LEFT_ALIGNMENT);
        topPanel.add(filesPanel);

        // ===== Output =====
        outputArea = new JTextArea(4, 40);
        outputArea.setEditable(false);
        outputArea.setLineWrap(true);
        outputArea.setWrapStyleWord(true);
        outputScroll = new JScrollPane(outputArea);
        outputScroll.setBorder(BorderFactory.createTitledBorder("Output"));

        centerPanel.add(topPanel, BorderLayout.NORTH);
        centerPanel.add(outputScroll, BorderLayout.CENTER);

        add(centerPanel, BorderLayout.CENTER);

        previewLabel = new JLabel("");
        previewLabel.setBorder(BorderFactory.createEmptyBorder(5, 10, 5, 10));
        previewLabel.setForeground(Color.GRAY);
        add(previewLabel, BorderLayout.NORTH);

        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        okButton = new JButton("OK");
        cancelButton = new JButton("Close");
        buttonPanel.add(okButton);
        buttonPanel.add(cancelButton);
        add(buttonPanel, BorderLayout.SOUTH);
        updatePreview();

        // ===== Listeners =====
        dmeModeCheck.addActionListener(e -> applyDmeMode());

        dmeSettingsButton.addActionListener(e -> {
            DmeSettingsDialog dialog = new DmeSettingsDialog(this, 
                dmeParam.getReplicaCount(), dmeParam.isSignedPlacement(), dmeParam.isDataDecorrelation(), 
                dmeParam.getHashAlgorithm(), dmeParam.getHashBits());
            dialog.setVisible(true);
            if (dialog.isConfirmed()) {
                dmeParam.setReplicaCount(dialog.getReplicaCount());
                dmeParam.setSignedPlacement(dialog.isSignedPlacement());
                dmeParam.setDataDecorrelation(dialog.isDataDecorrelation());
                dmeParam.setHashAlgorithm(dialog.getHashAlgorithm());
                dmeParam.setHashBits(dialog.getHashBits());
                updatePreview();
            }
        });

        okButton.addActionListener(e -> {
            confirmed = true;
            selectedMode = dmeModeCheck.isSelected() ? "DME" : "STANDARD";

            outputArea.setText("Building...");

            if (BuildPipeline.isBuildable(App.session().project)) 
            {
                BuildSettings settings = new BuildSettings();
                settings.asmPath         = asmPathField.getText().trim();
                settings.outputDir       = outDirField.getText().trim();
                settings.binName         = binNameField.getText().trim();
                // what is saved is the compiler of the standard build; the DME compiler is put in after saving
                settings.compilerCommand = dmeModeCheck.isSelected() ? normalCompiler.trim() : compilerField.getText().trim();
                settings.dme             = dmeModeCheck.isSelected();

                if (settings.validate() != null) {
                    outputArea.setText(settings.validate());
                    return;
                }
                settings.save();
                if (settings.dme) settings.compilerCommand = DME_COMPILER;     // the DME mode builds with its own compiler

                final String code;
                try {
                    code = BuildPipeline.sourceCode();       // LD: the translation, ASM: the text of the program
                } 
                catch (RuntimeException ex) 
                {
                    outputArea.setText("Failed:" + ex.getMessage());
                    return;
                }
                outputArea.setText("ASM".equals(App.session().project.Type)
                        ? "ASM program of the task \"" + BuildPipeline.asmTask().Name + "\""
                        : "Translated");
                okButton.setEnabled(false);

                new SwingWorker<BuildPipeline.Result, String>() 
                {
                    @Override
                    protected BuildPipeline.Result doInBackground() throws Exception 
                    {
                        BuildPipeline.Result r = new BuildPipeline.Result();
                        return BuildPipeline.compileFile(code, settings, line -> publish(line), r);
                    }
                    @Override
                    protected void process(java.util.List<String> lines) {for (String l : lines) outputArea.append(l + "");}
                    @Override
                    protected void done() 
                    {
                        okButton.setEnabled(true);
                        try 
                        {
                            BuildPipeline.Result r = get();
                            if (!r.ok) outputArea.append("FAILED: " + r.error);
                        } 
                        catch (Exception ex) { outputArea.append("FAILED: " + ex); }
                    }
                }.execute();
            } 
            else 
            {
                outputArea.setText("Build is available for LD and ASM projects.");
            }
        });

        cancelButton.addActionListener(e -> dispose());
    }

    /** The OS of the project for the Files panel: name, Id and a reminder where it is set. */
    private static String osSummary() {
        org.wia32ide.Project.Project project = App.session().project;
        String id = project == null ? null : project.OsId;
        if (id == null || id.isBlank()) return "(not chosen) - set it in Project Settings";
        if (OsCatalog.EMBEDDED_REF.equals(id.strip())) return "OS of the opened model file";
        OsCatalog.Entry e = OsCatalog.find(id);
        String name = e != null ? e.name : (project.OsName == null || project.OsName.isBlank() ? id : project.OsName);
        return name + "  (Id " + id.strip() + (e == null ? ", not found" : "") + ")  -  set in Project Settings";
    }

    /** Manual choice of the compiler; the path goes to the project (it is written to the file on save). */
    private void chooseCompiler() {
        String picked = CompilerPicker.choose(this, compilerField.getText());
        if (picked == null) return;
        App.session().project.CompilerPath = picked;
        compilerField.setText(picked);
        normalCompiler = picked;
        updatePreview();
        outputArea.setText("Compiler selected. Save the project (Ctrl+S) to keep it in the project file.");
    }

    /** DME on: the Compiler field shows the DME compiler and is locked; off: the compiler of the standard build is back. */
    private void applyDmeMode() {
        boolean dme = dmeModeCheck.isSelected();
        dmeSettingsButton.setEnabled(dme);
        if (dme) {
            if (compilerField.isEnabled()) normalCompiler = compilerField.getText();
            compilerField.setText(DME_COMPILER);
            compilerField.setEnabled(false);
            if (browseCompilerButton != null) browseCompilerButton.setEnabled(false);
            compilerField.setToolTipText("DME mode: the build uses " + DME_COMPILER);
        } else {
            compilerField.setText(normalCompiler);
            compilerField.setEnabled(true);
            if (browseCompilerButton != null) browseCompilerButton.setEnabled(true);
            compilerField.setToolTipText(null);
        }
        updatePreview();
    }

    private void updatePreview() {
        if (previewLabel == null) return;
        if (dmeModeCheck.isSelected()) {
            previewLabel.setText("Selected: DME  •  Compiler = " + DME_COMPILER + "  •  Replicas = " + dmeParam.getReplicaCount()
                    + "  •  Hash = " + dmeParam.getHashAlgorithm() + "-" + dmeParam.getHashBits());
        } else {
            previewLabel.setText("Selected: standard build  •  Compiler = " + compilerField.getText().trim());
        }
    }

    public boolean isConfirmed()       { return confirmed; }
    public String  getSelectedMode()   { return selectedMode; }

    public int     getDmeReplicaCount()      { return dmeParam.getReplicaCount(); }
    public boolean isDmeSignedPlacement()    { return dmeParam.isSignedPlacement(); }
    public boolean isDmeDataDecorrelation()  { return dmeParam.isDataDecorrelation(); }
    public String  getDmeHashAlgorithm()     { return dmeParam.getHashAlgorithm(); }
    public int     getDmeHashBits()          { return dmeParam.getHashBits(); }
}