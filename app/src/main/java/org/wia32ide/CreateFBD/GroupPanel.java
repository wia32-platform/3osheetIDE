// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.CreateFBD;

import java.awt.*;
import java.awt.event.ActionEvent;
import java.util.Set;
import java.util.TreeSet;
import javax.swing.*;

import org.wia32ide.CreateFBD.RPanel.FiguresList;
import org.wia32ide.GUI.GraphicGUIType;
import org.wia32ide.GUI.IconButton;
import org.wia32ide.GUI.IconFactory;
import org.wia32ide.GraphicsLib.Figures;

public class GroupPanel extends JPanel {

    /** "No filter" list item. */
    public static final String ALL_GROUPS = "<All Groups>";

    /** List item: only figures that have a Style. */
    public static final String STYLED_GROUP = "With Style";

    public static boolean hasStyle(Figures f) {
        return f != null && f.Style != null && !f.Style.isBlank();
    }

    public JComboBox<String> groupCombo;
    private IconButton groupsButton;
    private CreateFBD parentFrame;
    private FiguresList figuresList;

    private boolean updating = false;

    public GroupPanel(CreateFBD parentFrame) {
        this.parentFrame = parentFrame;
        initializeUI();
    }

    public void setFiguresList(FiguresList figuresList) {
        this.figuresList = figuresList;
    }

    private void initializeUI() {
        this.setLayout(new BorderLayout(5, 0));
        this.setPreferredSize(new Dimension(250, 40));
        this.setMaximumSize(new Dimension(250, 40));

        groupCombo = new JComboBox<>();
        groupCombo.setPreferredSize(new Dimension(120, 25));
        groupCombo.addItem(ALL_GROUPS);
        groupCombo.addItem(STYLED_GROUP);
        groupCombo.addActionListener(e -> onGroupSelected());

        groupsButton = new IconButton(GraphicGUIType.CFBDGROUP, IconFactory.getIcon(GraphicGUIType.CFBDGROUP), 1, 1, 24, 24);
        groupsButton.addActionListener(e -> showGroupsPopup(e));

        this.add(groupCombo, BorderLayout.WEST);
        this.add(groupsButton, BorderLayout.CENTER);
    }

    /** The group selected in the list, or null when "All" is selected. */
    public String getSelectedGroup() {
        Object item = groupCombo.getSelectedItem();
        if (item == null || ALL_GROUPS.equals(item)) return null;
        return item.toString();
    }

    private void onGroupSelected() {
        if (updating || figuresList == null) return;
        updating = true;
        try {
            figuresList.setCurrentFilterGroup(getSelectedGroup());
        } finally {
            updating = false;
        }
    }

    /** Re-reads the group list from the figures and selects the current item. */
    public void refreshGroups(String selectedGroup) {
        if (updating) return;
        updating = true;
        try {
            Set<String> groups = new TreeSet<>();
            for (Figures f : parentFrame.drawingPanel.figures) {
                if (f.Group != null && !f.Group.trim().isEmpty()) {
                    groups.add(f.Group);
                }
            }
            groupCombo.removeAllItems();
            groupCombo.addItem(ALL_GROUPS);
            groupCombo.addItem(STYLED_GROUP); // always available: a Style can be set at any time
            for (String g : groups) {
                groupCombo.addItem(g);
            }
            boolean keep = selectedGroup != null
                    && (groups.contains(selectedGroup) || STYLED_GROUP.equals(selectedGroup));
            groupCombo.setSelectedItem(keep ? selectedGroup : ALL_GROUPS);
        } finally {
            updating = false;
        }
    }

    private void showGroupsPopup(ActionEvent e) {
        JPopupMenu popupMenu = new JPopupMenu();

        JMenuItem showAllItem = new JMenuItem("Show All");
        showAllItem.addActionListener(ev -> {
            if (figuresList != null) figuresList.showAllFigures();
        });

        JMenuItem setGroupForAllItem = new JMenuItem("Set Group for All");
        setGroupForAllItem.addActionListener(ev -> setGroupForAllFigures());

        popupMenu.add(showAllItem);
        popupMenu.addSeparator();
        popupMenu.add(setGroupForAllItem);

        Component source = (Component) e.getSource();
        popupMenu.show(source, 0, source.getHeight());
    }

    /** Assigns the group selected in the list to all figures. */
    public void setGroupForAllFigures() {
        String groupName = getSelectedGroup();
        if (groupName == null || STYLED_GROUP.equals(groupName)) {
            JOptionPane.showMessageDialog(this,
                "Please select a group first",
                "Warning",
                JOptionPane.WARNING_MESSAGE);
            return;
        }
        for (Figures figure : parentFrame.drawingPanel.figures) {
            figure.Group = groupName;
        }
        parentFrame.drawingPanel.fireFiguresChanged();
        parentFrame.drawingPanel.repaint();
    }
}
