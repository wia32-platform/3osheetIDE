// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.CreateFBD;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.Point;
import java.awt.RenderingHints;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseMotionAdapter;
import java.awt.event.MouseWheelEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

import javax.swing.JPanel;
import javax.swing.SwingUtilities;

import org.wia32ide.GraphicsLib.FigureBounds;
import org.wia32ide.GraphicsLib.FigureType;
import org.wia32ide.GraphicsLib.Figures;
import org.wia32ide.GraphicsLib.FillParam;
import org.wia32ide.GraphicsLib.StrokeParam;

public class DrawingPanel extends JPanel {
    private Point curr = null;
    private Color currentDrawingColor = Color.BLACK;
    private int selectedFigureIndex = -1;
    public FigureType figureType;
    public List<Figures> figures;
    public Point A, B;
    CreateFBD cfbd;

    public List<Point> listpoints;

    /** Called on any change of the figures list (add/remove/clear). */
    public Runnable onFiguresChanged;

    /** Vertices of the polygon being drawn. */
    private final List<Point> polyPoints = new ArrayList<>();
    /** Distance (px) to the first vertex at which a click closes the polygon. */
    private static final int POLY_CLOSE_DISTANCE = 10;

    public void fireFiguresChanged() {
        if (onFiguresChanged != null) {
            onFiguresChanged.run();
        }
    }

    private boolean shiftbutton=false;

    // ------------------------------------------------------------------ VIEW (zoom / pan)
    private static final double MIN_ZOOM = 0.1;
    private static final double MAX_ZOOM = 16.0;
    /** View zoom: screen px = model coordinates * zoom. */
    private double zoom = 1.0;
    /** Screen offset of the model origin (px). */
    private double offX = 0, offY = 0;
    private Point lastScreen = null;
    private Point panStart = null;
    private double panOffX, panOffY;
    private final ZoomBar zoomBar;
    /** Called when the zoom changes. */
    public Runnable onZoomChanged;


