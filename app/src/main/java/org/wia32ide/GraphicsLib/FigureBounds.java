// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.GraphicsLib;

import java.awt.Point;
import java.awt.geom.Rectangle2D;
import java.util.List;

/**
 * The one place that measures a drawing: walks over ALL figures and keeps the minimum and the
 * maximum of every coordinate they use. The width and height of a function block (library) and of
 * a whole HMI scheme are taken from this box, so every figure is counted the same way everywhere.
 *
 * <ul>
 *   <li>LINE / LINEX: both end points;</li>
 *   <li>RECT / CIRCLE: the corner {@code xy} and the opposite corner {@code xy + dimension};</li>
 *   <li>POLYGON: every vertex;</li>
 *   <li>TEXT: drawn from its baseline, so it takes {@code [y - size, y]} in height and the
 *       real or estimated width of the shown string.</li>
 * </ul>
 */
public final class FigureBounds {

    private FigureBounds() {}

    /** Font size of a text figure. */
    public static int textSize(Figures f) {
        return f.stroke != null ? f.stroke.Stroke : 12;
    }

    /** Width of a text figure (the real one when it was already drawn, otherwise an estimate). */
    public static int textWidth(Figures f) {
        int size = textSize(f);
        return (f.dimension != null && f.dimension.width > 0)
                ? f.dimension.width
                : (f.Value != null ? (int) (f.Value.length() * size * 0.6)
                : f.Tag != null ? (int) (f.Tag.length() * size * 0.6) : size);
    }

    /**
     * Box around all the figures: x/y = minimum coordinates, width/height = maximum minus minimum.
     *
     * @return the box, or null when there is nothing to measure (no figures or no coordinates)
     */
    public static Rectangle2D.Double of(List<Figures> list) {
        if (list == null) { return null; }
        double minX = Double.MAX_VALUE, minY = Double.MAX_VALUE;
        double maxX = -Double.MAX_VALUE, maxY = -Double.MAX_VALUE;
        boolean any = false;

        for (Figures f : list) {
            if (f == null || f.Type == null) { continue; }
            double[][] pts = points(f);
            for (double[] p : pts) {
                any = true;
                minX = Math.min(minX, p[0]);
                minY = Math.min(minY, p[1]);
                maxX = Math.max(maxX, p[0]);
                maxY = Math.max(maxY, p[1]);
            }
        }
        return any ? new Rectangle2D.Double(minX, minY, maxX - minX, maxY - minY) : null;
    }

    /** The extreme points of one figure (empty when it has no coordinates). */
    private static double[][] points(Figures f) {
        switch (f.Type) {
            case POLYGON:
                if (f.polygon == null) { return new double[0][]; }
                int n = 0;
                for (Point p : f.polygon) { if (p != null) { n++; } }
                double[][] poly = new double[n][];
                int i = 0;
                for (Point p : f.polygon) { if (p != null) { poly[i++] = new double[] { p.x, p.y }; } }
                return poly;
            case LINE:
            case LINEX:
                if (f.xy == null) { return new double[0][]; }
                if (f.x2y2 == null) { return new double[][] { { f.xy.x, f.xy.y } }; }
                return new double[][] { { f.xy.x, f.xy.y }, { f.x2y2.x, f.x2y2.y } };
            case RECT:
            case CIRCLE:
                if (f.xy == null) { return new double[0][]; }
                if (f.dimension == null) { return new double[][] { { f.xy.x, f.xy.y } }; }
                return new double[][] { { f.xy.x, f.xy.y },
                        { f.xy.x + f.dimension.width, f.xy.y + f.dimension.height } };
            case TEXT:
                if (f.xy == null) { return new double[0][]; }
                int size = textSize(f);
                int w = textWidth(f);
                return new double[][] { { f.xy.x, f.xy.y - size }, { f.xy.x + w, f.xy.y } };
            default:
                return new double[0][];
        }
    }
}
