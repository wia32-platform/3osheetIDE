// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.GUI;
import java.awt.Point;
import java.util.ArrayList;
import java.util.List;
import java.awt.Dimension;

import org.wia32ide.GraphicsLib.FigureType;
import org.wia32ide.GraphicsLib.Figures;
import org.wia32ide.GraphicsLib.FillParam;
import org.wia32ide.GraphicsLib.StrokeParam;



public class IconFactory {
    public static List<Figures> getIcon(GraphicGUIType type) {
        return getIcon(type, true);
    }

    /** Undo / redo: arrow in a plate. {@code enabled=false} gives the grey look of an unavailable button. */
    private static List<Figures> historyIcon(boolean back, boolean enabled) {
        List<Figures> f = new ArrayList<>();
        String plate = enabled ? "#d6e2f3" : "#8b8b8b";
        String arrow = enabled ? "#1f4e9c" : "#5c5c5c";
        // straight arrow turned 45 degrees down: undo points down-left, redo is its mirror image
        int[][] shaft = { {22,8}, {13,17} };
        int[][] head  = { {7,23}, {17,20}, {10,13} };
        f.add(new Figures(null,FigureType.RECT, new Point(1,1), new Dimension(30,30),plate,null,new StrokeParam(6),new FillParam(1)));
        f.add(new Figures(null,FigureType.LINE,new Point(mx(shaft[0][0],back),shaft[0][1]),
                new Point(mx(shaft[1][0],back),shaft[1][1]),arrow,null,new StrokeParam(4)));
        List<Point> tri = new ArrayList<>();
        for (int[] h : head) { tri.add(new Point(mx(h[0],back),h[1])); }
        f.add(new Figures(null,FigureType.POLYGON,tri,arrow,null,new StrokeParam(1),new FillParam(1)));
        return f;
    }

    private static int mx(int x, boolean back) { return back ? x : 30 - x; }

