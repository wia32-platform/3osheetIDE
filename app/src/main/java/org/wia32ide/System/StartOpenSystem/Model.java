// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.System.StartOpenSystem;

import java.util.List;

/**
 * Function block model: the set of {@link LD_Unit}s available to the editor.
 * Loaded from {@code GUnits.xml} (see {@link ModelXml}).
 */
public class Model {

    public String Name;
    public String Date;
    public double Version;
    public int Memory;
    public String Description;
    public List<LD_Unit> LD;

    /**
     * The OS written inside the model file. Normally empty: the OS is external (resources/OS) and is
     * chosen in the Project Settings, see {@link OsCatalog}. Only old-style files carry their own.
     */
    public OS OS;

    /** Code that describes the behaviour of the model. */
    public String[] code;

    public Model() {
        LD = List.of();
        OS = new OS();
    }
}
