// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.System.StartOpenSystem;

import java.util.ArrayList;
import java.util.List;

/**
 * The "operating system" part of the generated program: declarations that exist independently
 * of a particular function block. All fields are plain source text; the code generator
 * packs them into the single generated text file as they are.
 *
 * <p>The OS is <em>external</em>: it is not part of {@code GUnits.xml}. Every OS is a separate
 * file in the resource folder {@code /OS/} (listed in {@code /OS/index.txt}), and the one to
 * build with is chosen in the Project Settings and stored in the project file by its {@link #Id}
 * (see {@link OsCatalog}, {@link OsXml}).
 * <ul>
 *   <li>{@code types}     - data type declarations (e.g. {@code TON typedef { En: byte; ... }});</li>
 *   <li>{@code objects}   - declared objects and variables (e.g. {@code system: typesystem; size: dword;});</li>
 *   <li>{@code variables} - the declaration of the data of the OS (e.g. {@code sched: RtSched; system: System;}),
 *                           separate from {@code objects}; it goes into the program before {@code objects} and is shown,
 *                           together with the types, in the Var window;</li>
 *   <li>{@code code}      - OS-level assembler code (preprocessor macros, IO scan, ...),
 *                           inserted into the output between the data section and the program;</li>
 *   <li>{@code InParameter} - the settings of the OS, like the {@code InParameter} of an {@link LD_Unit}
 *                           (see {@link OsParameter}). Project Settings shows a field for each of them when the
 *                           OS is chosen, and the entered values replace {@code argument0}, {@code argument1}, ...
 *                           in the four texts above (see {@link OsCatalog#applyParameters}).</li>
 * </ul>
 * A field that is absent in the XML is {@code null}.
 */
public class OS {
    /**
     * Unique ID of the OS (attribute {@code Id} of the root element). The project stores this ID, not the name or
     * the file name, so the OS can be renamed or its file moved. Two OS files must not have the same ID.
     */
    public String Id;
    /** Name of the OS as the user sees it in Project Settings. */
    public String Name;
    public String Date;
    public double Version;
    public String Description;

    public String types;
    public String objects;
    public String variables;
    public String code;

    /** Settings of the OS; empty when it has none. */
    public List<OsParameter> InParameter = new ArrayList<>();

    public OS() {}

    /** True when the project settings have to show fields for this OS. */
    public boolean hasParameters() {
        return InParameter != null && !InParameter.isEmpty();
    }

    /** True when the OS declares nothing at all (no types, objects, variables and code). */
    public boolean isEmpty() {
        return blank(types) && blank(objects) && blank(variables) && blank(code);
    }

    private static boolean blank(String s) {
        return s == null || s.isBlank();
    }

    @Override
    public String toString() {
        return Name == null ? "(unnamed OS)" : Name;
    }
}
