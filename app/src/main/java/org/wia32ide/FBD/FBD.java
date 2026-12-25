// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.FBD;

import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Point;
import java.awt.font.FontRenderContext;
import java.awt.geom.AffineTransform;
import java.util.ArrayList;
import java.util.List;

import org.wia32ide.App;
import org.wia32ide.GraphicsLib.FigureType;
import org.wia32ide.GraphicsLib.Figures;
import org.wia32ide.GraphicsLib.FillParam;
import org.wia32ide.GraphicsLib.StrokeParam;
import org.wia32ide.LDscript.LDInstruction;
import org.wia32ide.System.StartOpenSystem.LD_Unit;



public class FBD {


    public String Name;
    public LD_Unit ld_unit;
    public LDInstruction instruction;

    public  int x,y;
    private int Width;
    private int Height;

    public String[] namevars;

    public List<Figures> lists;
    public int ServiceData;

    public FBD(LDInstruction instr){    this.instruction = instr;   }


    public void listsCopy(LD_Unit units)
    {
                this.lists = new ArrayList<>();
                this.ld_unit = units;
   
                for (Figures item : ld_unit.lists) 
                {
                    
                         Figures f = new Figures();
                         f.Type=item.Type;
                         f.gc=item.gc;
                         f.Tag=item.Tag;
                         f.Value=item.Value;
                         f.Style=item.Style;
                         f.Group=item.Group;
                         if(item.xy!=null)
                         {
                            f.xy=new Point(item.xy.x,item.xy.y);
                         }
                         if(item.polygon!=null)
                         {
                            f.polygon = new ArrayList<>();
                            for (Point pt : item.polygon)
                            {
                                f.polygon.add(new Point(pt.x,pt.y));
                            }
                         }
                         if(item.x2y2!=null)
                         {
                           f.x2y2=new Point(item.x2y2.x,item.x2y2.y);
                         }
                         if(item.dimension!=null)
                         {
                            f.dimension = new Dimension(item.dimension.width,item.dimension.height);
                         }
                         if(item.stroke!=null)
                         {
                            f.stroke = new StrokeParam(item.stroke.Stroke);
                         }
                          if(item.fill!=null)
                         {
                            f.fill = new FillParam(item.fill.Fill);
                         }
                         f.color = item.color;
                         f.Value=item.Value;

                         
                         f.X=item.X;
                         f.Y=item.Y;
                            
                         lists.add(f);   
                }

    }

    public void Draw(Graphics gc,int x,int y)
    {
                     if(ld_unit==null){return;}
                     if(ld_unit.lists==null){return;}

                     // operands changed (new variable name) -> refit the block before anything is drawn
                     String key = operandKey();
                     if (!key.equals(widthKey)) { widthKey = key; updateWidth(); }


                     List<Figures> items = lists;


                      for(int i=0; i<items.size();i++)
                      {
                               Figures fg = items.get(i);

                        
                               
                               if(fg.Type.equals(FigureType.TEXT))
                               {

                                                                if(fg.Value!=null)
                                                                    {       
                                                                            
                                                                            fg.sm = App.GetSymbol(fg.Value);
                                                                    }
                                                                        

                               }
                               else if(fg.Type.equals(FigureType.LINEX))
                               {
                                    fg.x2y2.x = fg.xy.x+Width;
                               }
                               
                            int w =   fg.Draw(gc,x,y);

                            if( w>Width)
                            {
                                Width = w+10;


                            }

                      }

                

    }


    public int getWidth()
    {
        if(namevars==null || namevars.length==0){return Width;}
        int nmax=0;
        for(int i=0; i<namevars.length;i++)
        if(namevars[i].length()>nmax){nmax=namevars[i].length();}

        if((nmax*10)>Width){Width=(nmax*10);}
        return Width;
    }

    public void setWidth(int w)
    {
         Width = w;
    }
    


    public int getHeight()
    {
        return Height;
    }

    public void setHeight(int h)
    {
         Height = h;
    }

    /** Width of the block as the template defines it; the block never gets narrower than this. */
    private int baseWidth = 0;
    /** Operands the current Width was computed for (recomputed in Draw only when they change). */
    private String widthKey = null;
    /** Free space kept between the longest text and the right edge of the block. */
    private static final int TEXT_PADDING = 8;

    /**
     * Fits the block to the texts it really shows. The width is the template width, or - when a variable
     * name is longer - the right edge of the longest text (x of the text + its width + padding).
     * Both the text of the template ("argument0" resolved with the block's operands) and the text already
     * stored in the figure (Tag / Value) are measured, so neither a long variable name in a Tag nor one in
     * a Value is missed. Every "box" rectangle is then stretched to the new width.
     */
    public void updateWidth()
    {
        if (lists == null) { return; }
        if (baseWidth == 0) { baseWidth = Width; }

        FontRenderContext frc = new FontRenderContext(new AffineTransform(), true, true);
        List<String> ops = (instruction != null) ? instruction.operands : null;
        int need = baseWidth;

        for (int i = 0; i < lists.size(); i++)
        {
            Figures f = lists.get(i);
            if (f.Type != FigureType.TEXT || f.stroke == null || f.xy == null) { continue; }

            Figures tpl = (ld_unit != null && ld_unit.lists != null && i < ld_unit.lists.size())
                        ? ld_unit.lists.get(i) : null;
            String[] candidates =
            {
                f.Tag,
                f.Value,
                (tpl != null) ? org.wia32ide.GraphicsLib.OnlineTransform.resolve(tpl.Tag,   ops, true)  : null,
                (tpl != null) ? org.wia32ide.GraphicsLib.OnlineTransform.resolve(tpl.Value, ops, false) : null
            };

            Font font = new Font("Arial", Font.PLAIN, f.stroke.Stroke);
            for (String text : candidates)
            {
                if (text == null || text.isEmpty()) { continue; }
                int sz = (int) Math.ceil(font.getStringBounds(text, frc).getWidth());
                need = Math.max(need, f.xy.x + sz + TEXT_PADDING);
            }
        }
        setWidth(need);

        for (Figures figures : lists)
        {
            if (figures.Type == FigureType.RECT && figures.Style != null && figures.Style.contains("box"))
            {
                figures.dimension = new Dimension(Width + 3, (int) figures.dimension.getHeight());
            }
        }
    }

    private String operandKey()
    {
        return (instruction == null || instruction.operands == null)
             ? "" : String.join("\u0001", instruction.operands);
    }

}