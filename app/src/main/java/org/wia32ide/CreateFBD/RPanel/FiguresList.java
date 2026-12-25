// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.CreateFBD.RPanel;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

import javax.swing.BorderFactory;
import javax.swing.DefaultListModel;
import javax.swing.JList;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPopupMenu;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.ListSelectionModel;
import javax.swing.border.TitledBorder;
import javax.swing.event.ListSelectionEvent;
import javax.swing.event.ListSelectionListener;

import org.wia32ide.CreateFBD.CreateFBD;
import org.wia32ide.CreateFBD.DrawingPanel;
import org.wia32ide.CreateFBD.FBDtoXml;
import org.wia32ide.CreateFBD.GScriptDialog;
import org.wia32ide.CreateFBD.GroupPanel;
import org.wia32ide.CreateFBD.PropertiesPanel;
import org.wia32ide.GUI.GraphicGUIType;
import org.wia32ide.GUI.IconButton;
import org.wia32ide.GUI.IconFactory;
import org.wia32ide.GraphicsLib.Figures;

public class FiguresList extends JPanel {
    
    private DefaultListModel<String> figuresListModel;
    private JList<String> figuresList;
    private JPanel buttonsPanel;
    private DrawingPanel drawingPanel;
    private String currentFilterGroup = null;
    private GroupPanel groupPanel;
    private PropertiesPanel propertiesPanel;
    private boolean center;
    CreateFBD owner;

    public FiguresList(CreateFBD owner, PropertiesPanel propertiesPanel, DrawingPanel drawingPanel)
    {
        this.owner = owner;
        this.drawingPanel = drawingPanel;
        this.propertiesPanel = propertiesPanel;
        init();
        // Subscription: DrawingPanel notifies the list about figure changes
        drawingPanel.onFiguresChanged = this::updateFiguresList;
        updateFiguresList();
    }

    public void setGroupPanel(GroupPanel groupPanel) {
        this.groupPanel = groupPanel;
        if (groupPanel != null) {
            groupPanel.setFiguresList(this);
            groupPanel.refreshGroups(currentFilterGroup);
        }
    }

    public String getCurrentFilterGroup() {
        return currentFilterGroup;
    }

    /** true if the figure passes the current filter (group or the "with Style" item). */
    private boolean matchesFilter(Figures f) {
        if (currentFilterGroup == null) return true;
        if (GroupPanel.STYLED_GROUP.equals(currentFilterGroup)) return GroupPanel.hasStyle(f);
        return f.Group != null && f.Group.equals(currentFilterGroup);
    }

    public void setCurrentFilterGroup(String group) {
        this.currentFilterGroup = group;
        updateFiguresList();
    }

    /**
     * Figures that move and mirror operations apply to:
     * those selected in the list; if nothing is selected, those of the selected group;
     * if no group is selected, all figures.
     */
    public java.util.List<Figures> getTargetFigures() {
        java.util.List<Figures> result = new java.util.ArrayList<>();
        int[] selected = figuresList.getSelectedIndices();
        if (selected.length > 0) {
            for (int listIndex : selected) {
                int actual = getActualFigureIndex(listIndex);
                if (actual >= 0 && actual < drawingPanel.figures.size()) {
                    result.add(drawingPanel.figures.get(actual));
                }
            }
            return result;
        }
        for (Figures f : drawingPanel.figures) {
            if (matchesFilter(f)) {
                result.add(f);
            }
        }
        return result;
    }

    /** Refreshes the properties form after move/mirror (its coordinates are stale). */
    public void refreshAfterTransform() {
        int lead = figuresList.getLeadSelectionIndex();
        if (lead != -1 && figuresList.isSelectedIndex(lead)) {
            handleFigureSelection(lead);
        }
    }

    public int getSelectedListIndex() {
        return figuresList.getSelectedIndex();
    }

    /** List index (top to bottom, newest on top) -> real index in drawingPanel.figures. */
    public int getActualFigureIndex(int listIndex) {
        if (currentFilterGroup != null) {
            int visible = 0;
            for (int i = drawingPanel.figures.size() - 1; i >= 0; i--) {
                Figures f = drawingPanel.figures.get(i);
                if (matchesFilter(f)) {
                    if (visible == listIndex) return i;
                    visible++;
                }
            }
            return -1;
        }
        return drawingPanel.figures.size() - 1 - listIndex;
    }