    public DrawingPanel(CreateFBD cfbd) 
    {
        this.figures = new ArrayList<>(); 
        this.cfbd = cfbd;
        listpoints = new ArrayList<>(); 
        
        setBackground(Color.WHITE);

        // Zoom bar in the corner (layout=null, so it does not intercept the mouse over the whole area)
        setLayout(null);
        zoomBar = new ZoomBar(this);
        onZoomChanged = zoomBar::refresh;
        add(zoomBar);
        addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                layoutZoomBar();
            }
        });

        // Ctrl+wheel / Ctrl +/-/0
        bindKey("ctrl EQUALS", "zoomIn", this::zoomIn);
        bindKey("ctrl ADD", "zoomIn2", this::zoomIn);
        bindKey("ctrl MINUS", "zoomOut", this::zoomOut);
        bindKey("ctrl SUBTRACT", "zoomOut2", this::zoomOut);
        bindKey("ctrl 0", "zoomReset", this::resetView);

        // Enter finishes the polygon, Esc cancels drawing
        getInputMap(WHEN_IN_FOCUSED_WINDOW).put(javax.swing.KeyStroke.getKeyStroke("ENTER"), "finishPolygon");
        getActionMap().put("finishPolygon", new javax.swing.AbstractAction() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                finishPolygon();
            }
        });
        getInputMap(WHEN_IN_FOCUSED_WINDOW).put(javax.swing.KeyStroke.getKeyStroke("ESCAPE"), "cancelDrawing");
        getActionMap().put("cancelDrawing", new javax.swing.AbstractAction() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                cancelDrawing();
            }
        });

        addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                handleMouseClick(e);
            }

            @Override
            public void mousePressed(MouseEvent e) {
                if (SwingUtilities.isMiddleMouseButton(e)) {
                    panStart = e.getPoint();
                    panOffX = offX;
                    panOffY = offY;
                    setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.MOVE_CURSOR));
                }
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                if (panStart != null) {
                    panStart = null;
                    setCursor(java.awt.Cursor.getDefaultCursor());
                }
            }
        });

        addMouseWheelListener((MouseWheelEvent e) -> {
            double factor = e.getWheelRotation() < 0 ? 1.15 : 1 / 1.15;
            setZoom(zoom * factor, e.getX(), e.getY());
        });

        addMouseMotionListener(new MouseMotionAdapter() {
            @Override
            public void mouseMoved(MouseEvent e) {
                updateCurr(e.getPoint());
                repaint();
            }

            @Override
            public void mouseDragged(MouseEvent e) {
                if (panStart != null) {
                    offX = panOffX + (e.getX() - panStart.x);
                    offY = panOffY + (e.getY() - panStart.y);
                    updateCurr(e.getPoint());
                    repaint();
                    return;
                }
                updateCurr(e.getPoint());
                repaint();
            }
        });
    }

    public void setSelectedFigureIndex(int index) {
        this.selectedFigureIndex = index;
        repaint();
    }

    public void setCurrentColor(Color color) {
        this.currentDrawingColor = color;
    }

    private void handleMouseClick(MouseEvent e) 
    {
        if (SwingUtilities.isMiddleMouseButton(e)) {
            return; // middle button: pan
        }
        Point m = toModel(e.getPoint());
        int x = m.x;
        int y = m.y;

        if (figureType == FigureType.POLYGON) {
            handlePolygonClick(e);
            repaint();
            return;
        }


        /*
        if(cfbd.center)
        {
            cfbd.center=false;
             figurescenter(x,y);
             return;
        }
             */

        if (figureType != null) {
            if (A == null) {
                A = new Point(x, y);
            } else if (B == null) {
                B = new Point(x, y);
                
                // Create the figure once there are two points
                createFigureFromPoints();
            }
        }

        repaint();
    }

    private void createFigureFromPoints() {
        if (figureType != null && A != null && B != null) 
        {
            String hexColor = String.format("#%02x%02x%02x",
                    currentDrawingColor.getRed(),
                    currentDrawingColor.getGreen(),
                    currentDrawingColor.getBlue());

            Figures newFigure = null;
            
            switch (figureType) 
            {
                case LINE:
                    int crX=curr.x;
                    int crY=curr.y;
                    double snap = snapDist();
                    if(Math.abs(B.y-A.y)<snap){crY = A.y;}
                    if(Math.abs(B.x-A.x)<snap){crX = A.x;}
                    newFigure = new Figures(null,FigureType.LINE, new Point(A.x, A.y), 
                            new Point(crX,crY), hexColor, null, new StrokeParam(1));
                    break;
                case RECT:
                    int width = Math.abs(B.x - A.x);
                    int height = Math.abs(B.y - A.y);
                    int rectX = Math.min(A.x, B.x);
                    int rectY = Math.min(A.y, B.y);
                    newFigure = new Figures(null,FigureType.RECT, new Point(rectX, rectY), 
                            new Dimension(width, height), hexColor, null, 
                            new StrokeParam(2), new FillParam(0));
                    break;
                case CIRCLE:
                    // A circle uses the center point and radius
                    int centerX = A.x;
                    int centerY = A.y;
                    int radius = (int) Math.sqrt(Math.pow(B.x - A.x, 2) + Math.pow(B.y - A.y, 2)) / 2;
                    newFigure = new Figures(null,FigureType.CIRCLE, new Point(centerX, centerY), 
                            new Dimension(radius * 2, radius * 2), hexColor, null, 
                            new StrokeParam(2), new FillParam(0));
                    break;
                case TEXT:
                    newFigure = new Figures(null,FigureType.TEXT, new Point(B.x, B.y), 
                            hexColor, null, new StrokeParam(14));
                    newFigure.Tag = "Text";   // fixed text; <Value> is for run-time substitution
                    break;
                default:
                    break;
            }
            
            if (newFigure != null) {
                figures.add(newFigure);
                fireFiguresChanged();

                listpoints.add(newFigure.xy);
                if(newFigure.Type==FigureType.LINE)
                {
                    listpoints.add(newFigure.x2y2);
                }
            }

            // Reset for the next figure
            figureType = null;
            A = null;
            B = null;
        }
    }

    @Override
    protected void paintComponent(Graphics g) 
    {
        super.paintComponent(g);
        Graphics2D g2d = (Graphics2D) g.create();
        g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        // do not draw over the border
        Insets in = getInsets();
        g2d.clipRect(in.left, in.top, getWidth() - in.left - in.right, getHeight() - in.top - in.bottom);
        Graphics2D screen = (Graphics2D) g2d.create(); // without the transform, for markers

        g2d.translate(offX, offY);
        g2d.scale(zoom, zoom);

        for (int i = 0; i < figures.size(); i++) 
        {
            Figures f = figures.get(i);
            Color color = Color.decode(f.color);
            g2d.setColor(color);
            f.Draw(g2d, 0, 0);

            if (i == selectedFigureIndex) 
            {
                g2d.setColor(Color.RED);
                paintSelection(g2d, f);
            }
        }

        paintPolygonPreview(g2d);

        // Draw the figure in progress (preview)
        if (figureType != null && A != null && curr != null)
        {
            String hexColor = String.format("#%02x%02x%02x",currentDrawingColor.getRed(),currentDrawingColor.getGreen(),currentDrawingColor.getBlue());

            Figures previewFigure = null;
            
            switch (figureType) {
                case LINE:
                    int crX=curr.x;
                    int crY=curr.y;
                    double snap = snapDist();
                    if(Math.abs(A.y-curr.y)<snap){crY = A.y;}
                    if(Math.abs(A.x-curr.x)<snap){crX = A.x;}
                    previewFigure = new Figures(null,FigureType.LINE, new Point(A.x, A.y),
                            new Point(crX, crY), hexColor, null, new StrokeParam(1));
                    break;
                case RECT:
                    int width = Math.abs(curr.x - A.x);
                    int height = Math.abs(curr.y - A.y);
                    int rectX = Math.min(A.x, curr.x);
                    int rectY = Math.min(A.y, curr.y);
                    previewFigure = new Figures(null,FigureType.RECT, new Point(rectX, rectY),
                            new Dimension(width, height), hexColor, null,
                            new StrokeParam(2), new FillParam(0));
                    break;
                case CIRCLE:
                    int centerX = (A.x);
                    int centerY = (A.y);
                    int radius = (int) Math.sqrt(Math.pow(curr.x - A.x, 2) + Math.pow(curr.y - A.y, 2)) / 2;
                    previewFigure = new Figures(null,FigureType.CIRCLE, new Point(centerX, centerY),
                            new Dimension(radius * 2, radius * 2), hexColor, null,
                            new StrokeParam(2), new FillParam(0));
                    break;
                case TEXT:
                    // For text, just show the insertion point
                    g2d.setColor(Color.BLUE);
                    g2d.fill(new Ellipse2D.Double(curr.x - 3 / zoom, curr.y - 3 / zoom, 6 / zoom, 6 / zoom));
                    break;
                default:
                    break;
            }
            
            if (previewFigure != null) {
                previewFigure.Draw(g2d, 0, 0);
            }
        }
        g2d.dispose();

        // Crosshairs of the cursor and the first point have a constant screen size
        if (figureType != null && curr != null) {
            drawCross(screen, curr);
        }
        if (figureType != null && A != null) {
            drawCross(screen, A);
        }
        screen.dispose();
    }

    private void drawCross(Graphics2D gs, Point modelPt) {
        int sx = (int) Math.round(modelPt.x * zoom + offX);
        int sy = (int) Math.round(modelPt.y * zoom + offY);
        gs.setColor(new Color(0xff2222));
        gs.setStroke(new BasicStroke(1f));
        gs.drawLine(sx - 4, sy, sx + 4, sy);
        gs.drawLine(sx, sy - 4, sx, sy + 4);
    }

    public void keyPressed(KeyEvent e) 
    {
            if (e.isShiftDown()) {
                

                shiftbutton = true;
            }
    }

    public void startDrawing(FigureType type) {
        this.figureType = type;
        this.A = null;
        this.B = null;
        this.polyPoints.clear();
        repaint();
    }
    
    public void clearDrawing() {
        figures.clear();
        listpoints.clear();
       fireFiguresChanged();
        repaint();
    }
    
    public void removeSelectedFigure() {
        if (selectedFigureIndex >= 0 && selectedFigureIndex < figures.size()) {
            figures.remove(selectedFigureIndex);
            selectedFigureIndex = -1;
            rebuildMagnetPoints();
           fireFiguresChanged();
            repaint();
        }
    }

    private void figurescenter(int x,int y)
    {
        for (Figures figures2 : figures) {

            if(figures2.Type==FigureType.LINE)
            {
                figures2.xy.x+=x;
                figures2.x2y2.x+=x;
                figures2.xy.y+=y;
                figures2.x2y2.y+=y;
            }
            else if(figures2.Type==FigureType.CIRCLE||figures2.Type==FigureType.RECT)
            {
                figures2.xy.x+=x;
                figures2.xy.y+=y;
            }
            else if(figures2.Type==FigureType.POLYGON && figures2.polygon != null)
            {
                for (Point pp : figures2.polygon) {
                    pp.x+=x;
                    pp.y+=y;
                }
            }
            else if(figures2.Type==FigureType.TEXT)
            {

                figures2.xy.x+=x;
                figures2.xy.y+=y;

            }
            
        }
         repaint();
    }



    // ------------------------------------------------------------------ POLYGON

    private void handlePolygonClick(MouseEvent e) {
        // Right button or double click finishes the polygon.
        // (the first click of the double click has already added the last vertex)
        if (javax.swing.SwingUtilities.isRightMouseButton(e) || e.getClickCount() >= 2) {
            finishPolygon();
            return;
        }

        updateCurr(e.getPoint());
        Point pt = new Point(curr);

        // A click near the first vertex closes the polygon
        if (polyPoints.size() >= 3 && pt.distance(polyPoints.get(0)) < POLY_CLOSE_DISTANCE / zoom) {
            finishPolygon();
            return;
        }

        // Do not add two identical vertices in a row
        if (!polyPoints.isEmpty() && pt.equals(polyPoints.get(polyPoints.size() - 1))) {
            return;
        }

        polyPoints.add(pt);
    }

    /** Creates a polygon from the collected vertices (at least 3 are required). */
    public void finishPolygon() {
        if (figureType != FigureType.POLYGON) {
            return;
        }

        if (polyPoints.size() >= 3) {
            String hexColor = String.format("#%02x%02x%02x",
                    currentDrawingColor.getRed(),
                    currentDrawingColor.getGreen(),
                    currentDrawingColor.getBlue());

            List<Point> pts = new ArrayList<>(polyPoints);
            Figures polygonFigure = new Figures(null,FigureType.POLYGON, pts, hexColor, null,
                    new StrokeParam(2), new FillParam(0));
            figures.add(polygonFigure);
            listpoints.addAll(pts);
            fireFiguresChanged();
        }

        polyPoints.clear();
        figureType = null;
        repaint();
    }

    /** Cancels the current drawing (Esc). */
    public void cancelDrawing() {
        polyPoints.clear();
        A = null;
        B = null;
        figureType = null;
        repaint();
    }

    private void paintPolygonPreview(Graphics2D g2d) {
        if (figureType != FigureType.POLYGON || polyPoints.isEmpty()) {
            return;
        }

        Graphics2D g = (Graphics2D) g2d.create();
        float px = (float) (1.0 / zoom); // 1 screen pixel in model coordinates
        g.setColor(currentDrawingColor);
        g.setStroke(new BasicStroke(1.5f * px));

        for (int i = 1; i < polyPoints.size(); i++) {
            Point p = polyPoints.get(i - 1);
            Point q = polyPoints.get(i);
            g.draw(new Line2D.Double(p.x, p.y, q.x, q.y));
        }

        Point first = polyPoints.get(0);
        Point last = polyPoints.get(polyPoints.size() - 1);
        boolean canClose = false;

        if (curr != null) {
            g.setStroke(new BasicStroke(px, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER,
                    10f * px, new float[] { 4f * px, 4f * px }, 0f));
            g.draw(new Line2D.Double(last.x, last.y, curr.x, curr.y));
            if (polyPoints.size() >= 3) {
                g.draw(new Line2D.Double(curr.x, curr.y, first.x, first.y));
                canClose = curr.distance(first) < POLY_CLOSE_DISTANCE / zoom;
            }
        }

        g.setStroke(new BasicStroke(px));
        g.setColor(new Color(0xff2222));
        for (Point p : polyPoints) {
            g.draw(new Rectangle2D.Double(p.x - 3 * px, p.y - 3 * px, 6 * px, 6 * px));
        }
        if (canClose) {
            g.setColor(new Color(0x22aa22));
            g.fill(new Ellipse2D.Double(first.x - 5 * px, first.y - 5 * px, 10 * px, 10 * px));
        }
        g.dispose();
    }

    /** Marker of the selected figure. A polygon has no xy, so all vertices are marked. */
    private void paintSelection(Graphics2D g2d, Figures f) {
        double px = 1.0 / zoom;
        if (f.Type == FigureType.POLYGON) {
            if (f.polygon != null) {
                g2d.setColor(Color.RED);
                g2d.setStroke(new BasicStroke((float) px));
                for (Point p : f.polygon) {
                    g2d.draw(new Rectangle2D.Double(p.x + f.X - 3 * px, p.y + f.Y - 3 * px, 6 * px, 6 * px));
                }
            }
            return;
        }
        if (f.xy != null) {
            g2d.setColor(new Color(0xff2222));
            g2d.setStroke(new BasicStroke((float) (2 * px)));
            g2d.draw(new Ellipse2D.Double(f.xy.x + f.X - 3 * px, f.xy.y + f.Y - 3 * px, 6 * px, 6 * px));
        }
    }

    public Point Magneto()
    {
        double snap = snapDist();
        for (Point pts : listpoints) 
        {
            if (Math.abs(pts.x - curr.x) < snap && Math.abs(pts.y - curr.y) < snap)
            {
                return pts;
            }
        }
        return null;
    }

    // ------------------------------------------------------------------ VIEW API

    public double getZoom() {
        return zoom;
    }

    /** Snap distance (15 screen px) in model coordinates. */
    private double snapDist() {
        return 15.0 / zoom;
    }

    /** Screen coordinates -> model coordinates. */
    private Point toModel(Point screenPt) {
        return new Point((int) Math.round((screenPt.x - offX) / zoom),
                         (int) Math.round((screenPt.y - offY) / zoom));
    }

    private void updateCurr(Point screenPt) {
        lastScreen = screenPt;
        curr = toModel(screenPt);
        Point mgn = Magneto();
        if (mgn != null) {
            curr = mgn;
        }
    }

    /** Zooms keeping the point under (cx, cy) in screen coordinates. */
    public void setZoom(double z, double cx, double cy) {
        z = Math.max(MIN_ZOOM, Math.min(MAX_ZOOM, z));
        if (Math.abs(z - 1.0) < 0.02) {
            z = 1.0;
        }
        double k = z / zoom;
        offX = cx - (cx - offX) * k;
        offY = cy - (cy - offY) * k;
        zoom = z;
        if (lastScreen != null) {
            updateCurr(lastScreen);
        }
        if (onZoomChanged != null) {
            onZoomChanged.run();
        }
        repaint();
    }

    public void zoomIn() {
        setZoom(zoom * 1.25, getWidth() / 2.0, getHeight() / 2.0);
    }

    public void zoomOut() {
        setZoom(zoom / 1.25, getWidth() / 2.0, getHeight() / 2.0);
    }

    /** 1:1 zoom with the origin in the top left corner. */
    public void resetView() {
        zoom = 1.0;
        offX = 0;
        offY = 0;
        if (lastScreen != null) {
            updateCurr(lastScreen);
        }
        if (onZoomChanged != null) {
            onZoomChanged.run();
        }
        repaint();
    }

    /** Fits all figures into the window. */
    public void fitToContent() {
        Rectangle2D b = contentBounds();
        if (b == null) {
            resetView();
            return;
        }
        double pad = 30;
        double availW = Math.max(1, getWidth() - 2 * pad);
        double availH = Math.max(1, getHeight() - 2 * pad);
        double z = Math.min(availW / Math.max(1, b.getWidth()), availH / Math.max(1, b.getHeight()));
        zoom = Math.max(MIN_ZOOM, Math.min(MAX_ZOOM, z));
        offX = getWidth() / 2.0 - b.getCenterX() * zoom;
        offY = getHeight() / 2.0 - b.getCenterY() * zoom;
        if (lastScreen != null) {
            updateCurr(lastScreen);
        }
        if (onZoomChanged != null) {
            onZoomChanged.run();
        }
        repaint();
    }

    /** Bounds of all figures in model coordinates (null if there are none). */
    private Rectangle2D contentBounds() {
        return contentBounds(figures);
    }

    /** Bounds of the given figures in model coordinates (null if there are none). */
    private Rectangle2D contentBounds(List<Figures> list) {
        return FigureBounds.of(list);
    }

    /** Font size of a text figure. */
    private static int textSize(Figures f) {
        return f.stroke != null ? f.stroke.Stroke : 12;
    }

    /** Width of a text figure (real if already drawn, otherwise estimated). */
    private static int textWidth(Figures f) {
        int size = textSize(f);
        return (f.dimension != null && f.dimension.width > 0)
                ? f.dimension.width
                : (f.Value != null ? (int) (f.Value.length() * size * 0.6)
                : f.Tag != null ? (int) (f.Tag.length() * size * 0.6) : size);
    }

    // ------------------------------------------------------------------ MOVE / MIRROR

    /** Moves the given figures by (dx, dy) in model coordinates. */
    public void moveFigures(List<Figures> targets, int dx, int dy) {
        if (targets == null || targets.isEmpty() || (dx == 0 && dy == 0)) {
            return;
        }
        Set<Point> done = Collections.newSetFromMap(new IdentityHashMap<>());
        for (Figures f : targets) {
            if (f == null) continue;
            movePoint(f.xy, dx, dy, done);
            movePoint(f.x2y2, dx, dy, done);
            if (f.polygon != null) {
                for (Point p : f.polygon) {
                    movePoint(p, dx, dy, done);
                }
            }
        }
        rebuildMagnetPoints();
        repaint();
    }

    private static void movePoint(Point p, int dx, int dy, Set<Point> done) {
        if (p == null || !done.add(p)) {
            return;
        }
        p.x += dx;
        p.y += dy;
    }

    /**
     * Mirrors the given figures about the center of their common bounds.
     * horizontal = true: left to right (X changes), false: top to bottom (Y changes).
     * Text is not flipped but is moved to the mirrored position.
     */
    public void mirrorFigures(List<Figures> targets, boolean horizontal) {
        if (targets == null || targets.isEmpty()) {
            return;
        }
        Rectangle2D b = contentBounds(targets);
        if (b == null) {
            return;
        }
        // x' = (minX + maxX) - x
        int sumX = (int) Math.round(b.getMinX() + b.getMaxX());
        int sumY = (int) Math.round(b.getMinY() + b.getMaxY());
        Set<Point> done = Collections.newSetFromMap(new IdentityHashMap<>());

        for (Figures f : targets) {
            if (f == null || f.Type == null) continue;
            switch (f.Type) {
                case LINE:
                case LINEX:
                    mirrorPoint(f.xy, horizontal, sumX, sumY, done);
                    mirrorPoint(f.x2y2, horizontal, sumX, sumY, done);
                    break;
                case POLYGON:
                    if (f.polygon != null) {
                        for (Point p : f.polygon) {
                            mirrorPoint(p, horizontal, sumX, sumY, done);
                        }
                    }
                    break;
                case RECT:
                case CIRCLE:
                    if (f.xy != null && f.dimension != null) {
                        if (horizontal) {
                            f.xy.x = sumX - (f.xy.x + f.dimension.width);
                        } else {
                            f.xy.y = sumY - (f.xy.y + f.dimension.height);
                        }
                    }
                    break;
                case TEXT:
                    if (f.xy != null) {
                        if (horizontal) {
                            f.xy.x = sumX - (f.xy.x + textWidth(f));
                        } else {
                            // xy is the baseline, the text occupies [y - size, y]
                            f.xy.y = sumY - f.xy.y + textSize(f);
                        }
                    }
                    break;
                default:
                    break;
            }
        }
        rebuildMagnetPoints();
        repaint();
    }

    private static void mirrorPoint(Point p, boolean horizontal, int sumX, int sumY, Set<Point> done) {
        if (p == null || !done.add(p)) {
            return;
        }
        if (horizontal) {
            p.x = sumX - p.x;
        } else {
            p.y = sumY - p.y;
        }
    }

    /**
     * Actually resizes all figures k times (relative to the center of the bounds):
     * coordinates, sizes, line width, font size. Integer coordinates are rounded.
     * Drawn too large: shrink, e.g. k = 0.5.
     */
    public void scaleFigures(double k) {
        if (figures.isEmpty() || k <= 0) {
            return;
        }
        Rectangle2D b = contentBounds();
        if (b == null) {
            return;
        }
        double cx = b.getCenterX();
        double cy = b.getCenterY();
        Set<Point> done = Collections.newSetFromMap(new IdentityHashMap<>());

        for (Figures f : figures) {
            scalePoint(f.xy, cx, cy, k, done);
            scalePoint(f.x2y2, cx, cy, k, done);
            if (f.polygon != null) {
                for (Point p : f.polygon) {
                    scalePoint(p, cx, cy, k, done);
                }
            }
            if (f.dimension != null && (f.Type == FigureType.RECT || f.Type == FigureType.CIRCLE)) {
                f.dimension.width = scaleSize(f.dimension.width, k);
                f.dimension.height = scaleSize(f.dimension.height, k);
            }
            if (f.stroke != null) {
                f.stroke.Stroke = scaleSize(f.stroke.Stroke, k); // for TEXT this is the font size
            }
        }

        rebuildMagnetPoints();
        fireFiguresChanged();
        repaint();
    }

    private static void scalePoint(Point p, double cx, double cy, double k, Set<Point> done) {
        if (p == null || !done.add(p)) {
            return;
        }
        p.x = (int) Math.round(cx + (p.x - cx) * k);
        p.y = (int) Math.round(cy + (p.y - cy) * k);
    }

    private static int scaleSize(int v, double k) {
        if (v <= 0) {
            return v;
        }
        return Math.max(1, (int) Math.round(v * k));
    }

    /** Rebuilds the list of snap points from the current figures. */
    private void rebuildMagnetPoints() {
        listpoints.clear();
        for (Figures f : figures) {
            if (f.xy != null) listpoints.add(f.xy);
            if (f.x2y2 != null) listpoints.add(f.x2y2);
            if (f.polygon != null) listpoints.addAll(f.polygon);
        }
    }

    private void layoutZoomBar() {
        Dimension d = zoomBar.getPreferredSize();
        zoomBar.setBounds(getWidth() - d.width - 6, 18, d.width, d.height);
    }

    private void bindKey(String key, String name, Runnable r) {
        getInputMap(WHEN_IN_FOCUSED_WINDOW).put(javax.swing.KeyStroke.getKeyStroke(key), name);
        getActionMap().put(name, new javax.swing.AbstractAction() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                r.run();
            }
        });
    }
}