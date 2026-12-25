// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.Windows;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.GraphicsEnvironment;
import java.awt.Insets;
import java.awt.Rectangle;
import java.awt.event.ActionEvent;
import java.util.Arrays;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.KeyStroke;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.BadLocationException;
import javax.swing.undo.UndoManager;

import org.wia32ide.Project.Task;

/**
 * Editor of the assembler text of a task (plain Swing text area): monospaced font, line numbers (see
 * {@link #inScrollPane}), undo / redo and auto-indent. The text is mirrored into {@link Task#Program} on every change.
 */
public class CodeText extends JTextArea {

    public Task task;

    private final UndoManager undo = new UndoManager();

    public CodeText(Task task) {
        this.task = task;

        setText(task.Program != null ? task.Program : "");

        setBackground(Color.WHITE);
        setForeground(Color.BLACK);
        setCaretColor(Color.BLACK);
        setSelectionColor(new Color(180, 210, 255));
        setFont(new Font(monospaceFamily(), Font.PLAIN, 14));
        setTabSize(4);
        setLineWrap(true);
        setWrapStyleWord(true);
        setOpaque(true);
        setCaretPosition(0);

        // Keep Task.Program equal to the editor text, so saving/building needs no tab
        getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e)  { updateTask(); }
            public void removeUpdate(DocumentEvent e)  { updateTask(); }
            public void changedUpdate(DocumentEvent e) { updateTask(); }
        });

        // history of the edits: Ctrl+Z / Ctrl+Y (the initial text is not part of it)
        getDocument().addUndoableEditListener(undo);
        bind("control Z", "undoEdit", () -> undoLastAction());
        bind("control Y", "redoEdit", () -> redoLastAction());
        bind("control shift Z", "redoEdit2", () -> redoLastAction());

        // Enter keeps the indentation of the current line
        bind("ENTER", "enterKeepIndent", this::newLineWithIndent);
    }

    public void updateTask() {
        if (task != null) {
            task.Program = getText();
        }
    }

    public void undoLastAction() { if (undo.canUndo()) undo.undo(); }
    public void redoLastAction() { if (undo.canRedo()) undo.redo(); }
    public boolean canUndo()     { return undo.canUndo(); }
    public boolean canRedo()     { return undo.canRedo(); }

    private void bind(String key, String name, Runnable action) {
        getInputMap(JComponent.WHEN_FOCUSED).put(KeyStroke.getKeyStroke(key), name);
        getActionMap().put(name, new AbstractAction() {
            @Override public void actionPerformed(ActionEvent e) { action.run(); }
        });
    }

    private void newLineWithIndent() {
        try {
            int line = getLineOfOffset(getCaretPosition());
            int start = getLineStartOffset(line);
            String text = getText(start, getCaretPosition() - start);
            int n = 0;
            while (n < text.length() && (text.charAt(n) == ' ' || text.charAt(n) == '\t')) n++;
            replaceSelection("\n" + text.substring(0, n));
        } catch (BadLocationException e) {
            replaceSelection("\n");
        }
    }

    private static String monospaceFamily() {
        try {
            String[] families = GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames();
            if (Arrays.asList(families).contains("Consolas")) return "Consolas";
        } catch (RuntimeException ignored) { }
        return Font.MONOSPACED;
    }

    /** The editor in a scroll pane with the line numbers on the left. */
    public static JScrollPane inScrollPane(CodeText text) {
        JScrollPane pane = new JScrollPane(text);
        pane.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED);
        pane.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_AS_NEEDED);
        pane.setBackground(Color.WHITE);
        pane.getViewport().setBackground(Color.WHITE);
        pane.setRowHeaderView(new LineNumbers(text));
        return pane;
    }

    /** Line numbers (of the text lines, a wrapped line has one number). */
    private static final class LineNumbers extends JComponent {
        private final JTextArea text;

        LineNumbers(JTextArea text) {
            this.text = text;
            setOpaque(true);
            setBackground(new Color(240, 240, 240));
            setForeground(new Color(110, 110, 110));
            setBorder(BorderFactory.createMatteBorder(0, 0, 0, 1, Color.GRAY));
            text.getDocument().addDocumentListener(new DocumentListener() {
                public void insertUpdate(DocumentEvent e)  { refresh(); }
                public void removeUpdate(DocumentEvent e)  { refresh(); }
                public void changedUpdate(DocumentEvent e) { refresh(); }
            });
        }

        private void refresh() {
            revalidate();
            repaint();
        }

        @Override
        public Dimension getPreferredSize() {
            int digits = Math.max(2, String.valueOf(Math.max(1, text.getLineCount())).length());
            FontMetrics fm = getFontMetrics(text.getFont());
            Insets in = getInsets();
            return new Dimension(fm.charWidth('0') * digits + 14 + in.left + in.right, text.getHeight());
        }

        @Override
        protected void paintComponent(Graphics g) {
            g.setColor(getBackground());
            g.fillRect(0, 0, getWidth(), getHeight());
            g.setFont(text.getFont());
            g.setColor(getForeground());
            FontMetrics fm = g.getFontMetrics();
            Rectangle clip = g.getClipBounds();
            try {
                int offset = text.viewToModel2D(new java.awt.Point(0, clip.y));
                int first = text.getLineOfOffset(Math.max(0, Math.min(offset, text.getDocument().getLength())));
                int last = text.getLineCount() - 1;
                for (int line = first; line <= last; line++) {
                    Rectangle r = text.modelToView2D(text.getLineStartOffset(line)).getBounds();
                    if (r.y > clip.y + clip.height) break;
                    String number = String.valueOf(line + 1);
                    g.drawString(number, getWidth() - 8 - fm.stringWidth(number), r.y + fm.getAscent());
                }
            } catch (BadLocationException ignored) { }
        }
    }
}