    private void init()
    {
        this.setLayout(new BorderLayout(5, 0));
        this.setBorder(BorderFactory.createTitledBorder(
        BorderFactory.createEtchedBorder(), "Figures List", TitledBorder.CENTER, TitledBorder.TOP));
        this.setPreferredSize(new Dimension(250, 320));
        this.setMinimumSize(new Dimension(250, 320));
        this.setMaximumSize(new Dimension(250, 320));

        figuresListModel = new DefaultListModel<>();
        figuresList = new JList<>(figuresListModel);
        figuresList.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);

        figuresList.addListSelectionListener(new ListSelectionListener() {
            @Override
            public void valueChanged(ListSelectionEvent e) {
                if (!e.getValueIsAdjusting()) {
                    int selectedIndex = figuresList.getLeadSelectionIndex();
                    if (selectedIndex != -1 && figuresList.isSelectedIndex(selectedIndex)) {
                        handleFigureSelection(selectedIndex);
                    }
                }
            }
        });

        figuresList.addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                maybeShowPopup(e);
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                maybeShowPopup(e);
            }

            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    int index = figuresList.locationToIndex(e.getPoint());
                    if (index != -1) {
                        handleFigureDoubleClick(index);
                    }
                }
            }
        });

        JScrollPane listScrollPane = new JScrollPane(figuresList);
        listScrollPane.setPreferredSize(new Dimension(140, 280)); 

        buttonsPanel = new JPanel();
        buttonsPanel.setLayout(new GridLayout(7, 1, 0, 0));
        buttonsPanel.setPreferredSize(new Dimension(80, 210)); 
        
        IconButton deleteButton = new IconButton(GraphicGUIType.CRFBDLELETEFIGURE, IconFactory.getIcon(GraphicGUIType.CRFBDLELETEFIGURE),1,1,24,24);//new ButtonDraw(null, "Delete");
        IconButton moveUpButton = new IconButton(GraphicGUIType.CFBDUP, IconFactory.getIcon(GraphicGUIType.CFBDUP),1,1,24,24); //new ButtonDraw(null, "Up");
        IconButton moveDownButton = new IconButton(GraphicGUIType.CFBDDOWN, IconFactory.getIcon(GraphicGUIType.CFBDDOWN),1,1,24,24);// new ButtonDraw(null, "Down");
        IconButton duplicateButton = new IconButton(GraphicGUIType.CFBDDUBLICATE, IconFactory.getIcon(GraphicGUIType.CFBDDUBLICATE),1,1,24,24); //new ButtonDraw(null, "Duplicate");
        IconButton scriptButton =  new IconButton(GraphicGUIType.CFBDSCRIPT, IconFactory.getIcon(GraphicGUIType.CFBDSCRIPT),1,1,24,24); //new ButtonDraw(null, "</gscript>");
        IconButton centerButton =  new IconButton(GraphicGUIType.CFBDCENTER, IconFactory.getIcon(GraphicGUIType.CFBDCENTER),1,1,24,24); //new ButtonDraw(null, "center");
        IconButton showAllButton =  new IconButton(GraphicGUIType.CFBDSHOWALL, IconFactory.getIcon(GraphicGUIType.CFBDSHOWALL),1,1,24,24); 

        Dimension buttonSize = new Dimension(75, 30);
        deleteButton.setPreferredSize(buttonSize);
        centerButton.setPreferredSize(buttonSize);
        moveUpButton.setPreferredSize(buttonSize);
        moveDownButton.setPreferredSize(buttonSize);
        duplicateButton.setPreferredSize(buttonSize);
        scriptButton.setPreferredSize(buttonSize);
        showAllButton.setPreferredSize(buttonSize);

        deleteButton.addActionListener(e -> deleteSelectedFigure());
        centerButton.addActionListener(e -> CenterFigure());
        moveUpButton.addActionListener(e -> moveFigureUp());
        moveDownButton.addActionListener(e -> moveFigureDown());
        duplicateButton.addActionListener(e -> duplicateSelectedFigure());
        scriptButton.addActionListener(e -> openGScriptDialog());
        showAllButton.addActionListener(e -> showAllFigures());

        buttonsPanel.add(deleteButton);
        buttonsPanel.add(centerButton);
        buttonsPanel.add(moveUpButton);
        buttonsPanel.add(moveDownButton);
        buttonsPanel.add(duplicateButton);
        buttonsPanel.add(scriptButton);
        buttonsPanel.add(showAllButton);

        JPanel rightWrapper = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.CENTER, 0, 0));
        rightWrapper.setPreferredSize(new Dimension(80, 280));
        rightWrapper.add(buttonsPanel);

        this.add(listScrollPane, BorderLayout.CENTER);
        this.add(rightWrapper, BorderLayout.EAST);
    }
    
    /** Right mouse button on the list: menu for the selected figures. */
    private void maybeShowPopup(MouseEvent e) {
        if (!e.isPopupTrigger()) return;
        int index = figuresList.locationToIndex(e.getPoint());
        if (index == -1 || !figuresList.getCellBounds(index, index).contains(e.getPoint())) {
            return;
        }
        // Right click on an unselected row selects it (as in a file explorer)
        if (!figuresList.isSelectedIndex(index)) {
            figuresList.setSelectedIndex(index);
        }

        JPopupMenu menu = new JPopupMenu();
        JMenuItem newGroupItem = new JMenuItem("Add to new group...");
        newGroupItem.addActionListener(ev -> addSelectedToNewGroup());
        menu.add(newGroupItem);
        menu.show(figuresList, e.getX(), e.getY());
    }

    /** Asks for a name and assigns it to all figures selected in the list. */
    private void addSelectedToNewGroup() {
        int[] selected = figuresList.getSelectedIndices();
        if (selected.length == 0) return;

        Object input = JOptionPane.showInputDialog(this, "Group name:", "New group",
                JOptionPane.PLAIN_MESSAGE, null, null, "");
        if (input == null) return;
        String groupName = input.toString().trim();
        if (groupName.isEmpty()) return;

        // Collect the real indices first, then modify (the list is rebuilt)
        for (int listIndex : selected) {
            int actualIndex = getActualFigureIndex(listIndex);
            if (actualIndex >= 0 && actualIndex < drawingPanel.figures.size()) {
                drawingPanel.figures.get(actualIndex).Group = groupName;
            }
        }
        updateFiguresList();
        drawingPanel.repaint();
    }

    private void deleteSelectedFigure() 
    {
        int listIndex = figuresList.getSelectedIndex();
        if (listIndex != -1) {
            int actualIndex = getActualFigureIndex(listIndex);
            if (actualIndex >= 0 && actualIndex < drawingPanel.figures.size()) {
                drawingPanel.figures.remove(actualIndex);
                updateFiguresList();
                drawingPanel.repaint();
                propertiesPanel.repaint();
            }
        }
    }
    
    private void duplicateSelectedFigure() 
    {
        int listIndex = figuresList.getSelectedIndex();
        if (listIndex != -1) {
            int actualIndex = getActualFigureIndex(listIndex);
            if (actualIndex >= 0 && actualIndex < drawingPanel.figures.size()) {
                Figures original = drawingPanel.figures.get(actualIndex);
                try {
                    drawingPanel.figures.add(original.toClone());
                    updateFiguresList();
                    drawingPanel.repaint();
                    figuresList.setSelectedIndex(0);
                } catch (Exception ex) {
                    JOptionPane.showMessageDialog(this, "Cannot duplicate this figure.", "Error", JOptionPane.ERROR_MESSAGE);
                }
            }
        }
    }
    
    private void CenterFigure() 
    {
        center = true;
    }

    private void highlightSelectedFigure(int figureIndex) 
    {
        drawingPanel.setSelectedFigureIndex(figureIndex);
        drawingPanel.repaint();
    }
    
    private void moveFigureUp() 
    {
        int listIndex = figuresList.getSelectedIndex();
        if (listIndex > 0) {
            int actualIndex = getActualFigureIndex(listIndex);
            int previousIndex = getActualFigureIndex(listIndex - 1);
            
            if (actualIndex >= 0 && previousIndex >= 0 && 
                actualIndex < drawingPanel.figures.size() && 
                previousIndex < drawingPanel.figures.size()) {
                
                Figures temp = drawingPanel.figures.get(actualIndex);
                drawingPanel.figures.set(actualIndex, drawingPanel.figures.get(previousIndex));
                drawingPanel.figures.set(previousIndex, temp);
                
                updateFiguresList();
                figuresList.setSelectedIndex(listIndex - 1);
                drawingPanel.repaint();
            }
        }
    }

    private void openGScriptDialog() 
    {
        StringBuilder sb = FBDtoXml.saveAndClose(
            propertiesPanel.nameField,
            propertiesPanel.groupField,
            propertiesPanel.DataType,
            propertiesPanel.InParameters,
            propertiesPanel.codeText,
            propertiesPanel.icon,
            drawingPanel,
            0,
            0);
            GScriptDialog dialog = new GScriptDialog(owner, drawingPanel, sb);
            dialog.showDialog();
    }

    private void moveFigureDown() 
    {
        int listIndex = figuresList.getSelectedIndex();
        if (listIndex != -1 && listIndex < figuresListModel.size() - 1) {
            int actualIndex = getActualFigureIndex(listIndex);
            int nextIndex = getActualFigureIndex(listIndex + 1);
            
            if (actualIndex >= 0 && nextIndex >= 0 && 
                actualIndex < drawingPanel.figures.size() && 
                nextIndex < drawingPanel.figures.size()) {
                
                Figures temp = drawingPanel.figures.get(actualIndex);
                drawingPanel.figures.set(actualIndex, drawingPanel.figures.get(nextIndex));
                drawingPanel.figures.set(nextIndex, temp);
                
                updateFiguresList();
                figuresList.setSelectedIndex(listIndex + 1);
                drawingPanel.repaint();
            }
        }
    }

    private void handleFigureSelection(int listIndex) 
    {
        if (currentFilterGroup != null) {
            int visibleCount = 0;
            for (int i = drawingPanel.figures.size() - 1; i >= 0; i--) {
                Figures figure = drawingPanel.figures.get(i);
                if (matchesFilter(figure)) {
                    if (visibleCount == listIndex) {
                        highlightSelectedFigure(i);
                        propertiesPanel.showFigureProperties(figure, i);
                        return;
                    }
                    visibleCount++;
                }
            }
        } else {
            int figureIndex = drawingPanel.figures.size() - 1 - listIndex;
            if (figureIndex >= 0 && figureIndex < drawingPanel.figures.size()) {
                Figures selectedFigure = drawingPanel.figures.get(figureIndex);
                highlightSelectedFigure(figureIndex);
                propertiesPanel.showFigureProperties(selectedFigure, figureIndex);
            }
        }
    }

    public void showAllFigures() 
    {
        currentFilterGroup = null;
        updateFiguresList();
    }

    public void updateFiguresList() 
    {
        if (figuresListModel != null) {
            // If the selected group has no figures left, reset the filter
            if (currentFilterGroup != null) {
                boolean exists = false;
                for (Figures f : drawingPanel.figures) {
                    if (matchesFilter(f)) { exists = true; break; }
                }
                if (!exists) currentFilterGroup = null;
            }
            figuresListModel.clear();
            
            if (currentFilterGroup != null) {
                for (int i = drawingPanel.figures.size() - 1; i >= 0; i--) {
                    Figures figure = drawingPanel.figures.get(i);
                    if (matchesFilter(figure)) {
                        String displayText = String.format("%s %d [%s]", 
                            figure.Type.toString(), 
                            drawingPanel.figures.size() - i,
                            figure.Group != null ? figure.Group : currentFilterGroup);
                        figuresListModel.addElement(displayText);
                    }
                }
            } else {
                for (int i = drawingPanel.figures.size() - 1; i >= 0; i--) {
                    Figures figure = drawingPanel.figures.get(i);
                    String groupInfo = (figure.Group != null && !figure.Group.isEmpty()) 
                        ? " [" + figure.Group + "]" 
                        : "";
                    String displayText = String.format("%s %d%s", 
                        figure.Type.toString(), 
                        drawingPanel.figures.size() - i,
                        groupInfo);
                    figuresListModel.addElement(displayText);
                }
            }
            if (groupPanel != null) {
                groupPanel.refreshGroups(currentFilterGroup);
            }
        }
    }

    private void handleFigureDoubleClick(int listIndex) 
    {
        if (groupPanel != null) {
            int actualIndex = getActualFigureIndex(listIndex);
            if (actualIndex >= 0 && actualIndex < drawingPanel.figures.size()) {
                // Figure editing
            }
        }
    }
}