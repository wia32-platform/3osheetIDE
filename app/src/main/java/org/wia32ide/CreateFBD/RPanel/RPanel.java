// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.CreateFBD.RPanel;

import java.awt.Dimension;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;

import javax.swing.JPanel;
import org.wia32ide.CreateFBD.CreateFBD;
import org.wia32ide.CreateFBD.DrawingPanel;
import org.wia32ide.CreateFBD.GScriptDialog;
import org.wia32ide.CreateFBD.GroupPanel;
import org.wia32ide.CreateFBD.PropertiesPanel;


public class RPanel extends  JPanel{

   private  JPanel toolsPanel;
   private GroupPanel groupPanel;
   private CreateFBD parentFrame;
   private FiguresList figuresListPanel;
   private JPanel buttonPanel;
   private DrawingPanel drawingPanel;
   private PropertiesPanel propertiesPanel;
   private CreateFBD createFBD;
   //private GScriptDialog gScriptDialog;


  public RPanel(CreateFBD createFBD,PropertiesPanel propertiesPanel,DrawingPanel drawingPanel)
  {
          this.drawingPanel=drawingPanel;
          this.propertiesPanel = propertiesPanel;
          this.createFBD=createFBD;
          //gScriptDialog     = new GScriptDialog(createFBD, drawingPanel, null);
           Init();
  }

  private void Init()
  {

        this.setLayout(new GridBagLayout());
        this.setPreferredSize(new Dimension(250, 660));
        
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;
        gbc.insets = new Insets(0, 0, 5, 0);
        
        // Tools Panel
        gbc.gridy = 0;
        toolsPanel = new ToolPanel(drawingPanel);
        this.add(toolsPanel, gbc);
        
        // Group Panel
        gbc.gridy = 1;
        gbc.weighty = 0;
        groupPanel = new GroupPanel(createFBD);
        this.add(groupPanel, gbc);
        
        // Figures List Panel
        gbc.gridy = 2;
        gbc.weighty = 1.0;
        gbc.fill = GridBagConstraints.BOTH;
        figuresListPanel = new FiguresList(createFBD,propertiesPanel,drawingPanel);
        figuresListPanel.setGroupPanel(groupPanel);
        this.add(figuresListPanel, gbc);
        
        // Transform Panel (mirror / move)
        gbc.gridy = 3;
        gbc.weighty = 0;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        this.add(new TransformPanel(drawingPanel, figuresListPanel), gbc);

        // Button Panel
        gbc.gridy = 4;
        gbc.weighty = 0;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        buttonPanel = new ButtonsPanel(createFBD);
        this.add(buttonPanel, gbc);
        
    
  }
  public void refreshFigures()
  {
        figuresListPanel.updateFiguresList();
  }

  public FiguresList getFiguresList()
  {
        return figuresListPanel;
  }
/*
      private JPanel createToolsPanel() {

    }
*/
    
}
