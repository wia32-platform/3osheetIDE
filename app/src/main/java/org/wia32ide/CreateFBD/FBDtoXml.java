// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.CreateFBD;

import java.awt.Point;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import javax.swing.JTextField;

import org.wia32ide.GraphicsLib.FigureBounds;
import org.wia32ide.GraphicsLib.FigureType;
import org.wia32ide.GraphicsLib.Figures;
import org.wia32ide.GraphicsLib.StrokeParam;
import org.wia32ide.System.StartOpenSystem.LD_Unit;
import org.wia32ide.System.StartOpenSystem.ModelXml;

/** Serializes the function block drawn in the editor to {@code <LD_Unit>} XML. */
public class FBDtoXml {

    public static StringBuilder toXml(JTextField nameField, JTextField groupField,String DataType, String variablesText, String codeText, DrawingPanel drawingPanel, double Width, double Height)
    {
        return toXml(nameField, groupField, DataType, variablesText, codeText, null, drawingPanel, Width, Height);
    }

    /**
     * @param icon icon figures of the block; null/empty generates the default one (the block name as small text,
     *             as in GUnits.xml)
     */
    public static StringBuilder toXml(JTextField nameField, JTextField groupField,String DataType, String variablesText, String codeText, List<Figures> icon, DrawingPanel drawingPanel, double Width, double Height)
    {
        LD_Unit unit = new LD_Unit();
        unit.Name = nameField == null ? "" : nameField.getText();
        unit.Group = groupField == null ? "" : groupField.getText();
        unit.Width = (int) Math.round(Width);
        unit.Height = (int) Math.round(Height);
        // type declarations are free-form multi-line text, stored as <types> (read back by the compiler as ld_unit.types)
        unit.types = (DataType == null || DataType.isBlank()) ? null : DataType;
        unit.InParameter = params(variablesText);
        // code is stored as plain text exactly as typed (one string, no per-line splitting)
        unit.code = (codeText == null || codeText.isBlank()) ? new String[0] : new String[] { codeText };
        unit.lists = new ArrayList<>();
        if (drawingPanel.figures != null) {
            for (Figures f : drawingPanel.figures) {
                if (f != null) unit.lists.add(f);
            }
        }
        unit.icon = (icon != null && !icon.isEmpty()) ? icon : defaultIcon(unit.Name);

        try {
            return new StringBuilder(ModelXml.writeUnit(unit));
        } catch (IOException e) {
            throw new IllegalStateException("Unable to serialize function block: " + e.getMessage(), e);
        }
    }

    /** {@code <icon>} of a new block: its name as a small black text in the corner, like GUnits.xml does. */
    static List<Figures> defaultIcon(String name) {
        List<Figures> icon = new ArrayList<>();
        if (name == null || name.isBlank()) return icon;
        Figures t = new Figures(null,FigureType.TEXT, new Point(1, 13), "#000000", null, new StrokeParam(8));
        t.Tag = name.strip();
        icon.add(t);
        return icon;
    }

    /** Parameters split on ';' and line breaks: one entry (one {@code <p>}) per parameter. */
    private static String[] params(String text) {
        return CodeEditDialog.splitParams(text).toArray(String[]::new);
    }

    /** One entry per non-blank line; null/blank text gives an empty array. */
    private static String[] lines(String text) {
        if (text == null || text.isBlank()) return new String[0];
        return text.lines()
                .map(String::strip)
                .filter(l -> !l.isEmpty())
                .toArray(String[]::new);
    }

                        public static StringBuilder saveAndClose(JTextField nameField,JTextField groupField,String DataType,String variablesText,String codeText, List<Figures> icon, DrawingPanel drawingPanel,double  Width,double  Height) 
                        {
                            if (drawingPanel.figures == null || drawingPanel.figures.isEmpty()) {
                                System.err.println("No figures to save");
                                return null;
                            }

                            // --- 1. the box around ALL figures: minimum and maximum of every coordinate ---
                            java.awt.geom.Rectangle2D.Double box = FigureBounds.of(drawingPanel.figures);
                            if (box == null) {
                                System.err.println("No figures to save");
                                return null;
                            }
                            double minimalX = box.getMinX();
                            double minimalY = box.getMinY();
                            double maximalX = box.getMaxX();
                            double maximalY = box.getMaxY();

                            // --- 2️⃣ Shift the figures so that the minimum point is (0,0) ---
                            for (Figures f : drawingPanel.figures) {
                                if (f.xy != null) {
                                    f.xy.x -= minimalX;
                                    f.xy.y -= minimalY;
                                }
                                if (f.polygon != null) {
                                    for (Point pp : f.polygon) {
                                        if (pp == null) continue;
                                        pp.x -= minimalX;
                                        pp.y -= minimalY;
                                    }
                                }
                                if (f.x2y2 != null) {
                                    f.x2y2.x -= minimalX;
                                    f.x2y2.y -= minimalY;
                                }
                            }

                        StringBuilder jsn = FBDtoXml.toXml(nameField,
                            groupField,
                            DataType, 
                            variablesText, 
                            codeText,
                            icon,
                            drawingPanel,
                            maximalX - minimalX,
                            maximalY - minimalY);

                            return jsn;

                        }


    
}