// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.GraphicsLib;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

import org.wia32ide.LinkUtil.DebugBuild.Symbol;
import org.wia32ide.System.StartOpenSystem.LD_Unit;

import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.JsonIgnore; // Ignored by serialization
import com.fasterxml.jackson.dataformat.xml.annotation.JacksonXmlElementWrapper;
import com.fasterxml.jackson.dataformat.xml.annotation.JacksonXmlProperty;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
@JsonAutoDetect(fieldVisibility = JsonAutoDetect.Visibility.ANY)


public class Figures {

    @JsonIgnore
    public Graphics gc;
    
    public FigureType Type;

    @JsonDeserialize(using = PointDeserializer.class)
    public Point xy;

    @JsonDeserialize(using = PointDeserializer.class)
    public Point x2y2;
    
    @JacksonXmlElementWrapper(localName = "polygon")
    @JacksonXmlProperty(localName = "point")
    @JsonDeserialize(contentUsing = PointDeserializer.class) // For the points inside the polygon list
    public List<Point> polygon;

    public Dimension dimension;
    public StrokeParam stroke;
    public FillParam fill;
    public String color;
    
    @JsonIgnore
    public int X, Y;

    public LD_Unit ldunit;
    
    public String Tag;
    public String Value;
    public String Group;
    /** HMI: ID of the transferred block this figure belongs to (figures of one block move together). */
    public String Block;
    /** HMI: variables of the block (the ladder operands), joined with ';'. Kept so the view can be replaced. */
    public String BlockArgs;
    public String Style;
    public Symbol sm;

    public Figures() {}

    //------------------------------------LINE----------------------------------------------------//
    public Figures(LD_Unit ldunit,FigureType Type, Point xy, Point x2y2, String color, String Value, StrokeParam stroke) {
        this.ldunit=ldunit;
        this.Type = Type;
        this.xy = xy;
        this.x2y2 = x2y2;
        this.color = color;
        this.Value = Value;
        this.stroke = stroke;
    }

    //------------------------------------TEXT----------------------------------------------------//
    public Figures(LD_Unit ldunit,FigureType Type, Point xy, String color, String Value, StrokeParam stroke) {
        this.ldunit=ldunit;
        this.Type = Type;
        this.xy = xy;
        this.color = color;
        this.Value = Value;
        this.stroke = stroke;
    }

    //------------------------------------RECT*CIRC----------------------------------------------------//
    public Figures(LD_Unit ldunit,FigureType Type, Point xy, Dimension dimension, String color, String Value, StrokeParam stroke, FillParam fill) {
        this.ldunit=ldunit;
        this.Type = Type;
        this.xy = xy;
        this.dimension = dimension;
        this.color = color;
        this.Value = Value;
        this.stroke = stroke;
        this.fill = fill;
    }
    
    //------------------------------------POLYGON----------------------------------------------------//
    public Figures(LD_Unit ldunit,FigureType Type, List<Point> polygon, String color, String Value, StrokeParam stroke, FillParam fill) {
        this.ldunit=ldunit;
        this.Type = Type;
        this.polygon = polygon;
        this.color = color;
        this.Value = Value;
        this.stroke = stroke;
        this.fill = fill;
    }

    public int Draw(Graphics gc, int X, int Y) {
        this.gc = gc;
        this.X = X;
        this.Y = Y;
        switch (Type) 
        {
            case LINE: drawLine(); break;
            case LINEX: drawLineX(); break;
            case RECT: drawRectRound(); break;
            case TEXT: drawText(); break;
            case CIRCLE: drawCircle(); break;
            case POLYGON: drawPolygon(); break;
            default: break;
        }
        //if (Type == FigureType.POLYGON) { return 0; }
        if(dimension == null){ dimension = new Dimension(); }
        return dimension.width;
    }

