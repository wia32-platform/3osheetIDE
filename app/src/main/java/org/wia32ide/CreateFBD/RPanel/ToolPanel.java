// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.CreateFBD.RPanel;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;

import javax.swing.Box;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JPanel;
import javax.swing.border.TitledBorder;

import org.wia32ide.CreateFBD.DrawingPanel;
import org.wia32ide.GUI.GraphicGUIType;
import org.wia32ide.GUI.IconButton;
import org.wia32ide.GUI.IconFactory;
import org.wia32ide.GraphicsLib.FigureType;

public class ToolPanel extends JPanel {

    private static final int PANEL_HEIGHT = 130;
    private static final Dimension BUTTON_SIZE = new Dimension(30, 30);

    private DrawingPanel drawingPanel;
    private ColorPalette colorPanel;

    public ToolPanel(DrawingPanel drawingPanel)
    {
         this.drawingPanel = drawingPanel;
         init();
    }

    private IconButton createButton(GraphicGUIType type)
    {
        IconButton button = new IconButton(type, IconFactory.getIcon(type), 1, 1, 24, 24);
        button.setPreferredSize(BUTTON_SIZE);
        button.setMaximumSize(BUTTON_SIZE);
        return button;
    }

    private JPanel createColumn(IconButton... buttons)
    {
        JPanel column = new JPanel();
        column.setLayout(new BoxLayout(column, BoxLayout.Y_AXIS));
        for (int i = 0; i < buttons.length; i++) {
            if (i > 0) column.add(Box.createVerticalStrut(4));
            column.add(buttons[i]);
        }
        return column;
    }

    private void init()
    {
        this.setLayout(new BorderLayout());
        this.setBorder(BorderFactory.createTitledBorder(
        BorderFactory.createEtchedBorder(), "Tools", TitledBorder.CENTER, TitledBorder.TOP));
        this.setPreferredSize(new Dimension(250, PANEL_HEIGHT));
        this.setMinimumSize(new Dimension(250, PANEL_HEIGHT));
        this.setMaximumSize(new Dimension(250, PANEL_HEIGHT));

        IconButton lineButton    = createButton(GraphicGUIType.CFBDLINE);
        IconButton rectButton    = createButton(GraphicGUIType.CFBDRECT);
        IconButton circleButton  = createButton(GraphicGUIType.CFBDCIRCLE);
        IconButton textButton    = createButton(GraphicGUIType.CFBDTEXT);
        IconButton polygonButton = createButton(GraphicGUIType.CFBDPOLY);
        polygonButton.setToolTipText("Polygon: click to add vertices; double-click, right-click or Enter to finish; Esc to cancel");

        lineButton.addActionListener(e -> drawingPanel.startDrawing(FigureType.LINE));
        rectButton.addActionListener(e -> drawingPanel.startDrawing(FigureType.RECT));
        circleButton.addActionListener(e -> drawingPanel.startDrawing(FigureType.CIRCLE));
        textButton.addActionListener(e -> drawingPanel.startDrawing(FigureType.TEXT));
        polygonButton.addActionListener(e -> drawingPanel.startDrawing(FigureType.POLYGON));

        // Two columns: 3 buttons in the first, 2 in the second
        JPanel buttonsGrid = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 0));
        buttonsGrid.setBorder(BorderFactory.createEmptyBorder(2, 2, 2, 2));
        buttonsGrid.add(createColumn(lineButton, rectButton, circleButton));
        buttonsGrid.add(createColumn(textButton, polygonButton));

        colorPanel = new ColorPalette(drawingPanel);

        // Place the panels at the edges of ToolPanel
        this.add(buttonsGrid, BorderLayout.WEST);
        this.add(colorPanel, BorderLayout.EAST);
    }
}
