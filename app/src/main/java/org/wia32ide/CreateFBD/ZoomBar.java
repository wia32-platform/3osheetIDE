// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.CreateFBD;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;

import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.SwingConstants;

import org.wia32ide.GUI.GraphicGUIType;
import org.wia32ide.GUI.IconButton;
import org.wia32ide.GUI.IconFactory;

/** Zoom bar in the top right corner of the drawing area. */
public class ZoomBar extends JPanel {

    private final DrawingPanel dp;
    private final JLabel label = new JLabel("100%", SwingConstants.CENTER);

    public ZoomBar(DrawingPanel dp) {
        this.dp = dp;
        setOpaque(false);
        setLayout(new FlowLayout(FlowLayout.RIGHT, 4, 2));

        label.setFont(new Font("Arial", Font.BOLD, 11));
        label.setForeground(Color.DARK_GRAY);
        label.setPreferredSize(new Dimension(44, 30));

        IconButton minus = new IconButton(GraphicGUIType.CFBDZOOMMINUS, IconFactory.getIcon(GraphicGUIType.CFBDZOOMMINUS),1,1,24,24);
        IconButton plus = new IconButton(GraphicGUIType.CFBDZOOMPLUS, IconFactory.getIcon(GraphicGUIType.CFBDZOOMPLUS),1,1,24,24);
        IconButton one =  new IconButton(GraphicGUIType.CFBDACTUALSIZE, IconFactory.getIcon(GraphicGUIType.CFBDACTUALSIZE),1,1,24,24);
        IconButton fit =  new IconButton(GraphicGUIType.CFBDFIT, IconFactory.getIcon(GraphicGUIType.CFBDFIT),1,1,24,24);
        IconButton scale =  new IconButton(GraphicGUIType.CFBDSCALE, IconFactory.getIcon(GraphicGUIType.CFBDSCALE),1,1,24,24);

        minus.addActionListener(e -> dp.zoomOut());
        plus.addActionListener(e -> dp.zoomIn());
        one.addActionListener(e -> dp.resetView());
        fit.addActionListener(e -> dp.fitToContent());
        scale.addActionListener(e -> askScale());

        add(label);
        add(minus);
        add(plus);
        add(one);
        add(fit);
        add(scale);
    }


    /** Updates the label with the current zoom. */
    public void refresh() {
        label.setText(Math.round(dp.getZoom() * 100) + "%");
    }

    private void askScale() {
        String s = JOptionPane.showInputDialog(dp,
                "Scale factor for all figures\n(0.5 = half size, 2 = double):", "0.5");
        if (s == null) {
            return;
        }
        try {
            double k = Double.parseDouble(s.trim().replace(',', '.'));
            if (k < 0.05 || k > 20) {
                throw new NumberFormatException();
            }
            dp.scaleFigures(k);
        } catch (NumberFormatException ex) {
            JOptionPane.showMessageDialog(dp, "Enter a number from 0.05 to 20.",
                    "Scale", JOptionPane.WARNING_MESSAGE);
        }
    }
}