    private void drawLine() 
    {
         gc.setColor(AnimFabric.parseColor(color));
         Graphics2D g2d = (Graphics2D) gc;
         g2d.setStroke(new BasicStroke((float) stroke.Stroke));

          if(Style!=null && sm!=null)
          {
                    if(Style.contains("onoff"))
                    {
                        gc.setColor(AnimFabric.onOff(sm.getValue(),Style));
                        g2d.drawLine((int) xy.x+X, (int) xy.y+Y, (int) x2y2.x+X, (int) x2y2.y+Y);

                    }
                    else if(Style.contains("scale"))
                    {   
                        Point A = new  Point((int) xy.x, (int) xy.y);
                        Point B = new Point( (int) x2y2.x, (int) x2y2.y);
                        Point res = AnimFabric.Scale(Style,A,B,sm.getValue());
                        if (res == null) { g2d.drawLine(xy.x+X, xy.y+Y, x2y2.x+X, x2y2.y+Y); return; }
                        // both ends come from the style, so the line cannot get skewed
                        g2d.drawLine(A.x+X, A.y+Y, res.x+X, res.y+Y);

                    }
                    else if(Style.contains("rotate"))
                    {   
                        Point A = new  Point((int) xy.x, (int) xy.y);
                        Point B = new Point( (int) x2y2.x, (int) x2y2.y);
                        Point res = AnimFabric.rotate(Style,A,B,sm.getValue());
                        if (res == null) { g2d.drawLine(xy.x+X, xy.y+Y, x2y2.x+X, x2y2.y+Y); return; }
                        g2d.drawLine(A.x+X, A.y+Y, res.x+X, res.y+Y);

                    }
          }
         else{
        g2d.drawLine((int) xy.x+X, (int) xy.y+Y, (int) x2y2.x+X, (int) x2y2.y+Y);
         }
    }
    
    private void drawLineX() {
                 gc.setColor(AnimFabric.parseColor(color));
        
          if(Style!=null && sm!=null)
          {
                    if(Style.contains("onoff"))
                    {
                        gc.setColor(AnimFabric.onOff(sm.getValue(),Style));

                    }
          }
        Graphics2D g2d = (Graphics2D) gc;
        g2d.setStroke(new BasicStroke((float) stroke.Stroke)); 
        g2d.drawLine((int) xy.x+X, (int) xy.y+Y, (int) x2y2.x+X, (int) x2y2.y+Y);
    }

    private void drawRectRound() {
        Graphics2D g2d = (Graphics2D) gc;
        gc.setColor(AnimFabric.parseColor(color));
        
          if(Style!=null && sm!=null)
          {
                    if(Style.contains("onoff"))
                    {
                        gc.setColor(AnimFabric.onOff(sm.getValue(),Style));

                    }
          }

        int minSide = Math.min(dimension.width, dimension.height);
        int round = minSide / 6; 

        if (round > 25) { round = 25; }
        if (round < 0) { round = 0; }
        
        if (stroke == null) {
            g2d.setStroke(new BasicStroke(1));
        } else {
            g2d.setStroke(new BasicStroke(stroke.Stroke));
        }
        
        if (fill != null) {
            g2d.fillRoundRect(xy.x + X, xy.y + Y, dimension.width, dimension.height, round, round);
        } else {
            g2d.drawRoundRect(xy.x + X, xy.y + Y, dimension.width, dimension.height, round, round);
        }
    }

    private void drawText()
    {
        String text="";
        if(Tag!=null)
        {
            text = Tag;
        }
        if(Value!=null)
        {
            text = Value;
        }

        if(Tag != null)
        {
            Pattern PATTERN = Pattern.compile("^(I_V|Q_V|AI_V)\\[\\d+\\]$");

            boolean isinout = PATTERN.matcher(Tag).matches();
            if(isinout){color = "#ff8800";}
        }

          gc.setColor(AnimFabric.parseColor(color));


        
          if(Style!=null && sm!=null)
          {
                    if(Style.contains("onoff"))
                    {
                        gc.setColor(AnimFabric.onOff(sm.getValue(),Style));

                    }
          }
        Font font = new Font("Arial", Font.PLAIN, stroke.Stroke);
        gc.setFont(font);
        
        FontMetrics fm = gc.getFontMetrics();
        if(this.dimension == null){ this.dimension = new Dimension(); }
        this.dimension.width = fm.stringWidth(text);

        if(sm!=null)
        {
            text=""+sm.getValue();
        }

        gc.drawString(text, xy.x + X, xy.y + Y);
    }

    private void drawCircle() {

        
         gc.setColor(AnimFabric.parseColor(color));
        
          if(Style!=null && sm!=null)
          {
                    if(Style.contains("onoff"))
                    {
                        gc.setColor(AnimFabric.onOff(sm.getValue(),Style));

                    }
          }





        
        Graphics2D g2d = (Graphics2D) gc;
        g2d.setStroke(new BasicStroke(stroke.Stroke));

        if(fill != null) {
            g2d.fillOval(xy.x + X, xy.y + Y, dimension.width, dimension.height);
        } else {
            g2d.drawOval(xy.x + X, xy.y + Y, dimension.width, dimension.height);
        }
    }

