// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.Childwindows.BuildDialogs;

import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.text.ParseException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSpinner;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;

import org.wia32ide.System.StartOpenSystem.OS;
import org.wia32ide.System.StartOpenSystem.OsParameter;

/**
 * The settings of the OS chosen in the Project Settings: one field for each {@code InParameter} of the OS file
 * (a number, a check box, a list or a text, by the parameter type). The panel is hidden while the OS has no
 * parameters. {@link #values()} gives {@code Name -> text}, which goes to
 * {@code OsCatalog.applyParameters} and replaces {@code argumentN} in the OS text.
 */
public class OsSettingsPanel extends JPanel {

    /** Two parameters in a row: label, field, label, field. */
    private static final int COLUMNS = 2;

    private OS os;
    private final Map<String, Supplier<String>> readers = new LinkedHashMap<>();
    private final Map<String, Runnable> resetters = new LinkedHashMap<>();

    public OsSettingsPanel() {
        super(new GridBagLayout());
        setVisible(false);
    }

    /** True while the panel shows fields. */
    public boolean hasFields() {
        return !readers.isEmpty();
    }

    /**
     * Shows the fields of {@code os}.
     *
     * @param saved the values to put into the fields (Name -> text); a parameter that is missing or whose
     *              value no longer fits (the OS file changed) shows its default
     */
    public void show(OS os, Map<String, String> saved) {
        this.os = os;
        removeAll();
        readers.clear();
        resetters.clear();

        if (os == null || !os.hasParameters()) {
            setVisible(false);
            revalidate();
            repaint();
            return;
        }

        setBorder(BorderFactory.createTitledBorder("OS settings: " + os));
        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(3, 6, 3, 6);
        g.anchor = GridBagConstraints.WEST;

        int i = 0;
        for (OsParameter p : os.InParameter) {
            int row = i / COLUMNS;
            int col = (i % COLUMNS) * 3;

            String shown = p.Default;
            if (saved != null && saved.containsKey(p.Name)) {
                try {
                    shown = p.normalize(saved.get(p.Name));
                } catch (IllegalArgumentException e) {
                    shown = p.Default;
                }
            }

            JLabel label = new JLabel(p.Label);
            JComponent editor = createEditor(p, shown);
            if (p.Hint != null && !p.Hint.isBlank()) {
                label.setToolTipText(p.Hint);
                editor.setToolTipText(p.Hint);
            }

            g.gridy = row;
            g.gridx = col;
            g.weightx = 0;
            g.fill = GridBagConstraints.NONE;
            add(label, g);

            g.gridx = col + 1;
            g.weightx = 1;
            g.fill = GridBagConstraints.HORIZONTAL;
            add(editor, g);

            g.gridx = col + 2;
            g.weightx = 0;
            g.fill = GridBagConstraints.NONE;
            add(new JLabel(p.Unit == null ? "" : p.Unit), g);
            i++;
        }

        JButton reset = new JButton("Defaults");
        reset.setToolTipText("Put the default values of the OS into all fields");
        reset.addActionListener(e -> resetters.values().forEach(Runnable::run));
        g.gridx = 0;
        g.gridy = (i - 1) / COLUMNS + 1;
        g.gridwidth = COLUMNS * 3;
        g.weightx = 0;
        g.fill = GridBagConstraints.NONE;
        g.anchor = GridBagConstraints.EAST;
        add(reset, g);

        setVisible(true);
        revalidate();
        repaint();
    }

    /** The values of the fields: parameter Name -> text that fits the parameter. */
    public Map<String, String> values() {
        Map<String, String> out = new LinkedHashMap<>();
        for (Map.Entry<String, Supplier<String>> e : readers.entrySet()) {
            out.put(e.getKey(), e.getValue().get());
        }
        return out;
    }

    private JComponent createEditor(OsParameter p, String shown) {
        switch (p.Type) {
            case BOOL: {
                JCheckBox box = new JCheckBox("", "1".equals(shown));
                readers.put(p.Name, () -> box.isSelected() ? "1" : "0");
                resetters.put(p.Name, () -> box.setSelected("1".equals(p.Default)));
                return box;
            }
            case CHOICE: {
                JComboBox<OsParameter.Option> combo = new JComboBox<>();
                for (OsParameter.Option o : p.Options) combo.addItem(o);
                selectOption(combo, shown);
                readers.put(p.Name, () -> {
                    OsParameter.Option o = (OsParameter.Option) combo.getSelectedItem();
                    return o == null ? p.Default : o.value;
                });
                resetters.put(p.Name, () -> selectOption(combo, p.Default));
                return combo;
            }
            case TEXT: {
                JTextField field = new JTextField(shown, 12);
                readers.put(p.Name, field::getText);
                resetters.put(p.Name, () -> field.setText(p.Default));
                return field;
            }
            default: {
                long min = p.Min != null ? p.Min : Integer.MIN_VALUE;
                long max = p.Max != null ? p.Max : Integer.MAX_VALUE;
                long start = Long.parseLong(shown);
                JSpinner spinner = new JSpinner(new SpinnerNumberModel(
                        (int) Math.max(min, Math.min(max, start)), (int) min, (int) max, 1));
                spinner.setEditor(new JSpinner.NumberEditor(spinner, "#"));   // 1000, not 1,000
                spinner.setPreferredSize(new java.awt.Dimension(90, spinner.getPreferredSize().height));
                readers.put(p.Name, () -> {
                    try {
                        spinner.commitEdit();           // a number typed but not confirmed yet
                    } catch (ParseException ex) {
                        // text that is not a number: the last good value stays
                    }
                    return String.valueOf(((Number) spinner.getValue()).intValue());
                });
                resetters.put(p.Name, () -> spinner.setValue(Integer.valueOf(p.Default)));
                return spinner;
            }
        }
    }

    private static void selectOption(JComboBox<OsParameter.Option> combo, String value) {
        for (int i = 0; i < combo.getItemCount(); i++) {
            if (combo.getItemAt(i).value.equals(value)) {
                combo.setSelectedIndex(i);
                return;
            }
        }
    }
}
