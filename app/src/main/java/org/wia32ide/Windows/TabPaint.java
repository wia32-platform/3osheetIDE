// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.Windows;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.awt.Point;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseMotionAdapter;
import java.util.List;

import javax.swing.AbstractAction;
import javax.swing.JComponent;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPopupMenu;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JViewport;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

import org.wia32ide.App;
import org.wia32ide.Childwindows.MenuMouse;
import org.wia32ide.Childwindows.MouseMenu;
import org.wia32ide.CreateFBD.CreateFBD;
import org.wia32ide.FBD.FBD;
import org.wia32ide.FBD.Gighlighting;
import org.wia32ide.FBD.LD_Graphics_Instruction;
import org.wia32ide.GraphicsLib.Figures;
import org.wia32ide.GraphicsLib.OnlineTransform;
import org.wia32ide.LDscript.LDInstruction;
import org.wia32ide.Project.HmiTransfer;
import org.wia32ide.Project.Task;
import org.wia32ide.TabButtAction.AddBranch;


public class TabPaint extends JPanel {
    
    public MutableInt maxX;
    private Timer repaintTimer;
    public JScrollPane pane;
    int mouseX, mouseY;

    public MenuMouse mousemenu;
   

    // ------------------------------------------------------------------ ZOOM
    public static final double MIN_ZOOM = 0.25;
    public static final double MAX_ZOOM = 4.0;
    private static final double ZOOM_STEP = 1.25;
    /** View scale: screen px = model coordinates * zoom. */
    private double zoom = 1.0;
    /** Size of the drawing in model coordinates (before zoom). */
    private int modelW, modelH;
    /** Smallest canvas (the size the tab was created with); an HMI canvas never gets smaller. */
    private int minModelW, minModelH;
    /** Free space kept right of and below the last figure of an HMI scheme. */
    private static final int SCHEME_MARGIN = 40;
    /** Called after the zoom has changed (updates the zoom bar label). */
    public Runnable onZoomChanged;

    TabPaint tpaint;
    public Task task;
    /** Blocks of the task; the model lives in {@link Task}. */
    private List<FBD> fbds() { return task.fbds(); }

    public TabPaint(Task task,int w, int h) 
    {
        this.setBackground(Color.WHITE);
        tpaint=this;
        repaintTimer = new Timer(1000/30, e -> repaint());
        repaintTimer.start();
        maxX = new MutableInt(0);
       
        
        this.task = task;

        mousemenu = new MenuMouse(task);


       task.refreshFbd();

       
        
        modelW = w;
        modelH = h;
        minModelW = w;
        minModelH = h;
        this.setPreferredSize(new Dimension(w, h));
        this.setLayout(null);
        installZoomControls();

        
        addMouseListener(new MouseAdapter()
        {
            @Override
            public void mousePressed(MouseEvent e)
             {
                handleMousePressed(e);
             }

            @Override
            public void mouseReleased(MouseEvent e) {
                handleMouseReleased(e);
            }
        });

        addMouseMotionListener(new MouseMotionAdapter() {
            @Override
            public void mouseDragged(MouseEvent e) {
                handleMouseDragged(e);
            }

            @Override
            public void mouseMoved(MouseEvent e) {
                handleMouseMoved(e);
            }
        });
        
        
  
    }

    public void ScrollPoint(JScrollPane pane) {
        this.pane = pane;

    }


    public void expandCanvas(int newWidth, int newHeight) {

        modelW = newWidth;
        modelH = newHeight;
        applyPreferredSize();
    }

    /**
     * HMI: sets the canvas size from the measured box of all figures (maximum coordinates), so
     * the whole scheme is reachable with the scroll bars after it was drawn, edited or dragged.
     */
    private void fitSchemeCanvas() {
        if (task == null || task.lists == null) { return; }
        java.awt.geom.Rectangle2D.Double box = org.wia32ide.GraphicsLib.FigureBounds.of(task.lists);
        int w = minModelW;
        int h = minModelH;
        if (box != null) {
            w = Math.max(w, (int) Math.ceil(box.getMaxX()) + SCHEME_MARGIN);
            h = Math.max(h, (int) Math.ceil(box.getMaxY()) + SCHEME_MARGIN);
        }
        if (w != modelW || h != modelH) { expandCanvas(w, h); }
    }

