// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.Windows;

import java.awt.Color;

import javax.swing.BorderFactory;
import javax.swing.JPanel;

import org.wia32ide.GUI.GraphicGUIType;
import org.wia32ide.GUI.IconButton;
import org.wia32ide.GUI.IconFactory;


public class Header extends JPanel{
	
	public Header(int w,int h,int x,int y)
	{
                this.setLayout(null);
                this.setSize(w,h);
                this.setLocation(x,y);
                this.setBackground(new Color(96,96,96));
                this.setBorder(BorderFactory.createEtchedBorder());
                FolderInit();
	}


        private void FolderInit()
        {

                
          IconButton inewproect = new IconButton(GraphicGUIType.NEWPROECT, IconFactory.getIcon(GraphicGUIType.NEWPROECT),5,30, 29, 29);
          this.add(inewproect);

          IconButton iopen =new IconButton(GraphicGUIType.OPEN, IconFactory.getIcon(GraphicGUIType.OPEN),45,30, 29, 29);
          this.add(iopen);

          IconButton save = new IconButton(GraphicGUIType.SAVE, IconFactory.getIcon(GraphicGUIType.SAVE),85,30, 29, 29);
          this.add(save);


          IconButton treebt = new IconButton(GraphicGUIType.PROJTREE, IconFactory.getIcon(GraphicGUIType.PROJTREE),125,30, 29, 29);
          this.add(treebt);

          IconButton backicon = new IconButton(GraphicGUIType.BACKACT, IconFactory.getIcon(GraphicGUIType.BACKACT),(this.getWidth()/4)*3,30, 29, 29);
          this.add(backicon);

          IconButton frwrdicon = new IconButton(GraphicGUIType.FORWACT, IconFactory.getIcon(GraphicGUIType.FORWACT),((this.getWidth()/4)*3)+40,30, 29, 29);
          this.add(frwrdicon);

          IconButton buildicon = new IconButton(GraphicGUIType.BUILD, IconFactory.getIcon(GraphicGUIType.BUILD),this.getWidth()-90,30, 29, 29);
          this.add(buildicon);

          IconButton setprogramicon = new IconButton(GraphicGUIType.SETPROG, IconFactory.getIcon(GraphicGUIType.SETPROG),this.getWidth()-50,30, 29, 29);
          this.add(setprogramicon);


        }
	
	

}