// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.Windows;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;

import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;

import org.wia32ide.Compile.BuildPipeline;
import org.wia32ide.GUI.GraphicGUIType;
import org.wia32ide.GUI.IconButton;
import org.wia32ide.GUI.IconFactory;

/** Zoom bar below the drawing area of a ladder program (LD/SCH task). */
public class LdZoomBar extends JPanel {

    private final TabPaint paint;
    private final JLabel label = new JLabel("100%", SwingConstants.CENTER);
    private final JLabel countLabel;
    private final JLabel binLabel = new JLabel("Bytecode: -", SwingConstants.CENTER);
    private final Runnable fbdListener = this::updateCount;
    private final java.util.function.Consumer<BuildPipeline.Result> buildListener = this::onBuilt;

    public LdZoomBar(TabPaint paint) {
        this.paint = paint;
        setOpaque(false);
        setLayout(new FlowLayout(FlowLayout.RIGHT, 4, 2));

        label.setFont(new Font("Arial", Font.BOLD, 11));
        label.setForeground(Color.DARK_GRAY);
        label.setPreferredSize(new Dimension(44, 26));

        countLabel = new JLabel("Count FBDs: " + paint.task.countFbds(), SwingConstants.CENTER);
        countLabel.setFont(new Font("Arial", Font.BOLD, 11));
        countLabel.setForeground(Color.DARK_GRAY);
        countLabel.setPreferredSize(new Dimension(96, 26));

        IconButton minus = button(GraphicGUIType.CFBDZOOMMINUS, "Zoom out (Ctrl + -)");
        IconButton plus  = button(GraphicGUIType.CFBDZOOMPLUS,  "Zoom in (Ctrl + +)");
        IconButton one   = button(GraphicGUIType.CFBDACTUALSIZE, "Actual size (Ctrl + 0)");
        IconButton fit   = button(GraphicGUIType.CFBDFIT,        "Fit to width");
        IconButton save  = button(GraphicGUIType.CFBDSAVEIMG,    "Save scheme image (PNG)");

        minus.addActionListener(e -> paint.zoomOut());
        plus.addActionListener(e -> paint.zoomIn());
        one.addActionListener(e -> paint.resetZoom());
        fit.addActionListener(e -> paint.fitWidth());
        save.addActionListener(e -> paint.saveImage());

        binLabel.setFont(new Font("Arial", Font.BOLD, 11));
        binLabel.setForeground(Color.DARK_GRAY);
        binLabel.setPreferredSize(new Dimension(130, 26));

        add(binLabel);
        add(countLabel);
        add(label);
        add(minus);
        add(plus);
        add(one);
        add(fit);
        add(save);

        paint.onZoomChanged = this::refresh;
        refresh();
    }

    private static IconButton button(GraphicGUIType type, String tip) {
        IconButton b = new IconButton(type, IconFactory.getIcon(type), 1, 1, 24, 24);
        b.setToolTipText(tip);
        b.setFocusable(false);
        return b;
    }

    /** Sets the displayed number of FBD blocks. */
    public void setFbdCount(int count) {
        countLabel.setText("Count FBDs: " + count);
    }

    /** Updates the label with the current zoom. */
    public void refresh() {
        label.setText(Math.round(paint.getZoom() * 100) + "%");
    }

    private void updateCount() {
        setFbdCount(paint.task.countFbds());
    }

    private void onBuilt(BuildPipeline.Result r) {
        if (r != null && r.ok) {
            binLabel.setText("Bytecode: " + r.binSize + " B");
            binLabel.setToolTipText(r.binFile + " — " + r.binSize + " bytes");
        }
    }

    // Subscribe while the panel is shown; unsubscribe when the tab is closed (no leaks).
    @Override
    public void addNotify() {
        super.addNotify();
        paint.task.addFbdListener(fbdListener);
        BuildPipeline.addBuildListener(buildListener);
        updateCount();
        if (BuildPipeline.lastResult != null) onBuilt(BuildPipeline.lastResult);
    }

    @Override
    public void removeNotify() {
        paint.task.removeFbdListener(fbdListener);
        BuildPipeline.removeBuildListener(buildListener);
        super.removeNotify();
    }
}