    /** Preferred size = model size * zoom; the scroll pane follows it. */
    private void applyPreferredSize() {
        Dimension d = new Dimension((int) Math.ceil(modelW * zoom), (int) Math.ceil(modelH * zoom));
        if (d.equals(getPreferredSize())) { return; }

        setPreferredSize(d);
        revalidate();
        repaint();

        if (pane != null) {
            pane.getViewport().revalidate();
        }
    }

    // ------------------------------------------------------------------ ZOOM API

    public double getZoom() { return zoom; }

    /** Screen -> model coordinate. */
    private int m(int screen) { return (int) Math.round(screen / zoom); }

    public void zoomIn()  { setZoom(zoom * ZOOM_STEP, null); }

    public void zoomOut() { setZoom(zoom / ZOOM_STEP, null); }

    public void resetZoom() { setZoom(1.0, null); }

    /** Fits the drawing to the width of the visible area. */
    public void fitWidth() {
        if (pane == null || modelW <= 0) { return; }
        int avail = pane.getViewport().getExtentSize().width;
        if (avail <= 0) { return; }
        setZoom((double) avail / modelW, new Point(0, 0));
    }

    /**
     * Sets the scale. The model point under {@code anchor} (viewport
     * coordinates; null = center of the visible area) stays in place.
     */
    public void setZoom(double z, Point anchor) {
        z = Math.max(MIN_ZOOM, Math.min(MAX_ZOOM, z));
        z = Math.round(z * 1000.0) / 1000.0;
        if (z == zoom) { return; }

        JViewport vp = (pane != null) ? pane.getViewport() : null;
        Point pos = (vp != null) ? vp.getViewPosition() : new Point(0, 0);
        Dimension ext = (vp != null) ? vp.getExtentSize() : new Dimension(0, 0);
        int ax = (anchor != null) ? anchor.x : ext.width / 2;
        int ay = (anchor != null) ? anchor.y : ext.height / 2;

        double modelX = (pos.x + ax) / zoom;
        double modelY = (pos.y + ay) / zoom;

        zoom = z;
        applyPreferredSize();

        if (vp != null) {
            final int nx = (int) Math.round(modelX * zoom - ax);
            final int ny = (int) Math.round(modelY * zoom - ay);
            // after the revalidation has resized the view
            SwingUtilities.invokeLater(() -> {
                Dimension view = getPreferredSize();
                Dimension e = vp.getExtentSize();
                int x = Math.max(0, Math.min(nx, view.width - e.width));
                int y = Math.max(0, Math.min(ny, view.height - e.height));
                vp.setViewPosition(new Point(x, y));
            });
        }

        repaint();
        if (onZoomChanged != null) { onZoomChanged.run(); }
    }


    // ------------------------------------------------------------------ SAVE IMAGE