    private void drawPolygon() 
    {
        if (polygon == null || polygon.size() < 2) { return; }

        gc.setColor(AnimFabric.parseColor(color));
        if (Style != null && sm != null && Style.contains("onoff")) {
            gc.setColor(AnimFabric.onOff(sm.getValue(), Style));
        }

        Graphics2D g2d = (Graphics2D) gc;
        g2d.setStroke(new BasicStroke(stroke == null ? 1 : stroke.Stroke));

        int n = polygon.size();
        int[] arrayX = new int[n];
        int[] arrayY = new int[n];

        for (int i = 0; i < n; i++) {
            Point p = polygon.get(i);
            arrayX[i] = p.x + X;
            arrayY[i] = p.y + Y;
        }

        if (fill != null) {
            g2d.fillPolygon(arrayX, arrayY, n);
        } else {
            g2d.drawPolygon(arrayX, arrayY, n);
        }
    }

    /**
     * Moves the figure by (dx, dy): start/end points, polygon vertices and the coordinates
     * inside the animation style (scale=/rotate=), which are absolute like the points.
     */
    public void translate(int dx, int dy) {
        Style = AnimFabric.shiftStyle(Style, dx, dy);
        if (xy != null) { xy.translate(dx, dy); }
        if (x2y2 != null) { x2y2.translate(dx, dy); }
        if (polygon != null) {
            for (Point p : polygon) { if (p != null) { p.translate(dx, dy); } }
        }
    }

    /** Bounding box in canvas coordinates; empty (0,0,0,0) when it cannot be computed. */
    @JsonIgnore
    public Rectangle bounds() {
        if (Type == null) { return new Rectangle(); }
        int pad = Math.max(2, stroke == null ? 1 : stroke.Stroke);
        Rectangle r;
        switch (Type) {
            case LINE:
            case LINEX:
                if (xy == null || x2y2 == null) { return new Rectangle(); }
                r = new Rectangle(Math.min(xy.x, x2y2.x), Math.min(xy.y, x2y2.y),
                        Math.abs(xy.x - x2y2.x), Math.abs(xy.y - x2y2.y));
                r.grow(pad, pad);
                return r;
            case RECT:
            case CIRCLE:
                if (xy == null || dimension == null) { return new Rectangle(); }
                return new Rectangle(xy.x, xy.y, dimension.width, dimension.height);
            case POLYGON:
                if (polygon == null || polygon.isEmpty()) { return new Rectangle(); }
                r = null;
                for (Point p : polygon) {
                    if (p == null) { continue; }
                    if (r == null) { r = new Rectangle(p.x, p.y, 0, 0); } else { r.add(p); }
                }
                return r == null ? new Rectangle() : r;
            case TEXT:
                if (xy == null) { return new Rectangle(); }
                int size = stroke == null ? 12 : stroke.Stroke;
                String text = Value != null && !Value.isEmpty() ? Value : (Tag == null ? "" : Tag);
                int w = dimension != null && dimension.width > 0 ? dimension.width : Math.max(10, text.length() * 7);
                // the text is drawn from its baseline at xy
                return new Rectangle(xy.x, xy.y - size, w, size + 4);
            default:
                return new Rectangle();
        }
    }

    public Figures toClone()
    {
        Figures copy = new Figures();
        copy.gc = this.gc;
        copy.Type = this.Type;
        if (this.xy != null) {
            copy.xy = new Point(this.xy.x, this.xy.y);
        }
        if (this.x2y2 != null) {
            copy.x2y2 = new Point(this.x2y2.x, this.x2y2.y);
        }
        if (this.polygon != null) {
            copy.polygon = new ArrayList<>();
            for (Point p : this.polygon) {
                copy.polygon.add(new Point(p.x, p.y));
            }
        }
        if(this.dimension != null) {
            copy.dimension = new Dimension(this.dimension.width, this.dimension.height);
        }
        if(this.stroke != null) {
            copy.stroke = new StrokeParam(this.stroke.Stroke);
        }
        if(this.fill != null) {
            copy.fill = new FillParam(this.fill.Fill);
        }
        copy.color = this.color;
        copy.Tag = this.Tag;
        copy.Value = this.Value;
        copy.X = this.X;
        copy.Y = this.Y;
        copy.Style = this.Style;
        copy.Group = this.Group;
        copy.Block = this.Block;
        copy.ldunit = this.ldunit;
        copy.BlockArgs = this.BlockArgs;
        return copy;
    }
}