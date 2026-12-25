// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.CreateFBD.RPanel;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.event.ActionEvent;
import java.util.List;

import javax.swing.BorderFactory;
import javax.swing.JPanel;
import javax.swing.border.TitledBorder;

import org.wia32ide.CreateFBD.DrawingPanel;
import org.wia32ide.GUI.GraphicGUIType;
import org.wia32ide.GUI.IconButton;
import org.wia32ide.GUI.IconFactory;
import org.wia32ide.GraphicsLib.Figures;

/**
 * Buttons that mirror (horizontally / vertically) and move
 * (up / down / left / right) the selected figures.
 * Target: figures selected in the list; if none, the selected group; otherwise all figures.
 */
public class TransformPanel extends JPanel {

    private static final int PANEL_HEIGHT = 62;
    private static final Dimension BUTTON_SIZE = new Dimension(34, 30);
    /** Move step, model px. */
    public static final int STEP = 5;
    /** Step with Shift held (fine adjustment). */
    public static final int FINE_STEP = 1;

    private final DrawingPanel drawingPanel;
    private final FiguresList figuresList;

    public TransformPanel(DrawingPanel drawingPanel, FiguresList figuresList) {
        this.drawingPanel = drawingPanel;
        this.figuresList = figuresList;
        init();
    }

    private IconButton createButton(GraphicGUIType type, String tooltip) {
        IconButton button = new IconButton(type, IconFactory.getIcon(type), 1, 1, 24, 24);
        button.setPreferredSize(BUTTON_SIZE);
        button.setMaximumSize(BUTTON_SIZE);
        button.setToolTipText(tooltip);
        return button;
    }

    private void init() {
        setLayout(new BorderLayout());
        setBorder(BorderFactory.createTitledBorder(
                BorderFactory.createEtchedBorder(), "Transform", TitledBorder.CENTER, TitledBorder.TOP));
        setPreferredSize(new Dimension(250, PANEL_HEIGHT));
        setMinimumSize(new Dimension(250, PANEL_HEIGHT));
        setMaximumSize(new Dimension(250, PANEL_HEIGHT));

        String hint = " (selected figures / selected group / all)";
        IconButton flipH = createButton(GraphicGUIType.CFBDFLIPH, "Mirror horizontally" + hint);
        IconButton flipV = createButton(GraphicGUIType.CFBDFLIPV, "Mirror vertically" + hint);
        IconButton left  = createButton(GraphicGUIType.CFBDMOVELEFT,  "Move left (Shift = 1 px)" + hint);
        IconButton up    = createButton(GraphicGUIType.CFBDMOVEUP,    "Move up (Shift = 1 px)" + hint);
        IconButton down  = createButton(GraphicGUIType.CFBDMOVEDOWN,  "Move down (Shift = 1 px)" + hint);
        IconButton right = createButton(GraphicGUIType.CFBDMOVERIGHT, "Move right (Shift = 1 px)" + hint);

        flipH.addActionListener(e -> mirror(true));
        flipV.addActionListener(e -> mirror(false));
        left.addActionListener(e -> move(e, -1, 0));
        up.addActionListener(e -> move(e, 0, -1));
        down.addActionListener(e -> move(e, 0, 1));
        right.addActionListener(e -> move(e, 1, 0));

        JPanel row = new JPanel(new FlowLayout(FlowLayout.CENTER, 3, 0));
        row.add(flipH);
        row.add(flipV);
        row.add(javax.swing.Box.createHorizontalStrut(6));
        row.add(left);
        row.add(up);
        row.add(down);
        row.add(right);
        add(row, BorderLayout.CENTER);
    }

    private void mirror(boolean horizontal) {
        List<Figures> targets = figuresList.getTargetFigures();
        drawingPanel.mirrorFigures(targets, horizontal);
        figuresList.refreshAfterTransform();
    }

    private void move(ActionEvent e, int sx, int sy) {
        int step = (e.getModifiers() & ActionEvent.SHIFT_MASK) != 0 ? FINE_STEP : STEP;
        List<Figures> targets = figuresList.getTargetFigures();
        drawingPanel.moveFigures(targets, sx * step, sy * step);
        figuresList.refreshAfterTransform();
    }
}
