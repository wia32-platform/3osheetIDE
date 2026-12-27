// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.FBD;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;

import org.wia32ide.App;
import org.wia32ide.GraphicsLib.FigureType;
import org.wia32ide.GraphicsLib.Figures;
import org.wia32ide.GraphicsLib.StrokeParam;

public class Gighlighting {


    public static void Linex(int x, int x2, int y,Graphics graphics)
    {
        new Figures(null,FigureType.LINE,new Point(x,y+40),new Point(x2,y+40),"#a0a0a0",null,new StrokeParam(1)).Draw(graphics, 0, 0);

    }
    public static void VerticalScheme(int Xmax, int Ymax, Graphics graphics)
    {

              new Figures(null,FigureType.LINE,new Point(39,0),new Point(39,Ymax+30),"#a0a0a0",null,new StrokeParam(2)).Draw(graphics, 0, 0);
              new Figures(null,FigureType.LINE,new Point(Xmax,0),new Point(Xmax,Ymax+30),"#a0a0a0",null,new StrokeParam(2)).Draw(graphics, 0, 0);
              new Figures(null,FigureType.LINE,new Point(37,Ymax+30),new Point(41,Ymax+30),"#a0a0a0",null,new StrokeParam(3)).Draw(graphics, 0, 0);
              new Figures(null,FigureType.LINE,new Point(Xmax-2,Ymax+30),new Point(Xmax+2,Ymax+30),"#a0a0a0",null,new StrokeParam(3)).Draw(graphics, 0, 0);



    }
     public static void SelectFBD(Graphics graphics)
    {
      new Figures(null,FigureType.RECT, new Point(App.session().selectedFbdStart.x,App.session().selectedFbdStart.y), new Dimension(App.session().selectedFbdStart.getWidth(),App.session().selectedFbdStart.getHeight()),"#ff0000",null,new StrokeParam(2),null).Draw(graphics, 0, 0);    
    }

    /**
     * HMI: dashed frame around the selected block.
     *
     * @param graphics graphics with the view scale already applied (model coordinates)
     * @param bounds   bounding box of the block in model coordinates
     * @param zoom     current view scale; the line width and the dashes are divided by it,
     *                 so the frame stays thin (about 1 screen pixel) at any zoom
     */
    public static void SelectHmiBlock(Graphics graphics, Rectangle bounds, double zoom)
    {
        if (bounds == null || bounds.isEmpty()) { return; }
        Graphics2D g2 = (Graphics2D) graphics.create();
        try {
            g2.setColor(new Color(0, 76, 255));
            g2.setStroke(new BasicStroke(
                    (float) (1.0 / zoom),
                    BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER,
                    10f,
                    new float[] { (float) (5.0 / zoom), (float) (3.0 / zoom) },
                    0f));
            g2.drawRect(bounds.x - 3, bounds.y - 3, bounds.width + 6, bounds.height + 6);
        } finally {
            g2.dispose();
        }
    }

    public static void DrawBND(Graphics graphics,int lstit,int itm_y, int itexXplusWidth,int lastfbd_getWidth,int lastfbd_x,int lastfbd_y)
    {
                                          new Figures(null,FigureType.LINE,new Point(lstit,itm_y+40),new Point(itexXplusWidth,itm_y+40),"#a0a0a0",null,new StrokeParam(1)).Draw(graphics, 0, 0);
                                          new Figures(null,FigureType.LINE,new Point(itexXplusWidth,itm_y+40),new Point(itexXplusWidth,lastfbd_y+40),"#a0a0a0",null,new StrokeParam(1)).Draw(graphics, 0, 0);
                                          new Figures(null,FigureType.LINE,new Point(lastfbd_x+lastfbd_getWidth,lastfbd_y+40),new Point(itexXplusWidth,lastfbd_y+40),"#a0a0a0",null,new StrokeParam(1)).Draw(graphics, 0, 0); 
                                          
    }

    public static void DrawEnd(Graphics graphics,int Xmax,int itm_x,int itm_y,int itm_LastItem_x, int itm_fbd_x,int itm_Lastitem_getWidth,int itm_LastItem_y,int data)
    {
                  new Figures(null,FigureType.TEXT,new Point(itm_fbd_x,itm_y+44),"#920088","<END RUNG "+data+">",new StrokeParam(11)).Draw(graphics, 0, 0);
                  new Figures(null,FigureType.LINE,new Point(itm_LastItem_x+itm_Lastitem_getWidth,itm_LastItem_y+40),new Point(Xmax,itm_LastItem_y+40),"#a0a0a0",null,new StrokeParam(1)).Draw(graphics, 0, 0);   
    }
    public static void DrawNXB(Graphics graphics,int itm_x,int itm_y,int bst_fbd_y,int item_getWidth)
    {
                  
                          new Figures(null,FigureType.LINE,new Point(itm_x,itm_y+40),new Point(itm_x,bst_fbd_y+40),"#a0a0a0",null,new StrokeParam(1)).Draw(graphics, 0, 0);
                          new Figures(null,FigureType.LINE,new Point(itm_x,itm_y+40),new Point(itm_x+item_getWidth,itm_y+40),"#a0a0a0",null,new StrokeParam(1)).Draw(graphics, 0, 0);

    }
    
    public static void rungcountdraw(Graphics graphics,int rngcount, int item_y)
    {



                    String rngtxt="00000000"+rngcount;

                    rngtxt = rngtxt.substring(rngtxt.length() - 5);

                    new Figures(null,FigureType.TEXT,new Point(0,item_y+15),"#ff0000",rngtxt,new StrokeParam(11)).Draw(graphics, 0, 0);

    }



    public static void PlaceBranch(int mouseX,Graphics graphics)
    {

        if(App.session().selectedFbdStart!=null)
        {

          new Figures(null,FigureType.LINE,new Point(App.session().selectedFbdStart.x,App.session().selectedFbdStart.y+40),new Point(App.session().selectedFbdStart.x,App.session().selectedFbdStart.y+120),"#0026ff",null,new StrokeParam(3)).Draw(graphics, 0, 0);
          new Figures(null,FigureType.LINE,new Point(App.session().selectedFbdStart.x+3,App.session().selectedFbdStart.y+120),new Point(mouseX-3,App.session().selectedFbdStart.y+120),"#004cff",null,new StrokeParam(10)).Draw(graphics, 0, 0);
          new Figures(null,FigureType.LINE,new Point(mouseX,App.session().selectedFbdStart.y+40),new Point(mouseX,App.session().selectedFbdStart.y+120),"#004cff",null,new StrokeParam(3)).Draw(graphics, 0, 0);

          boolean drw=true;
          int xlc = App.session().selectedFbdStart.x+2;
          while(drw)
          {
            new Figures(null,FigureType.LINE,new Point(xlc,App.session().selectedFbdStart.y+124),new Point(xlc+5,App.session().selectedFbdStart.y+117),"#f3ff50",null,new StrokeParam(2)).Draw(graphics, 0, 0);
            xlc+=6;
            if(xlc>mouseX-7){drw=false;}
          }
          new Figures(null,FigureType.LINE,new Point(mouseX,App.session().selectedFbdStart.y+40),new Point(mouseX,App.session().selectedFbdStart.y+120),"#004cff",null,new StrokeParam(3)).Draw(graphics, 0, 0);
                                               

        }
    }
    
}