    public static List<Figures> getIcon(GraphicGUIType type, boolean enabled) {
        List<Figures> figures = new ArrayList<>();
        List<Point> arr,arr2;
        java.util.List<Point> iconPts;
        switch(type) 
        {
            case VARS:
            figures.add(new Figures(null,FigureType.RECT, new Point(1,1), new Dimension(28,28),"#aaaaaa",null,new StrokeParam(6),null));
            figures.add(new Figures(null,FigureType.TEXT,new Point(5,17),"#000000","( x )",new StrokeParam(11)));
            break;
            case ADDRMAP:
            figures.add(new Figures(null,FigureType.RECT, new Point(1,1), new Dimension(28,28),"#aaaaaa",null,new StrokeParam(6),null));
            figures.add(new Figures(null,FigureType.TEXT,new Point(5,18),"#000000","0x..",new StrokeParam(11)));
            break;
            case OPEN:


             arr=new ArrayList<>();
             arr.add(new Point(5,8));
             arr.add(new Point(15,8));
             arr.add(new Point(16,5));
             arr.add(new Point(25,5));
             arr.add(new Point(23,23));
             arr.add(new Point(3,23));

             
             figures.add( new Figures(null,FigureType.POLYGON,arr,"#ffffff",null,new StrokeParam(4),new FillParam(1)));
            


             arr2=new ArrayList<>();
             arr2.add(new Point(6,11));
             arr2.add(new Point(15,11));
             arr2.add(new Point(18,6));
             arr2.add(new Point(28,6));
             arr2.add(new Point(23,23));
             arr2.add(new Point(3,23));

             figures.add( new Figures(null,FigureType.POLYGON,arr2,"#808080",null,new StrokeParam(1),new FillParam(1)));

            break;
            case SAVE:

             arr=new ArrayList<>();
             arr.add(new Point(5,8));
             arr.add(new Point(15,8));
             arr.add(new Point(16,5));
             arr.add(new Point(25,5));
             arr.add(new Point(23,23));
             arr.add(new Point(3,23));

             
             figures.add( new Figures(null,FigureType.POLYGON,arr,"#000000",null,new StrokeParam(4),new FillParam(1)));
             figures.add( new Figures(null,FigureType.POLYGON,arr,"#aaaaaa",null,new StrokeParam(1),new FillParam(1)));


             arr2=new ArrayList<>();
             arr2.add(new Point(14,22));
             arr2.add(new Point(9,17));
             arr2.add(new Point(12,17));
             arr2.add(new Point(12,11));
             arr2.add(new Point(16,11));
             arr2.add(new Point(16,17)); 
             arr2.add(new Point(19,17));  

             figures.add( new Figures(null,FigureType.POLYGON,arr2,"#808080",null,new StrokeParam(1),new FillParam(1)));
             break;

            case NEWPROECT:

             arr=new ArrayList<>();
             arr.add(new Point(5,8));
             arr.add(new Point(15,8));
             arr.add(new Point(16,5));
             arr.add(new Point(25,5));
             arr.add(new Point(23,23));
             arr.add(new Point(3,23));

             figures.add( new Figures(null,FigureType.POLYGON,arr,"#000000",null,new StrokeParam(4),new FillParam(1)));
             figures.add( new Figures(null,FigureType.POLYGON,arr,"#aaaaaa",null,new StrokeParam(1),new FillParam(1)));
             figures.add(new Figures(null,FigureType.TEXT,new Point(7,20),"#ffffff","+",new StrokeParam(9)));

            break;

            case BACKACT:
            return historyIcon(true, enabled);

            case FORWACT:
            return historyIcon(false, enabled);


            case BUILD:

    figures.add(new Figures(null, FigureType.LINE, new Point(9, 2), new Point(9, 6), "#d0d0d0", null, new StrokeParam(2)));
    figures.add(new Figures(null, FigureType.LINE, new Point(14, 2), new Point(14, 6), "#d0d0d0", null, new StrokeParam(2)));
    figures.add(new Figures(null, FigureType.LINE, new Point(19, 2), new Point(19, 6), "#d0d0d0", null, new StrokeParam(2)));

    figures.add(new Figures(null, FigureType.LINE, new Point(9, 22), new Point(9, 26), "#d0d0d0", null, new StrokeParam(2)));
    figures.add(new Figures(null, FigureType.LINE, new Point(14, 22), new Point(14, 26), "#d0d0d0", null, new StrokeParam(2)));
    figures.add(new Figures(null, FigureType.LINE, new Point(19, 22), new Point(19, 26), "#d0d0d0", null, new StrokeParam(2)));

    figures.add(new Figures(null, FigureType.LINE, new Point(2, 9), new Point(6, 9), "#d0d0d0", null, new StrokeParam(2)));
    figures.add(new Figures(null, FigureType.LINE, new Point(2, 14), new Point(6, 14), "#d0d0d0", null, new StrokeParam(2)));
    figures.add(new Figures(null, FigureType.LINE, new Point(2, 19), new Point(6, 19), "#d0d0d0", null, new StrokeParam(2)));

    figures.add(new Figures(null, FigureType.LINE, new Point(22, 9), new Point(26, 9), "#d0d0d0", null, new StrokeParam(2)));
    figures.add(new Figures(null, FigureType.LINE, new Point(22, 14), new Point(26, 14), "#d0d0d0", null, new StrokeParam(2)));
    figures.add(new Figures(null, FigureType.LINE, new Point(22, 19), new Point(26, 19), "#d0d0d0", null, new StrokeParam(2)));

    // Black chip package (16x16, centered)
    figures.add(new Figures(null, FigureType.RECT, new Point(6, 6), new Dimension(16, 16), "#1e1e1e", null, new StrokeParam(1), new FillParam(1)));

    // Inner die and the first pin (key) mark
    figures.add(new Figures(null, FigureType.RECT, new Point(11, 11), new Dimension(6, 6), "#64996f", null, new StrokeParam(1), new FillParam(1)));
    figures.add(new Figures(null, FigureType.CIRCLE, new Point(8, 8), new Dimension(2, 2), "#aaaaaa", null, new StrokeParam(1), new FillParam(1)));
    break;

            case PROJTREE:
             // a window with the tree pane on the left: frame, filled left pane, tree branches in it
             figures.add(new Figures(null,FigureType.RECT, new Point(2,4), new Dimension(25,21),"#d0d0d0",null,new StrokeParam(2),null));
             figures.add(new Figures(null,FigureType.RECT, new Point(3,5), new Dimension(9,19),"#64996f",null,new StrokeParam(1),new FillParam(1)));
             figures.add(new Figures(null,FigureType.LINE,new Point(5,9),new Point(10,9),"#ffffff",null,new StrokeParam(2)));
             figures.add(new Figures(null,FigureType.LINE,new Point(6,9),new Point(6,19),"#ffffff",null,new StrokeParam(1)));
             figures.add(new Figures(null,FigureType.LINE,new Point(6,14),new Point(10,14),"#ffffff",null,new StrokeParam(2)));
             figures.add(new Figures(null,FigureType.LINE,new Point(6,19),new Point(10,19),"#ffffff",null,new StrokeParam(2)));
            break;

            case SETPROG:
            
             arr=new ArrayList<>();
             arr.add(new Point(8,2));
             arr.add(new Point(22,12));
             arr.add(new Point(8,22));

             figures.add( new Figures(null,FigureType.POLYGON,arr,"#aaaaaa",null,new StrokeParam(4),new FillParam(1)));
             arr2=new ArrayList<>();
             arr2.add(new Point(10,5));
             arr2.add(new Point(24,15));
             arr2.add(new Point(10,25));

             figures.add( new Figures(null,FigureType.POLYGON,arr2,"#64996f",null,new StrokeParam(4),new FillParam(1)));

            break;






            case INFO:
            figures.add(new Figures(null,FigureType.CIRCLE, new Point(6,5), new Dimension(18,18),"#7272a8",null,new StrokeParam(6),new FillParam(0)));
            figures.add(new Figures(null,FigureType.TEXT,new Point(10,20),"#ffffff","?",new StrokeParam(16)));

            break;
            

            case PORTPROGRAM:
             arr2=new ArrayList<>();

             arr2.add(new Point(3,12));
             arr2.add(new Point(21,12));
             arr2.add(new Point(12,20));


           
             figures.add( new Figures(null,FigureType.POLYGON,arr2,"#64996f",null,new StrokeParam(4),new FillParam(1)));
             figures.add(new Figures(null,FigureType.RECT, new Point(9,5), new Dimension(7,10),"#7070ca",null,new StrokeParam(2),new FillParam(1)));

            break;


            case PORTPROGRAMFILE:
             arr2=new ArrayList<>();
             arr2.add(new Point(3,13));
             arr2.add(new Point(21,13));
             arr2.add(new Point(12,21));
             figures.add( new Figures(null,FigureType.POLYGON,arr2,"#64996f",null,new StrokeParam(4),new FillParam(1)));
             figures.add(new Figures(null,FigureType.RECT, new Point(9,6), new Dimension(7,9),"#7070ca",null,new StrokeParam(2),new FillParam(1)));
             figures.add(new Figures(null,FigureType.RECT, new Point(3,2), new Dimension(18,3),"#cc8f4a",null,new StrokeParam(2),new FillParam(1)));

            break;


            case PORTONLINE:


            figures.add(new Figures(null,FigureType.CIRCLE, new Point(9,3), new Dimension(6,12),"#bebec7",null,new StrokeParam(1),new FillParam(1)));
            figures.add(new Figures(null,FigureType.CIRCLE, new Point(9,6), new Dimension(6,12),"#a88e18",null,new StrokeParam(1),new FillParam(1)));
            figures.add(new Figures(null,FigureType.CIRCLE, new Point(7,9), new Dimension(10,10),"#caae0f",null,new StrokeParam(1),new FillParam(1)));

            break;


            case SCRIPT: 
    

                figures = new ArrayList<>();
                figures.add(new Figures(null,FigureType.RECT, new Point(1,1), new Dimension(38,28),"#8b8b8b",null,new StrokeParam(6),new FillParam(1)));
                figures.add(new Figures(null,FigureType.LINE,new Point(3,15),new Point(37,15),"#5a5a5a",null,new StrokeParam(2)));
                figures.add(new Figures(null,FigureType.LINE,new Point(20,15),new Point(20,15),"#5a5a5a",null,new StrokeParam(22)));
                figures.add(new Figures(null,FigureType.LINE,new Point(20,11),new Point(20,19),"#aaaaaa",null,new StrokeParam(14)));
                figures.add(new Figures(null,FigureType.TEXT,new Point(14,17),"#ffffff","LD",new StrokeParam(10)));

            break;

            case PORTREFRESH:
            figures.add(new Figures(null,FigureType.CIRCLE, new Point(3,3), new Dimension(17,17),"#7272a8",null,new StrokeParam(1),null));
            figures.add(new Figures(null,FigureType.CIRCLE, new Point(1,8), new Dimension(5,5),"#004603",null,new StrokeParam(1),new FillParam(1)));

            figures.add(new Figures(null,FigureType.TEXT,new Point(7,16),"#000000","R",new StrokeParam(12)));
            break;

            case PORTCONNECT:

            figures.add(new Figures(null,FigureType.LINE,new Point(0,12),new Point(5,12),"#525252",null,new StrokeParam(4)));
            figures.add(new Figures(null,FigureType.LINE,new Point(10,9),new Point(20,9),"#cc8f4a",null,new StrokeParam(2)));
            figures.add(new Figures(null,FigureType.LINE,new Point(10,14),new Point(20,14),"#cc8f4a",null,new StrokeParam(2)));
            figures.add(new Figures(null,FigureType.CIRCLE, new Point(3,6), new Dimension(11,11),"#57578d",null,new StrokeParam(1),new FillParam(1)));
            figures.add(new Figures(null,FigureType.RECT, new Point(7,6), new Dimension(10,12),"#57578d",null,new StrokeParam(2),new FillParam(1)));

    
            break;

            case HOLEA:

            figures.add(new Figures(null,FigureType.TEXT,new Point(2,14),"#5e5454","GRR",new StrokeParam(9)));
    
            break;
                        case HOLEB:

            figures.add(new Figures(null,FigureType.TEXT,new Point(2,14),"#5e5454","GFH",new StrokeParam(9)));
    
            break;
                        case HOLEC:

            figures.add(new Figures(null,FigureType.TEXT,new Point(2,14),"#5e5454","DFS",new StrokeParam(9)));
    
            break;
                        case ERASEPROG:

              figures.add(new Figures(null,FigureType.LINE,new Point(7,17),new Point(17,7),"#cc8f4a",null,new StrokeParam(7)));
              figures.add(new Figures(null,FigureType.LINE,new Point(11,13),new Point(17,7),"#4a1eb1",null,new StrokeParam(7)));
           // figures.add(new Figures(null,FigureType.TEXT,new Point(2,14),"#5e5454","SQR",new StrokeParam(9)));
    
            break;


case PORTWRITEMEM:
        figures.add(new Figures(null,FigureType.TEXT,new Point(2,16),"#1f6f43","SET",new StrokeParam(11)));
        break;
case CFBDSELCOLOR:
        figures.add(new Figures(null,FigureType.TEXT, new Point(2, 14), "#5e5454", "CFBDSELCOLOR", new StrokeParam(9)));
        break;
    case CRFBDLELETEFIGURE:
        figures.add(new Figures(null,FigureType.LINE, new Point(6, 10),new Point(15,5), "#5b5d69", null, new StrokeParam(2)));
        figures.add(new Figures(null,FigureType.LINE, new Point(6, 10),new Point(18,10), "#5b5d69", null, new StrokeParam(1)));
         figures.add(new Figures(null,FigureType.LINE, new Point(8, 20),new Point(16,20), "#5b5d69", null, new StrokeParam(2)));
         figures.add(new Figures(null,FigureType.LINE, new Point(6, 10),new Point(8,20), "#5b5d69", null, new StrokeParam(1)));
         figures.add(new Figures(null,FigureType.LINE, new Point(18, 10),new Point(16,20), "#5b5d69", null, new StrokeParam(1)));
         figures.add(new Figures(null,FigureType.LINE, new Point(10, 10),new Point(11,20), "#5b5d69", null, new StrokeParam(1)));
         figures.add(new Figures(null,FigureType.LINE, new Point(14, 10),new Point(13,20), "#5b5d69", null, new StrokeParam(1)));
        break;
    case CFBDUP:
iconPts = new java.util.ArrayList<>();
iconPts.add(new Point(12, 3));   
iconPts.add(new Point(20, 11));  
iconPts.add(new Point(15, 11));  
iconPts.add(new Point(15, 21));  
iconPts.add(new Point(9, 21));   
iconPts.add(new Point(9, 11));   
iconPts.add(new Point(4, 11));   

figures.add(new Figures(null,FigureType.POLYGON, iconPts, "#000000", null, new StrokeParam(1), null));

        break;
    case CFBDDOWN:
iconPts = new java.util.ArrayList<>();
iconPts.add(new Point(12, 20));  
iconPts.add(new Point(4, 12));   
iconPts.add(new Point(9, 12));   
iconPts.add(new Point(9, 2));    
iconPts.add(new Point(15, 2));   
iconPts.add(new Point(15, 12));  
iconPts.add(new Point(20, 12));  

figures.add(new Figures(null,FigureType.POLYGON, iconPts, "#000000", null, new StrokeParam(1), null));

        break;
    case CFBDCOPY:
        figures.add(new Figures(null,FigureType.TEXT, new Point(2, 14), "#5e5454", "CFBDCOPY", new StrokeParam(9)));
        break;
    case CFBDGROUP:
        figures.add(new Figures(null,FigureType.TEXT, new Point(7, 17), "#5e5454", "↑ up", new StrokeParam(14)));
        break;
    case CFBDSCRIPT:
        figures.add(new Figures(null,FigureType.TEXT, new Point(2, 14), "#5e5454", ".xml", new StrokeParam(9)));
        break;
    case CFBDZOOMPLUS:
figures.add(new Figures(null,FigureType.CIRCLE, new Point(2, 2), new Dimension(14, 14), "#57578d", null, new StrokeParam(1), null));
figures.add(new Figures(null,FigureType.LINE, new Point(13, 13), new Point(21, 21), "#57578d", null, new StrokeParam(3)));
figures.add(new Figures(null,FigureType.LINE, new Point(6, 9), new Point(12, 9), "#555555", null, new StrokeParam(2)));
figures.add(new Figures(null,FigureType.LINE, new Point(9, 6), new Point(9, 12), "#555555", null, new StrokeParam(2)));

        break;
    case CFBDZOOMMINUS:
figures.add(new Figures(null,FigureType.CIRCLE, new Point(2, 2), new Dimension(14, 14), "#57578d", null, new StrokeParam(1), null));
figures.add(new Figures(null,FigureType.LINE, new Point(13, 13), new Point(21, 21), "#57578d", null, new StrokeParam(3)));
figures.add(new Figures(null,FigureType.LINE, new Point(6, 9), new Point(12, 9), "#555555", null, new StrokeParam(2)));

        break;
    case CFBDACTUALSIZE:
        figures.add(new Figures(null,FigureType.TEXT, new Point(4, 15), "#5e5454", "1:1", new StrokeParam(12)));
        break;
    case CFBDSAVEIMG:
        // picture frame + sun + mountains
        figures.add(new Figures(null,FigureType.LINE, new Point(3, 4), new Point(21, 4), "#57578d", null, new StrokeParam(2)));
        figures.add(new Figures(null,FigureType.LINE, new Point(21, 4), new Point(21, 20), "#57578d", null, new StrokeParam(2)));
        figures.add(new Figures(null,FigureType.LINE, new Point(21, 20), new Point(3, 20), "#57578d", null, new StrokeParam(2)));
        figures.add(new Figures(null,FigureType.LINE, new Point(3, 20), new Point(3, 4), "#57578d", null, new StrokeParam(2)));
        figures.add(new Figures(null,FigureType.LINE, new Point(4, 18), new Point(9, 11), "#555555", null, new StrokeParam(2)));
        figures.add(new Figures(null,FigureType.LINE, new Point(9, 11), new Point(13, 16), "#555555", null, new StrokeParam(2)));
        figures.add(new Figures(null,FigureType.LINE, new Point(13, 16), new Point(16, 13), "#555555", null, new StrokeParam(2)));
        figures.add(new Figures(null,FigureType.LINE, new Point(16, 13), new Point(20, 18), "#555555", null, new StrokeParam(2)));
        figures.add(new Figures(null,FigureType.CIRCLE, new Point(14, 6), new Dimension(4, 4), "#555555", null, new StrokeParam(1), null));
        break;
    case CFBDFIT:

figures.add(new Figures(null,FigureType.LINE, new Point(3, 7), new Point(3, 3), "#57578d", null, new StrokeParam(2)));
figures.add(new Figures(null,FigureType.LINE, new Point(3, 3), new Point(7, 3), "#57578d", null, new StrokeParam(2)));
figures.add(new Figures(null,FigureType.LINE, new Point(17, 3), new Point(21, 3), "#57578d", null, new StrokeParam(2)));
figures.add(new Figures(null,FigureType.LINE, new Point(21, 3), new Point(21, 7), "#57578d", null, new StrokeParam(2)));
figures.add(new Figures(null,FigureType.LINE, new Point(3, 17), new Point(3, 21), "#57578d", null, new StrokeParam(2)));
figures.add(new Figures(null,FigureType.LINE, new Point(3, 21), new Point(7, 21), "#57578d", null, new StrokeParam(2)));
figures.add(new Figures(null,FigureType.LINE, new Point(17, 21), new Point(21, 21), "#57578d", null, new StrokeParam(2)));
figures.add(new Figures(null,FigureType.LINE, new Point(21, 21), new Point(21, 17), "#57578d", null, new StrokeParam(2)));
figures.add(new Figures(null,FigureType.LINE, new Point(9, 9), new Point(15, 9), "#555555", null, new StrokeParam(2)));
figures.add(new Figures(null,FigureType.LINE, new Point(15, 9), new Point(15, 15), "#555555", null, new StrokeParam(2)));
figures.add(new Figures(null,FigureType.LINE, new Point(15, 15), new Point(9, 15), "#555555", null, new StrokeParam(2)));
figures.add(new Figures(null,FigureType.LINE, new Point(9, 15), new Point(9, 9), "#555555", null, new StrokeParam(2)));
figures.add(new Figures(null,FigureType.LINE, new Point(9, 9), new Point(6, 6), "#555555", null, new StrokeParam(2)));
figures.add(new Figures(null,FigureType.LINE, new Point(15, 9), new Point(18, 6), "#555555", null, new StrokeParam(2)));
figures.add(new Figures(null,FigureType.LINE, new Point(9, 15), new Point(6, 18), "#555555", null, new StrokeParam(2)));
figures.add(new Figures(null,FigureType.LINE, new Point(15, 15), new Point(18, 18), "#555555", null, new StrokeParam(2)));

        break;
    case CFBDSCALE:
figures.add(new Figures(null,FigureType.LINE, new Point(12, 12), new Point(4, 4), "#57578d", null, new StrokeParam(2)));
figures.add(new Figures(null,FigureType.LINE, new Point(12, 12), new Point(20, 4), "#57578d", null, new StrokeParam(2)));
figures.add(new Figures(null,FigureType.LINE, new Point(12, 12), new Point(4, 20), "#57578d", null, new StrokeParam(2)));
figures.add(new Figures(null,FigureType.LINE, new Point(12, 12), new Point(20, 20), "#57578d", null, new StrokeParam(2)));
figures.add(new Figures(null,FigureType.LINE, new Point(4, 4), new Point(9, 4), "#57578d", null, new StrokeParam(2)));
figures.add(new Figures(null,FigureType.LINE, new Point(4, 4), new Point(4, 9), "#57578d", null, new StrokeParam(2)));
figures.add(new Figures(null,FigureType.LINE, new Point(20, 4), new Point(15, 4), "#57578d", null, new StrokeParam(2)));
figures.add(new Figures(null,FigureType.LINE, new Point(20, 4), new Point(20, 9), "#57578d", null, new StrokeParam(2)));
figures.add(new Figures(null,FigureType.LINE, new Point(4, 20), new Point(9, 20), "#57578d", null, new StrokeParam(2)));
figures.add(new Figures(null,FigureType.LINE, new Point(4, 20), new Point(4, 15), "#57578d", null, new StrokeParam(2)));
figures.add(new Figures(null,FigureType.LINE, new Point(20, 20), new Point(15, 20), "#57578d", null, new StrokeParam(2)));
figures.add(new Figures(null,FigureType.LINE, new Point(20, 20), new Point(20, 15), "#57578d", null, new StrokeParam(2)));


        break;
    case CFBDOK:
        figures.add(new Figures(null,FigureType.TEXT, new Point(2, 14), "#5e5454", "CFBDOK", new StrokeParam(9)));
        break;
    case CFBDCANCEL:
        figures.add(new Figures(null,FigureType.TEXT, new Point(2, 14), "#5e5454", "CFBDCANCEL", new StrokeParam(9)));
        break;
    case CFBDPIPETTE:

    figures.add(new Figures(null,FigureType.LINE, new Point(7, 20),new Point(25,5), "#858585", null, new StrokeParam(3)));
    figures.add(new Figures(null,FigureType.LINE, new Point(14, 14),new Point(25,5), "#000c75", null, new StrokeParam(3)));

        break;
    case CFBDDELETE:
        figures.add(new Figures(null,FigureType.TEXT, new Point(2, 14), "#5e5454", "CFBDDELETE", new StrokeParam(9)));
        break;
    case CFBDDUBLICATE:
iconPts = new java.util.ArrayList<>();
iconPts.add(new Point(9, 6)); 
iconPts.add(new Point(19, 6));
iconPts.add(new Point(19, 16));
iconPts.add(new Point(9, 16)); 
iconPts.add(new Point(9, 13));
iconPts.add(new Point(5, 13)); 
iconPts.add(new Point(5, 3));
iconPts.add(new Point(15, 3)); 
iconPts.add(new Point(15, 6)); 

figures.add(new Figures(null,FigureType.POLYGON, iconPts, "#000000", null, new StrokeParam(1), null));

        break;
    case CFBDCENTER:
            figures.add(new Figures(null,FigureType.LINE,new Point(12,0),new Point(12,4),"#555555",null,new StrokeParam(2)));
            figures.add(new Figures(null,FigureType.LINE,new Point(12,24),new Point(12,21),"#555555",null,new StrokeParam(2)));
            figures.add(new Figures(null,FigureType.LINE,new Point(0,12),new Point(4,12),"#555555",null,new StrokeParam(2)));
            figures.add(new Figures(null,FigureType.LINE,new Point(24,12),new Point(21,12),"#555555",null,new StrokeParam(2)));
            figures.add(new Figures(null,FigureType.CIRCLE, new Point(4,4), new Dimension(16,16),"#57578d",null,new StrokeParam(1),null));
            figures.add(new Figures(null,FigureType.TEXT, new Point(8, 17), "#5e5454", "C", new StrokeParam(12)));
        break;
    case CFBDSHOWALL:
        figures.add(new Figures(null,FigureType.TEXT, new Point(2, 14), "#5e5454", "CFBDSHOWALL", new StrokeParam(9)));
        break;
    case CFBDLINE:
        figures.add(new Figures(null,FigureType.LINE, new Point(5, 20),new Point(20,5), "#000000", null, new StrokeParam(1)));
        break;
    case CFBDRECT:
        figures.add(new Figures(null,FigureType.RECT, new Point(5,5),new Dimension(20, 20),"#000000", null,new StrokeParam(1), null));
        break;
    case CFBDTEXT:
        figures.add(new Figures(null,FigureType.TEXT, new Point(4, 19), "#5e5454", " T ", new StrokeParam(18)));
        break;
    case CFBDCIRCLE:
        figures.add(new Figures(null,FigureType.CIRCLE, new Point(5, 5),new Dimension(20,20),"#000000", null,new StrokeParam(1),null));
        break;
    case CFBDPOLY:

                   iconPts = new java.util.ArrayList<>();
                    iconPts.add(new Point(15, 5));
                    iconPts.add(new Point(25, 12));
                    iconPts.add(new Point(21, 24));
                    iconPts.add(new Point(9, 24));
                    iconPts.add(new Point(5, 12));
                   figures.add(new Figures(null,FigureType.POLYGON, iconPts, "#000000", null,new StrokeParam(1), null));

      
        break;

        case CFBDCODE:
                    figures.add(new Figures(null,FigureType.TEXT, new Point(4, 19), "#5e5454", " {\\} ", new StrokeParam(18)));
        break;

        case CFBDFLIPH:
            // horizontal mirror: vertical axis, triangles left and right
            figures.add(new Figures(null,FigureType.LINE, new Point(12, 2), new Point(12, 22), "#888888", null, new StrokeParam(1)));
            iconPts = new java.util.ArrayList<>();
            iconPts.add(new Point(10, 5));
            iconPts.add(new Point(10, 19));
            iconPts.add(new Point(2, 19));
            figures.add(new Figures(null,FigureType.POLYGON, iconPts, "#57578d", null, new StrokeParam(1), new FillParam(1)));
            iconPts = new java.util.ArrayList<>();
            iconPts.add(new Point(14, 5));
            iconPts.add(new Point(14, 19));
            iconPts.add(new Point(22, 19));
            figures.add(new Figures(null,FigureType.POLYGON, iconPts, "#57578d", null, new StrokeParam(1), null));
        break;
        case CFBDFLIPV:
            // vertical mirror: horizontal axis, triangles top and bottom
            figures.add(new Figures(null,FigureType.LINE, new Point(2, 12), new Point(22, 12), "#888888", null, new StrokeParam(1)));
            iconPts = new java.util.ArrayList<>();
            iconPts.add(new Point(5, 10));
            iconPts.add(new Point(19, 10));
            iconPts.add(new Point(5, 2));
            figures.add(new Figures(null,FigureType.POLYGON, iconPts, "#57578d", null, new StrokeParam(1), new FillParam(1)));
            iconPts = new java.util.ArrayList<>();
            iconPts.add(new Point(5, 14));
            iconPts.add(new Point(19, 14));
            iconPts.add(new Point(5, 22));
            figures.add(new Figures(null,FigureType.POLYGON, iconPts, "#57578d", null, new StrokeParam(1), null));
        break;
        case CFBDMOVEUP:
            iconPts = new java.util.ArrayList<>();
            iconPts.add(new Point(12, 3));
            iconPts.add(new Point(21, 12));
            iconPts.add(new Point(15, 12));
            iconPts.add(new Point(15, 21));
            iconPts.add(new Point(9, 21));
            iconPts.add(new Point(9, 12));
            iconPts.add(new Point(3, 12));
            figures.add(new Figures(null,FigureType.POLYGON, iconPts, "#57578d", null, new StrokeParam(1), new FillParam(1)));
        break;
        case CFBDMOVEDOWN:
            iconPts = new java.util.ArrayList<>();
            iconPts.add(new Point(12, 21));
            iconPts.add(new Point(21, 12));
            iconPts.add(new Point(15, 12));
            iconPts.add(new Point(15, 3));
            iconPts.add(new Point(9, 3));
            iconPts.add(new Point(9, 12));
            iconPts.add(new Point(3, 12));
            figures.add(new Figures(null,FigureType.POLYGON, iconPts, "#57578d", null, new StrokeParam(1), new FillParam(1)));
        break;
        case CFBDMOVELEFT:
            iconPts = new java.util.ArrayList<>();
            iconPts.add(new Point(3, 12));
            iconPts.add(new Point(12, 3));
            iconPts.add(new Point(12, 9));
            iconPts.add(new Point(21, 9));
            iconPts.add(new Point(21, 15));
            iconPts.add(new Point(12, 15));
            iconPts.add(new Point(12, 21));
            figures.add(new Figures(null,FigureType.POLYGON, iconPts, "#57578d", null, new StrokeParam(1), new FillParam(1)));
        break;
        case CFBDMOVERIGHT:
            iconPts = new java.util.ArrayList<>();
            iconPts.add(new Point(21, 12));
            iconPts.add(new Point(12, 3));
            iconPts.add(new Point(12, 9));
            iconPts.add(new Point(3, 9));
            iconPts.add(new Point(3, 15));
            iconPts.add(new Point(12, 15));
            iconPts.add(new Point(12, 21));
            figures.add(new Figures(null,FigureType.POLYGON, iconPts, "#57578d", null, new StrokeParam(1), new FillParam(1)));
        break;

            case DEBUG:
            // Green bug in the style of the other 24x24 icons
            figures.add(new Figures(null, FigureType.CIRCLE, new Point(7, 7), new Dimension(10, 12), "#64996f", null, new StrokeParam(1), new FillParam(1)));
            figures.add(new Figures(null, FigureType.CIRCLE, new Point(9, 4), new Dimension(6, 5), "#4a7553", null, new StrokeParam(1), new FillParam(1)));
            figures.add(new Figures(null, FigureType.LINE, new Point(4, 9), new Point(20, 9), "#4a7553", null, new StrokeParam(2)));
            figures.add(new Figures(null, FigureType.LINE, new Point(3, 13), new Point(21, 13), "#4a7553", null, new StrokeParam(2)));
            figures.add(new Figures(null, FigureType.LINE, new Point(4, 17), new Point(20, 17), "#4a7553", null, new StrokeParam(2)));
            figures.add(new Figures(null, FigureType.LINE, new Point(12, 7), new Point(12, 19), "#2d4732", null, new StrokeParam(1)));
            break;


        }
        return figures;
    }
}