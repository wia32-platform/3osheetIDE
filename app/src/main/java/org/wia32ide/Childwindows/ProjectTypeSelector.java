// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.Childwindows;

import javax.swing.JComboBox;
import javax.swing.JComponent;

import org.wia32ide.Project.ProjectFactory;

/** Drop-down list for the kind of a new project: LD (ladder diagram) or ASM (assembler). */
public final class ProjectTypeSelector {

    /** One entry of the list; {@link #id} is the value saved in the project (Project.Type). */
    public static final class Kind {
        public final String id;
        public final String label;

        Kind(String id, String label) { this.id = id; this.label = label; }

        @Override public String toString() { return label; }
    }

    public static final Kind LD  = new Kind(ProjectFactory.TYPE_LD,  "LD  -  ladder diagram");
    public static final Kind ASM = new Kind(ProjectFactory.TYPE_ASM, "ASM  -  assembler");

    private final JComboBox<Kind> combo = new JComboBox<>(new Kind[] { LD, ASM });

    public ProjectTypeSelector() {
        combo.setToolTipText("LD: the program is drawn as a ladder diagram. ASM: the program is written in the WIA32 assembler.");
    }

    public JComponent component() { return combo; }

    /** "LD" or "ASM". */
    public String getType() { return ((Kind) combo.getSelectedItem()).id; }

    /** Selects the kind by its id; an unknown id leaves LD. */
    public void setType(String id) {
        combo.setSelectedItem(ProjectFactory.TYPE_ASM.equals(id) ? ASM : LD);
    }

    public boolean isAsm() { return ProjectFactory.TYPE_ASM.equals(getType()); }

    /** Called whenever the user picks another kind. */
    public void onChange(Runnable r) { combo.addActionListener(e -> r.run()); }
}
