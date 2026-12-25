// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.GraphicsLib;

import javax.swing.*;
import javax.swing.border.TitledBorder;
import java.awt.*;
import java.util.List;

public class FigureForm {

    private final JPanel panel;
    private JTextField Tag;
    private JTextField Value;
    private JTextField Style;
    private Figures figure;

    public FigureForm() {
        this.panel = new JPanel();
        // Height raised from 500 to 700 so that the Save button is visible
        panel.setPreferredSize(new Dimension(300, 700)); 
        panel.setLayout(new GridBagLayout());

        // ── Titled border plus an inner top padding,
        //    so that the content does not overlap the "Edit figure" title ──
        panel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createTitledBorder(
                        BorderFactory.createEtchedBorder(),
                        "Edit figure",
                        TitledBorder.LEFT,
                        TitledBorder.TOP),
                BorderFactory.createEmptyBorder(10, 0, 0, 0)
        ));
    }

    public JPanel createPanel(Figures figure) {
        this.figure = figure;
        panel.removeAll();

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets  = new Insets(5, 5, 5, 5);
        gbc.fill    = GridBagConstraints.HORIZONTAL;
        gbc.gridx   = 0;
        gbc.weightx = 1.0;
        gbc.anchor  = GridBagConstraints.WEST;

        if (figure == null) {
            gbc.insets = new Insets(15, 5, 5, 5);   // room below the title
            gbc.gridy  = 0;
            panel.add(new JLabel("Select figure for edit."), gbc);
            panel.revalidate();
            panel.repaint();
            return panel;
        }

        // ── Type (first row, with a larger top padding) ──
        gbc.insets = new Insets(15, 5, 5, 5);
        gbc.gridy  = 0;
        panel.add(new JLabel("Type: " + figure.Type), gbc);
        gbc.insets = new Insets(5, 5, 5, 5);        // restore the normal padding

        // ── Tag: fixed text, only meaningful for TEXT (saved as <Tag>) ──
        Tag = null;
        if (figure.Type == FigureType.TEXT) {
            gbc.gridy++;
            panel.add(new JLabel("Tag (fixed text):"), gbc);

            gbc.gridy++;
            Tag = new JTextField(figure.Tag != null ? figure.Tag : "", 20);
            panel.add(Tag, gbc);
        }

        // ── Value: text that is substituted at run time (saved as <Value>) ──
        gbc.gridy++;
        panel.add(new JLabel(figure.Type == FigureType.TEXT ? "Value (substituted):" : "Value:"), gbc);

        gbc.gridy++;
        Value = new JTextField(figure.Value != null ? figure.Value : "", 20);
        panel.add(Value, gbc);

        // ── Style ──
        gbc.gridy++;
        panel.add(new JLabel("Style:"), gbc);

        gbc.gridy++;
        Style = new JTextField(figure.Style != null ? figure.Style : "", 20);
        panel.add(Style, gbc);

        // ── Separator: common fields / figure-specific fields ──
        gbc.gridy++;
        panel.add(new JSeparator(), gbc);

        // ── Type-specific fields ──
        buildPanelByFigureType(figure, gbc);

        // ── Save ──
        JButton saveButton = new JButton("Save");
        saveButton.addActionListener(e -> saveChanges());
        gbc.gridy++;
        panel.add(saveButton, gbc);

        panel.revalidate();
        panel.repaint();
        return panel;
    }

    private void buildPanelByFigureType(Figures figure, GridBagConstraints gbc) {
        gbc.gridx   = 0;
        gbc.weightx = 1.0;
        gbc.fill    = GridBagConstraints.HORIZONTAL;

        switch (figure.Type) {
            case LINE:
            case LINEX:
                addPointFields("Start", figure.xy, gbc);
                addPointFields("End", figure.x2y2, gbc);
                addStrokeField(figure, gbc);
                addColorField(figure, gbc);
                break;

            case RECT:
            case CIRCLE:
                addPointFields("Coords", figure.xy, gbc);
                if (figure.dimension == null)
                    figure.dimension = new Dimension(50, 50);
                addDimensionFields(figure.dimension, gbc);
                addStrokeField(figure, gbc);
                addFillField(figure, gbc);
                addColorField(figure, gbc);
                break;

            case TEXT:
                addPointFields("Coords", figure.xy, gbc);
                // Value is now a common field, a separate "Text" is not needed
                addStrokeField(figure, gbc);
                addColorField(figure, gbc);
                break;

            case POLYGON:
                addPolygonFields(figure.polygon, gbc);
                addStrokeField(figure, gbc);
                addFillField(figure, gbc);
                addColorField(figure, gbc);
                break;
        }
    }

    private void addPointFields(String label, Point p, GridBagConstraints gbc) {
        JLabel lbl = new JLabel(label + ":");
        gbc.gridy++;
        panel.add(lbl, gbc);

        JPanel pointPanel = new JPanel(new GridLayout(1, 4, 5, 0));
        pointPanel.add(new JLabel("X:"));
        JTextField xField = new JTextField(String.valueOf(p.x), 5);
        pointPanel.add(xField);
        pointPanel.add(new JLabel("Y:"));
        JTextField yField = new JTextField(String.valueOf(p.y), 5);
        pointPanel.add(yField);

        gbc.gridy++;
        panel.add(pointPanel, gbc);
    }

    private void addDimensionFields(Dimension d, GridBagConstraints gbc) {
        JLabel lbl = new JLabel("Size:");
        gbc.gridy++;
        panel.add(lbl, gbc);

        JPanel dimPanel = new JPanel(new GridLayout(1, 4, 5, 0));
        dimPanel.add(new JLabel("W:"));
        JTextField wField = new JTextField(String.valueOf(d.width), 5);
        dimPanel.add(wField);
        dimPanel.add(new JLabel("H:"));
        JTextField hField = new JTextField(String.valueOf(d.height), 5);
        dimPanel.add(hField);

        gbc.gridy++;
        panel.add(dimPanel, gbc);
    }

    private void addStrokeField(Figures figure, GridBagConstraints gbc) {
        JLabel lbl = new JLabel("Stroke width:");
        gbc.gridy++;
        panel.add(lbl, gbc);

        JTextField strokeField = new JTextField(
                String.valueOf(figure.stroke != null ? figure.stroke.Stroke : 1), 5);
        gbc.gridy++;
        panel.add(strokeField, gbc);
    }

    private void addFillField(Figures figure, GridBagConstraints gbc) {
        JCheckBox fillBox = new JCheckBox("Fill shape", figure.fill != null);
        gbc.gridy++;
        panel.add(fillBox, gbc);
    }

    private void addColorField(Figures figure, GridBagConstraints gbc) {
        JLabel lbl = new JLabel("Color:");
        gbc.gridy++;
        panel.add(lbl, gbc);

        JButton colorBtn = new JButton();
        colorBtn.setBackground(Color.decode(figure.color != null ? figure.color : "#000000"));
        colorBtn.setPreferredSize(new Dimension(60, 20));
        colorBtn.addActionListener(e -> {
            Color newColor = JColorChooser.showDialog(null, "Select Color", colorBtn.getBackground());
            if (newColor != null) {
                figure.color = String.format("#%02x%02x%02x",
                        newColor.getRed(), newColor.getGreen(), newColor.getBlue());
                colorBtn.setBackground(newColor);
            }
        });

        gbc.gridy++;
        panel.add(colorBtn, gbc);
    }

    private void addTextField(String label, String value, GridBagConstraints gbc) {
        JLabel lbl = new JLabel(label + ":");
        gbc.gridy++;
        panel.add(lbl, gbc);

        JTextField textField = new JTextField(value, 15);
        gbc.gridy++;
        panel.add(textField, gbc);
    }

    private void addPolygonFields(List<Point> points, GridBagConstraints gbc) {
        JLabel lbl = new JLabel("Vertex:");
        gbc.gridy++;
        panel.add(lbl, gbc);

        JTextArea pointsArea = new JTextArea(convertPointsToString(points), 5, 20);
        pointsArea.setLineWrap(true);
        pointsArea.setWrapStyleWord(true);
        JScrollPane scrollPane = new JScrollPane(pointsArea);

        gbc.gridy++;
        panel.add(scrollPane, gbc);
    }

    private String convertPointsToString(List<Point> points) {
        StringBuilder sb = new StringBuilder();
        for (Point p : points) {
            sb.append(p.x).append(",").append(p.y).append("\n");
        }
        return sb.toString();
    }

    public boolean saveChanges() {
        boolean changed = false;

        try {
            // ── Common fields: Tag / Value / Style ──
            // an empty field means "not set": the element/attribute is then left out of the XML
            if (Tag != null) {
                String t = blankToNull(Tag.getText());
                if (!java.util.Objects.equals(t, figure.Tag)) {
                    figure.Tag = t;
                    changed = true;
                }
            }
            if (Value != null) {
                String v = blankToNull(Value.getText());
                if (!java.util.Objects.equals(v, figure.Value)) {
                    figure.Value = v;
                    changed = true;
                }
            }
            if (Style != null) {
                String st = blankToNull(Style.getText());
                if (!java.util.Objects.equals(st, figure.Style)) {
                    figure.Style = st;
                    changed = true;
                }
            }

            // ── Type-specific fields ──
            switch (figure.Type) {
                case LINE:
                case LINEX:
                    Point newStart = parsePointFromPanel("Start");
                    Point newEnd   = parsePointFromPanel("End");
                    if (!newStart.equals(figure.xy)) {
                        figure.xy = newStart;
                        changed = true;
                    }
                    if (!newEnd.equals(figure.x2y2)) {
                        figure.x2y2 = newEnd;
                        changed = true;
                    }
                    changed |= updateStrokeAndColor();
                    break;

                case RECT:
                case CIRCLE:
                    Point newPos = parsePointFromPanel("Coords");
                    if (!newPos.equals(figure.xy)) {
                        figure.xy = newPos;
                        changed = true;
                    }

                    Dimension newDim = parseDimensionFromPanel();
                    if (figure.dimension == null || !newDim.equals(figure.dimension)) {
                        figure.dimension = newDim;
                        changed = true;
                    }

                    changed |= updateStrokeAndColor();
                    changed |= updateFill();
                    break;

                case TEXT:
                    Point newTextPos = parsePointFromPanel("Coords");
                    if (!newTextPos.equals(figure.xy)) {
                        figure.xy = newTextPos;
                        changed = true;
                    }
                    changed |= updateStrokeAndColor();
                    break;

                case POLYGON:
                    List<Point> newPts = parsePolygonFromPanel();
                    if (newPts != null && newPts.size() >= 3 && !newPts.equals(figure.polygon)) {
                        figure.polygon = newPts;
                        changed = true;
                    }
                    changed |= updateStrokeAndColor();
                    changed |= updateFill();
                    break;
            }
        } catch (Exception ex) {
            ex.printStackTrace();
            return false;
        }

        return changed;
    }

    private static String blankToNull(String s) {
        return (s == null || s.isEmpty()) ? null : s;
    }

    private Point parsePointFromPanel(String label) {
        for (Component comp : panel.getComponents()) {
            if (comp instanceof JLabel lbl && lbl.getText().startsWith(label)) {
                int idx = panel.getComponentZOrder(lbl);
                JPanel fields = (JPanel) panel.getComponent(idx + 1);
                int x = Integer.parseInt(((JTextField) fields.getComponent(1)).getText());
                int y = Integer.parseInt(((JTextField) fields.getComponent(3)).getText());
                return new Point(x, y);
            }
        }
        return new Point(0, 0);
    }

    private List<Point> parsePolygonFromPanel() {
        for (Component comp : panel.getComponents()) {
            if (comp instanceof JLabel lbl && lbl.getText().startsWith("Vertex")) {
                int idx = panel.getComponentZOrder(lbl);
                JScrollPane sp = (JScrollPane) panel.getComponent(idx + 1);
                JTextArea area = (JTextArea) sp.getViewport().getView();
                List<Point> pts = new java.util.ArrayList<>();
                try {
                    for (String line : area.getText().split("\\R")) {
                        line = line.trim();
                        if (line.isEmpty()) continue;
                        String[] parts = line.split("[,;\\s]+");
                        if (parts.length != 2) return null;
                        pts.add(new Point(Integer.parseInt(parts[0]), Integer.parseInt(parts[1])));
                    }
                } catch (NumberFormatException ex) {
                    return null;
                }
                return pts;
            }
        }
        return null;
    }

    private Dimension parseDimensionFromPanel() {
        for (Component comp : panel.getComponents()) {
            if (comp instanceof JLabel lbl && lbl.getText().equals("Size:")) {
                int idx = panel.getComponentZOrder(lbl);
                JPanel fields = (JPanel) panel.getComponent(idx + 1);
                int w = Integer.parseInt(((JTextField) fields.getComponent(1)).getText());
                int h = Integer.parseInt(((JTextField) fields.getComponent(3)).getText());
                return new Dimension(w, h);
            }
        }
        return new Dimension(50, 50);
    }

    private String getTextFieldValue(String label) {
        for (Component comp : panel.getComponents()) {
            if (comp instanceof JLabel lbl && lbl.getText().startsWith(label)) {
                int idx = panel.getComponentZOrder(lbl);
                JTextField textField = (JTextField) panel.getComponent(idx + 1);
                return textField.getText();
            }
        }
        return null;
    }

    private boolean updateStrokeAndColor() {
        boolean changed = false;
        for (Component comp : panel.getComponents()) {
            if (comp instanceof JLabel lbl && lbl.getText().equals("Stroke width:")) {
                int idx = panel.getComponentZOrder(lbl);
                JTextField strokeField = (JTextField) panel.getComponent(idx + 1);
                float newStroke = Float.parseFloat(strokeField.getText());
                if (figure.stroke == null || figure.stroke.Stroke != newStroke) {
                    figure.stroke = new StrokeParam((int) newStroke);
                    changed = true;
                }
            } else if (comp instanceof JLabel lbl2 && lbl2.getText().equals("Color:")) {
                int idx = panel.getComponentZOrder(lbl2);
                JButton colorBtn = (JButton) panel.getComponent(idx + 1);
                Color c = colorBtn.getBackground();
                String newColor = String.format("#%02x%02x%02x", c.getRed(), c.getGreen(), c.getBlue());
                if (!newColor.equalsIgnoreCase(figure.color)) {
                    figure.color = newColor;
                    changed = true;
                }
            }
        }
        return changed;
    }

    private boolean updateFill() {
        for (Component comp : panel.getComponents()) {
            if (comp instanceof JCheckBox cb && cb.getText().equals("Fill shape")) {
                if (cb.isSelected() && figure.fill == null) {
                    figure.fill = new FillParam(1);
                    return true;
                } else if (!cb.isSelected() && figure.fill != null) {
                    figure.fill = null;
                    return true;
                }
            }
        }
        return false;
    }
}