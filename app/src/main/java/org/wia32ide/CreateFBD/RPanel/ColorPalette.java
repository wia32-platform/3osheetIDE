// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.CreateFBD.RPanel;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent; // Swing/AWT mouse event

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JColorChooser;
import javax.swing.JPanel;

import org.wia32ide.CreateFBD.DrawingPanel;
import org.wia32ide.GUI.GraphicGUIType;
import org.wia32ide.GUI.IconButton;
import org.wia32ide.GUI.IconFactory;

public class ColorPalette extends JPanel {

    public JPanel colorPreviewPanel;
    private Color currentColor = Color.GRAY;
    DrawingPanel drawingPanel;

    public ColorPalette(DrawingPanel drawingPanel)
    {
          this.drawingPanel = drawingPanel;
          Init();
    }

    private void Init()
    {
        this.setBorder(BorderFactory.createTitledBorder("Color"));
        this.setLayout(new BorderLayout(0, 2));

        this.setPreferredSize(new Dimension(140, 110));
        this.setMinimumSize(new Dimension(140, 110));
        this.setMaximumSize(new Dimension(140, 140));

        colorPreviewPanel = new JPanel();
        colorPreviewPanel.setBackground(currentColor);
        colorPreviewPanel.setPreferredSize(new Dimension(120, 20));
        colorPreviewPanel.setBorder(BorderFactory.createLineBorder(Color.GRAY));
        colorPreviewPanel.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                chooseCustomColor();
            }
        });

        // 2 rows x 5 columns (10 colors). Low squares: 2 * 11 + 2 = 24 px high
        JPanel basicColorsPanel = new JPanel(new GridLayout(2, 5, 2, 2));
        basicColorsPanel.setPreferredSize(new Dimension(120, 24));

        Color[] basicColors = {
            Color.decode("#aecddf"), Color.decode("#aedfd0"), Color.decode("#aecddf"), Color.decode("#d2dfae"),
            Color.decode("#dbaedf"), Color.decode("#dfaeae"), Color.decode("#999999"), Color.decode("#505050"),
            Color.decode("#222222"), Color.WHITE
        };

        for (Color color : basicColors) {
            JButton btn = new JButton();
            btn.setBackground(color);
            btn.setPreferredSize(new Dimension(15, 11));
            btn.setMargin(new java.awt.Insets(0, 0, 0, 0));
            btn.addActionListener(e -> {
                currentColor = color;
                updateColorPreview();
                drawingPanel.setCurrentColor(color);
            });
            basicColorsPanel.add(btn);
        }

        JPanel top = new JPanel(new BorderLayout(0, 4));
        top.add(colorPreviewPanel, BorderLayout.NORTH);
        top.add(basicColorsPanel, BorderLayout.CENTER);

        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 0, 0));
        IconButton customColorButton  = new IconButton(GraphicGUIType.CFBDPIPETTE, IconFactory.getIcon(GraphicGUIType.CFBDPIPETTE),1,1,24,24);
        customColorButton.setPreferredSize(new Dimension(30, 30));
        customColorButton.addActionListener(e -> chooseCustomColor());
        buttonPanel.add(customColorButton);

        this.add(top, BorderLayout.NORTH);
        this.add(buttonPanel, BorderLayout.CENTER);
    }

    private void chooseCustomColor() 
    {
        Color selectedColor = JColorChooser.showDialog(this, "Choose Color", currentColor);
        if (selectedColor != null) {
            currentColor = selectedColor;
            updateColorPreview();
            drawingPanel.setCurrentColor(selectedColor);
        }
    }
    
    private void updateColorPreview() 
    {
        colorPreviewPanel.setBackground(currentColor);
        colorPreviewPanel.repaint();
    }
}
