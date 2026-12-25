// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.GraphicsLib;

public enum FigureType {
    LINE,
    LINEX,
    RECT,
    TEXT,
    CIRCLE,
    POLYGON,
    GROUP;

    @Override
    public String toString() {
        switch (this) {
            case LINE:
                return "Line";
            case LINEX:
                return "LineX";
            case RECT:
                return "Rectangle";
            case TEXT:
                return "Text";
            case CIRCLE:
                return "Circle";
            case POLYGON:
                return "Polygon";
            case GROUP:
                return "Group";
            default:
                return "Unknown";
        }
    }
}