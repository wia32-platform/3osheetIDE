// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.CreateFBD;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.util.ArrayList;
import java.util.List;

import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.JScrollPane; // Scroll support

import org.wia32ide.GUI.GraphicGUIType;
import org.wia32ide.GUI.IconButton;
import org.wia32ide.GUI.IconFactory;
import org.wia32ide.GraphicsLib.FigureForm;
import org.wia32ide.GraphicsLib.Figures;

public class PropertiesPanel extends JPanel {

    public JTextField nameField;
    public JTextField groupField;
    public IconButton editCodeButton;
    public String DataType;
    public String InParameters;
    public String codeText;
    /** Icon of the block being edited (kept as is on save); null = a default text icon is generated. */
    public List<Figures> icon;
    public JPanel figurePropertiesPanel;
    public List<JTextField> propertyFields = new ArrayList<>();

    public PropertiesPanel() {
        this.setLayout(null); 
        this.setBorder(BorderFactory.createTitledBorder("Properties"));
        
        // 1. Increase the preferred size of the whole properties panel
        this.setPreferredSize(new Dimension(220, 800)); 
        init();
    }

    public void init() {
        JLabel nameLbl = new JLabel("Name:");
        nameLbl.setBounds(10, 30, 80, 25);
        
        nameField = new JTextField();
        nameField.setBounds(90, 30, 110, 25);

        JLabel groupLbl = new JLabel("Group:");
        groupLbl.setBounds(10, 65, 80, 25);
        
        groupField = new JTextField();
        groupField.setBounds(90, 65, 110, 25);

        editCodeButton = new IconButton(GraphicGUIType.CFBDCODE, IconFactory.getIcon(GraphicGUIType.CFBDCODE),1,1,24,24);
        editCodeButton.setBounds(10, 100, 190, 30); 
        editCodeButton.addActionListener(e -> openCodeEditorDialog());

        this.add(nameLbl);
        this.add(nameField);
        this.add(groupLbl);
        this.add(groupField);
        this.add(editCodeButton);

        figurePropertiesPanel = new JPanel();
        figurePropertiesPanel.setLayout(new BorderLayout()); 
        
        // 2. Increase the height of the form container (was 440, now 630)
        figurePropertiesPanel.setBounds(5, 150, 210, 630); 
        this.add(figurePropertiesPanel);
    }

    /** Fills the panel from an existing block: name, group, types, parameters (one per line), code, icon. */
    public void loadUnit(org.wia32ide.System.StartOpenSystem.LD_Unit unit) {
        if (unit == null) return;
        nameField.setText(unit.Name == null ? "" : unit.Name);
        groupField.setText(unit.Group == null ? "" : unit.Group);
        DataType = unit.types == null || unit.types.isBlank() ? null : unit.types.strip();
        InParameters = unit.InParameter == null ? null : String.join("\n", unit.InParameter);
        codeText = unit.code == null ? null : String.join("\n", unit.code);
        icon = unit.icon == null || unit.icon.isEmpty() ? null : unit.icon;
    }

    private void openCodeEditorDialog() {
        java.awt.Window w = javax.swing.SwingUtilities.getWindowAncestor(this);
        CodeEditDialog dialog = w instanceof java.awt.Frame f
                ? new CodeEditDialog(f, DataType,InParameters, codeText)
                : new CodeEditDialog((java.awt.Dialog) w, DataType,InParameters, codeText);
        dialog.setModal(true);   
        dialog.showDialog();
        DataType = dialog.getTypeText();
        InParameters = dialog.getVariablesText();
        codeText = dialog.getCodeText();
    }

    public void showFigureProperties(Figures figure, int figureIndex) {
        figurePropertiesPanel.removeAll();
        propertyFields.clear();
        FigureForm form = new FigureForm();
        JPanel formPanel = form.createPanel(figure);
        
        figurePropertiesPanel.setLayout(new BorderLayout());
        
        // 3. Wrap the form in a JScrollPane so that scrolling always helps
        JScrollPane scrollPane = new JScrollPane(formPanel);
        scrollPane.setBorder(null); // Remove the double border
        scrollPane.getVerticalScrollBar().setUnitIncrement(16); // Smooth mouse wheel scrolling
        
        figurePropertiesPanel.add(scrollPane, BorderLayout.CENTER);
        
        figurePropertiesPanel.revalidate();
        figurePropertiesPanel.repaint();
    }
}