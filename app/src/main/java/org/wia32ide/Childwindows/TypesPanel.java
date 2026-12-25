// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.Childwindows;

import java.awt.BorderLayout;
import java.util.List;
import java.util.function.Supplier;

import javax.swing.JComboBox;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.UIManager;

/**
 * The Types field of the Vars window: a list to choose where the types come from, and the text of the chosen
 * source under it. Only the types that the user writes for the project are editable; the others (OS, function
 * blocks of GUnits, the user library) are shown for reading, so that the user sees which types can be used.
 */
public class TypesPanel extends JPanel {

    /** One source of types. */
    public static final class Source {
        final String title;
        final boolean editable;
        final Supplier<String> text;

        /**
         * @param title    what the list shows
         * @param editable true for the types of the project (written by the user)
         * @param text     the text to show (read when the source is chosen, so it is always current);
         *                 not used for the editable source
         */
        public Source(String title, boolean editable, Supplier<String> text) {
            this.title = title;
            this.editable = editable;
            this.text = text;
        }

        @Override
        public String toString() {
            return title;
        }
    }

    private final JComboBox<Source> combo = new JComboBox<>();
    private final JTextArea area = new JTextArea();
    private Source shown;
    private String projectText;

    /**
     * @param sources     the entries of the list, in order; exactly one of them is editable
     * @param projectText the types of the project (what the editable source shows)
     */
    public TypesPanel(List<Source> sources, String projectText) {
        super(new BorderLayout(0, 3));
        this.projectText = projectText == null ? "" : projectText;

        Source editable = null;
        for (Source s : sources) {
            combo.addItem(s);
            if (s.editable) editable = s;
        }
        add(combo, BorderLayout.NORTH);
        add(new JScrollPane(area), BorderLayout.CENTER);

        if (editable != null) combo.setSelectedItem(editable);
        showSelected();
        combo.addActionListener(e -> showSelected());
    }

    /** The types the user wrote for the project, including what is typed in the field now. */
    public String getProjectText() {
        if (shown != null && shown.editable) projectText = area.getText();
        return projectText;
    }

    private void showSelected() {
        if (shown != null && shown.editable) projectText = area.getText();     // keep what was typed
        Source s = (Source) combo.getSelectedItem();
        shown = s;
        if (s == null) {
            area.setText("");
            area.setEditable(false);
            return;
        }
        String text;
        if (s.editable) {
            text = projectText;
        } else {
            try {
                text = s.text == null ? "" : s.text.get();
            } catch (RuntimeException ex) {
                text = "/* " + ex.getMessage() + " */";
            }
        }
        area.setEditable(s.editable);
        area.setBackground(UIManager.getColor(s.editable ? "TextArea.background" : "Panel.background"));
        area.setText(text == null ? "" : text);
        area.setCaretPosition(0);
        area.setToolTipText(s.editable ? null : "Read only: " + s.title);
    }

    // for tests and callers that need to look at the field
    public String shownText()        { return area.getText(); }
    public boolean isShownEditable() { return area.isEditable(); }
    public JComboBox<Source> getCombo() { return combo; }
}
