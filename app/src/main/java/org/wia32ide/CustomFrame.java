// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide; 
import java.awt.Graphics;
import java.awt.Point;

import javax.swing.JFrame;

import org.wia32ide.GraphicsLib.FigureType;
import org.wia32ide.GraphicsLib.Figures;
import org.wia32ide.GraphicsLib.FillParam;
import org.wia32ide.GraphicsLib.StrokeParam;

//wia32ide
import java.awt.Dimension;

public class CustomFrame  extends JFrame {
    
    public CustomFrame(String title) {
        super(title);
    }
    
    @Override
    public void paint(Graphics g)
    {
        super.paint(g); 

        if(App.session().project!=null){return;}

         new Figures(null,FigureType.TEXT, new Point(300,500),"#7092be","3o",new StrokeParam(144)).Draw(g, 0, 0);
         new Figures(null,FigureType.RECT, new Point(300,510), new Dimension(800,30),"#7092be",null,null,new FillParam(1)).Draw(g, 0, 0);
         new Figures(null,FigureType.RECT, new Point(950,370), new Dimension(280,170),"#7092be",null,null,new FillParam(1)).Draw(g, 0, 0);
         new Figures(null,FigureType.TEXT, new Point(570,500),"#7092be","sheet",new StrokeParam(144)).Draw(g, 0, 0);
         new Figures(null,FigureType.TEXT, new Point(970,500),"#ffffff","IDE",new StrokeParam(144)).Draw(g, 0, 0);
         new Figures(null,FigureType.RECT, new Point(465,390), new Dimension(100,110),"#7092be",null,new StrokeParam(5),new FillParam(1)).Draw(g, 0, 0);
         new Figures(null,FigureType.LINE, new Point(480,435), new Point(550,435),"#eeeeee",null,new StrokeParam(8)).Draw(g, 0, 0);
         new Figures(null,FigureType.LINE, new Point(480,460), new Point(550,460),"#eeeeee",null,new StrokeParam(8)).Draw(g, 0, 0);
         new Figures(null,FigureType.LINE, new Point(480,485), new Point(550,485),"#eeeeee",null,new StrokeParam(8)).Draw(g, 0, 0); 
         new Figures(null,FigureType.TEXT, new Point(485,415),"#ffffff","Зошит",new StrokeParam(16)).Draw(g, 0, 0);
     
    }
}