    /**
     * Draws the whole scheme (regardless of zoom and scroll) into an image
     * at 1:1 scale. Selection and highlighting are not included.
     */
    public BufferedImage renderToImage() {
        // State that affects drawing (selection, branching mode)
        FBD savedStart = App.session().selectedFbdStart;
        FBD savedEnd   = App.session().selectedFbdEnd;
        int savedState = App.session().state;
        String savedBlock = mousemenu.selectedBlock;
        App.session().selectedFbdStart = null;
        App.session().selectedFbdEnd = null;
        App.session().state = 0;
        mousemenu.selectedBlock = null;
        try {
            // 1st pass: for LD, paintModel recalculates the scheme size (Xmax/Ymax)
            BufferedImage probe = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB);
            Graphics2D pg = probe.createGraphics();
            try { paintModel(pg); } finally { pg.dispose(); }

            int w = Math.max(1, modelW);
            int h = Math.max(1, modelH);
            BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
            Graphics2D g2 = img.createGraphics();
            try {
                g2.setColor(Color.WHITE);
                g2.fillRect(0, 0, w, h);
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                paintModel(g2);
            } finally {
                g2.dispose();
            }
            return img;
        } finally {
            App.session().selectedFbdStart = savedStart;
            App.session().selectedFbdEnd = savedEnd;
            App.session().state = savedState;
            mousemenu.selectedBlock = savedBlock;
        }
    }

    /** "Save as..." dialog that writes the whole scheme to PNG. */
    public void saveImage() {
        javax.swing.JFileChooser fc = new javax.swing.JFileChooser();
        fc.setDialogTitle("Save image");
        fc.setFileFilter(new javax.swing.filechooser.FileNameExtensionFilter("PNG (*.png)", "png"));
        String base = (task != null && task.Name != null && !task.Name.isBlank())
                ? task.Name.replaceAll("[\\\\/:*?\"<>|]", "_") : "scheme";
        fc.setSelectedFile(new java.io.File(base + ".png"));
        if (fc.showSaveDialog(this) != javax.swing.JFileChooser.APPROVE_OPTION) { return; }

        java.io.File f = fc.getSelectedFile();
        if (!f.getName().toLowerCase().endsWith(".png")) {
            f = new java.io.File(f.getParentFile(), f.getName() + ".png");
        }
        if (f.exists() && JOptionPane.showConfirmDialog(this,
                "File \"" + f.getName() + "\" already exists. Overwrite?",
                "Save image", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) {
            return;
        }
        try {
            BufferedImage img = renderToImage();
            javax.imageio.ImageIO.write(img, "png", f);
            JOptionPane.showMessageDialog(this,
                    "Saved: " + f.getAbsolutePath() + "\n" + img.getWidth() + " × " + img.getHeight() + " px",
                    "Save image", JOptionPane.INFORMATION_MESSAGE);
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Failed to save: " + ex.getMessage(),
                    "Save image", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void installZoomControls() {
        // Ctrl + mouse wheel: zoom around the cursor; plain wheel scrolls as before
        addMouseWheelListener(e -> {
            if (e.isControlDown()) {
                double f = Math.pow(1.1, -e.getPreciseWheelRotation());
                Point a = (pane != null)
                        ? SwingUtilities.convertPoint(this, e.getPoint(), pane.getViewport())
                        : null;
                setZoom(zoom * f, a);
                e.consume();
            } else if (pane != null) {
                pane.dispatchEvent(SwingUtilities.convertMouseEvent(this, e, pane));
            }
        });

        // Delete: removes the selected HMI block (disabled, so the key is not consumed, otherwise)
        getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(KeyEvent.VK_DELETE, 0), "deleteHmiBlock");
        getActionMap().put("deleteHmiBlock", new AbstractAction() {
            @Override
            public boolean isEnabled() { return task != null && "SCH".equals(task.Type) && mousemenu.selectedBlock != null; }

            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) { mousemenu.deleteSelectedBlock(); }
        });

        bindKey(KeyEvent.VK_EQUALS,   InputEvent.CTRL_DOWN_MASK, "zoomIn1",  this::zoomIn);
        bindKey(KeyEvent.VK_EQUALS,   InputEvent.CTRL_DOWN_MASK | InputEvent.SHIFT_DOWN_MASK, "zoomIn2", this::zoomIn);
        bindKey(KeyEvent.VK_ADD,      InputEvent.CTRL_DOWN_MASK, "zoomIn3",  this::zoomIn);
        bindKey(KeyEvent.VK_MINUS,    InputEvent.CTRL_DOWN_MASK, "zoomOut1", this::zoomOut);
        bindKey(KeyEvent.VK_SUBTRACT, InputEvent.CTRL_DOWN_MASK, "zoomOut2", this::zoomOut);
        bindKey(KeyEvent.VK_0,        InputEvent.CTRL_DOWN_MASK, "zoomReset1", this::resetZoom);
        bindKey(KeyEvent.VK_NUMPAD0,  InputEvent.CTRL_DOWN_MASK, "zoomReset2", this::resetZoom);
    }

    private void bindKey(int key, int modifiers, String name, Runnable action) {
        getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(key, modifiers), name);
        getActionMap().put(name, new AbstractAction() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) { action.run(); }
        });
    }

    @Override
    protected void paintComponent(Graphics g)
    {
        super.paintComponent(g);

        Graphics2D g2 = (Graphics2D) g.create();
        try {
            g2.scale(zoom, zoom);
            paintModel(g2);
        } finally {
            g2.dispose();
        }
    }

    /** Draws the task in model coordinates (the scale is already applied). */
    private void paintModel(Graphics graphics) 
    {
        if(fbds()==null){return;}

        if (task.getProgramError() != null && "LD".equals(task.Type)) {
            // the program text is wrong: show where, the text itself is kept
            graphics.setColor(Color.RED);
            String msg = "Program error: " + task.getProgramError();
            int y = 24;
            for (int from = 0; from < msg.length(); from += 120) {
                graphics.drawString(msg.substring(from, Math.min(msg.length(), from + 120)), 12, y);
                y += 16;
            }
            return;
        }

        if(task.Type.equals("LD"))
        {

                        LD_Graphics_Instruction ldg = new LD_Graphics_Instruction(graphics,tpaint);

                        if(App.session().IsOnline)
                        {
                               DebugMode();
                       }
                    

                        for (FBD item : fbds()) 
                        {
                      
                            if(item.instruction.operands==null||item.instruction.operands.size()<1)
                            {
                                
                                

                                if(item.instruction.type == LDInstruction.LDTypes.SRG)
                                {   ldg.SRG(item);                   continue;     }

                                else if(item.instruction.type == LDInstruction.LDTypes.ENRG)
                                {  ldg.ERG(item);                    continue;     }

                                else if(item.instruction.type == LDInstruction.LDTypes.BST)
                                {
                                    ldg.FBD_isNULL(item);
                                    ldg.BST(item);
                                }
                                else if(item.instruction.type == LDInstruction.LDTypes.NXB)
                                {       
                                    ldg.FBD_isNULL(item);                                     
                                    ldg.NXB(item);                                                  
                                }
                                else if(item.instruction.type == LDInstruction.LDTypes.BND)
                                {                                          
                                        ldg.BND(item); 
                                                                                  
                                }
                                else if(item.instruction.type == LDInstruction.LDTypes.NOP)
                                {         
                                    
                                        ldg.FBD(item);
                                                                                                                    
                                }

                                
                            }

                            else if(item.instruction.type == LDInstruction.LDTypes.INF)
                            {   ldg.INF(item);    continue;     }

                            else{

                                if(item.instruction.name.equals("MSG") && App.session().viewState<1){continue;} 

                                    Gighlighting.Linex(item.x,item.x + item.getWidth(), item.y,graphics);
                                     
                                    ldg.FBD(item);
                    
                            }

                                if(App.session().selectedFbdStart!=null)
                                {
                                     
                                    Gighlighting.SelectFBD(graphics);
                                }
                                if(App.session().state==1){Gighlighting.PlaceBranch(mouseX,graphics);}

                        }

  

                        ldg.Vertical();

                        expandCanvas(ldg.Xmax+70,ldg.Ymax+40);





        }
        else if(task.Type.equals("SCH"))
        {

                    if (task.lists != null)
                    {
                        for (Figures item : task.lists) 
                        {
                           item.Draw(graphics,0,0);

                        }
                    }

                    drawSelectedBlock(graphics);
                    fitSchemeCanvas();

        }


    }

    
    
    
    
    
    
    
    
    
    
    


    /** Frame around the selected HMI block (model coordinates). */
    private void drawSelectedBlock(Graphics graphics)
    {
        if (mousemenu.selectedBlock == null) { return; }
        Rectangle r = HmiTransfer.blockBounds(task, mousemenu.selectedBlock);
        if (r.isEmpty()) { mousemenu.selectedBlock = null; return; }   // the block is gone
        Gighlighting.SelectHmiBlock(graphics, r, zoom);
    }




    /** HMI: opens the scheme in the drawing editor to add pipes, connections, labels, etc. */




    /** The LD element under the point, or null. */
    private FBD fbdAt(int x, int y)
    {
        List<FBD> list = fbds();
        if (list == null) { return null; }
        for (FBD item : list)
        {
            if (x >= item.x && x <= (item.x + item.getWidth()) && y >= item.y && y <= (item.y + item.getHeight())) { return item; }
        }
        return null;
    }

    private void handleMousePressed(MouseEvent e) 
    {
        mouseX = m(e.getX());
        mouseY = m(e.getY());

       
        switch(e.getButton()) {


        case MouseEvent.BUTTON1:    
                                if("SCH".equals(task.Type))
                                {
                                    mousemenu.dragBlock = HmiTransfer.blockAt(task, mouseX, mouseY);
                                    mousemenu.selectedBlock = mousemenu.dragBlock;
                                    requestFocusInWindow();
                                    mousemenu.dragX = mouseX;
                                    mousemenu.dragY = mouseY;
                                    return;
                                }
                                if(fbds()==null){break;}
                                for (FBD item : fbds()) 
                                {
                                    
                                    if(mouseX>=item.x && mouseX<=(item.x+item.getWidth()))
                                    {

                                            if(mouseY>=item.y && mouseY<=(item.y+item.getHeight()))
                                            {

                                               



                                                    if(App.session().state==0)
                                                    {App.session().selectedFbdStart = item; return;}

                                                    else if(App.session().state==1)
                                                    {
                                                        if(App.session().selectedFbdStart==null){App.session().selectedFbdStart=item;return;}
                                                        else{App.session().selectedFbdEnd=item;
                                                            
                                                             new AddBranch();
                                                            
                                                            return;}
                                                    }
                                                   
                                                
                                            }

                                    }

                                   
                                }

                                App.session().selectedFbdStart = null;
                                App.session().selectedFbdEnd = null;
                                App.session().state=0;

                                return;
            case MouseEvent.BUTTON3:  
            if ("SCH".equals(task.Type)) { mousemenu.showHmiMenu(e,mouseX,mouseY); break; }
            FBD hitFbd = fbdAt(mouseX, mouseY);
            if(hitFbd!=null){App.session().selectedFbdStart = hitFbd;}
            int wnx=mouseX;
            int wny=mouseY;
            if(App.session().selectedFbdStart!=null){wnx = App.session().selectedFbdStart.x; wny = App.session().selectedFbdStart.y+App.session().selectedFbdStart.getHeight();}
            new MouseMenu().show(e.getComponent(),(int)Math.round(wnx*zoom),(int)Math.round(wny*zoom)); 
            
            break;




    }

        
        
        
    }



    private void handleMouseReleased(MouseEvent e) {
        mouseX = m(e.getX());
        mouseY = m(e.getY());
        mousemenu.dragBlock = null;

    }

    private void handleMouseDragged(MouseEvent e) {
        mouseX = m(e.getX());
        mouseY = m(e.getY());
        if (mousemenu.dragBlock != null)
        {
            HmiTransfer.moveBlock(task, mousemenu.dragBlock, mouseX - mousemenu.dragX, mouseY - mousemenu.dragY);
            mousemenu.dragX = mouseX;
            mousemenu.dragY = mouseY;
        }

    }

    private void handleMouseMoved(MouseEvent e) {
        mouseX = m(e.getX());
        mouseY = m(e.getY());
        if ("SCH".equals(task.Type))
        {
            setCursor(HmiTransfer.blockAt(task, mouseX, mouseY) != null
                    ? java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.MOVE_CURSOR)
                    : java.awt.Cursor.getDefaultCursor());
        }

    }
    
    
    
    
    
    
    
    
    
    
    public class MutableInt {
        public int maxX;
        
        public MutableInt(int value) {
            this.maxX = value;
        }
    }


    public int getFBDindex(FBD fbd_)
    {
        

        return fbds().indexOf(fbd_);
    }



    public void DebugMode()
    {
         if(App.session().symbols().isEmpty()){return;}
         // in program order, so that the parameters of a function are bound to their buffers
         OnlineTransform.onlineAll(fbds());

    }
    
    
    
    
  
    
    
    
    
}