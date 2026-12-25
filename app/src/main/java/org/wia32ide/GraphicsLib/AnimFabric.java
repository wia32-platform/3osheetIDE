// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.GraphicsLib;

import java.awt.Color;
import java.awt.Point;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public  class AnimFabric {

        
      public static Color onOff(long val, String style)
      {

                        String[] arr = style.split(":");
                        if(val>0)
                        { return parseColor(arr[1]);}


                return null;
      }
/**
 * Moves the coordinates stored inside an animation style by (dx, dy), so the animation follows
 * a figure that was moved: scale=(start,end,x1,y1,x2,y2) and
 * rotate=(start,end,angle,cx,cy,x1,y1,x2,y2). The range and the angle are not coordinates and
 * stay as they are; onoff:#color and any other text is returned unchanged.
 */
public static String shiftStyle(String style, int dx, int dy) {
    if (style == null || (dx == 0 && dy == 0)) { return style; }
    Matcher m = Pattern.compile("^(scale|rotate)=\\((.*)\\)$").matcher(style.replace(" ", "").trim());
    if (!m.matches()) { return style; }
    String kind = m.group(1);
    String[] p = m.group(2).split(",");
    int first = kind.equals("scale") ? 2 : 3;            // index of the first coordinate
    int expected = kind.equals("scale") ? 6 : 9;
    if (p.length != expected) { return style; }
    try {
        for (int i = first; i + 1 < p.length; i += 2) {
            p[i]     = String.valueOf(Integer.parseInt(p[i]) + dx);
            p[i + 1] = String.valueOf(Integer.parseInt(p[i + 1]) + dy);
        }
        for (int i = 0; i < first; i++) { Integer.parseInt(p[i]); }   // the rest must be numbers too
    } catch (NumberFormatException e) {
        return style;
    }
    return kind + "=(" + String.join(",", p) + ")";
}

public static Point Scale(String str, Point A, Point B, double value) {

    Pattern pattern = Pattern.compile("scale=\\((-?\\d+),\\s*(-?\\d+),\\s*(-?\\d+),\\s*(-?\\d+),\\s*(-?\\d+),\\s*(-?\\d+)\\)");
    Matcher matcher = pattern.matcher(str.replace(" ", "").trim());

    if (matcher.matches()) {
        int start = Integer.parseInt(matcher.group(1));
        int end   = Integer.parseInt(matcher.group(2));
        int x1    = Integer.parseInt(matcher.group(3));
        int y1    = Integer.parseInt(matcher.group(4));
        int x2    = Integer.parseInt(matcher.group(5));
        int y2    = Integer.parseInt(matcher.group(6));

        if (A != null) {
            A.setLocation(x1, y1);
        }
        if (B != null) {
            B.setLocation(x2, y2);
        }

        if (end == start) {
            return new Point(x1, y1);
        }

        // Clamp value to [start, end] and compute the ratio
        double clampedValue = Math.max(start, Math.min(end, value));
        double t = (clampedValue - start) / (double) (end - start);

        int currentX = (int) Math.round(x1 + t * (x2 - x1));
        int currentY = (int) Math.round(y1 + t * (y2 - y1));

        return new Point(currentX, currentY);
    } else {

    }

    return null;
}
public static Point rotate(String str, Point A, Point B, double value) {
     str = str.replace(" ", "");
    Pattern pattern = Pattern.compile("rotate=\\((-?\\d+),\\s*(-?\\d+),\\s*(-?\\d+),\\s*(-?\\d+),\\s*(-?\\d+),\\s*(-?\\d+),\\s*(-?\\d+),\\s*(-?\\d+),\\s*(-?\\d+)\\)");
    Matcher matcher = pattern.matcher(str.trim());

    if (matcher.matches()) {
        int start    = Integer.parseInt(matcher.group(1)); // Minimum sensor value (0)
        int end      = Integer.parseInt(matcher.group(2)); // Maximum sensor value (100)
        int maxAngle = Integer.parseInt(matcher.group(3)); // Maximum angle in degrees (270)
        int cx       = Integer.parseInt(matcher.group(4)); // Rotation center X (51)
        int cy       = Integer.parseInt(matcher.group(5)); // Rotation center Y (55)
        int x1       = Integer.parseInt(matcher.group(6)); // Start point X (51)
        int y1       = Integer.parseInt(matcher.group(7)); // Start point Y (55)
        int x2       = Integer.parseInt(matcher.group(8)); // End point X (10)
        int y2       = Integer.parseInt(matcher.group(9)); // End point Y (80)

        // Clamp the sensor value to the range [start, end]
        double clampedValue = Math.max(start, Math.min(end, value));
        
        // Current angle in radians by linear interpolation
        double currentAngleDegrees = 0.0;
        if (end != start) {
            currentAngleDegrees = ((clampedValue - start) / (double) (end - start)) * maxAngle;
        }
        // In Java (AWT) graphics the Y axis points down.
        // For clockwise rotation, keep the value positive.
        double angleRadians = Math.toRadians(currentAngleDegrees);

        // Rotation matrix around (cx, cy) for the end point (x2, y2)
        // An HMI needle usually rotates only its tip; the start (x1, y1) equals the center (cx, cy)
        int rotatedX = (int) Math.round(cx + (x2 - cx) * Math.cos(angleRadians) - (y2 - cy) * Math.sin(angleRadians));
        int rotatedY = (int) Math.round(cy + (x2 - cx) * Math.sin(angleRadians) + (y2 - cy) * Math.cos(angleRadians));

        // If the object is complex and (x1, y1) differs from the rotation center, rotate it too:
        int rotatedX1 = (int) Math.round(cx + (x1 - cx) * Math.cos(angleRadians) - (y1 - cy) * Math.sin(angleRadians));
        int rotatedY1 = (int) Math.round(cy + (x1 - cx) * Math.sin(angleRadians) + (y1 - cy) * Math.cos(angleRadians));

        // Update the passed Point objects so that the HMI can repaint them
        if (A != null) {
            A.setLocation(rotatedX1, rotatedY1);
        }
        if (B != null) {
            B.setLocation(rotatedX, rotatedY);
        }

        // Return the new position of the needle tip / object
        return new Point(rotatedX, rotatedY);
    } else {
    
    }

    return null;
}





        public static Color parseColor(String colorStr) {
        try {
            return Color.decode(colorStr);
        } catch (NumberFormatException e) {
            return Color.BLACK; 
        }
    }

    
    
}