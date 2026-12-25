// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.System.StartOpenSystem;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.ArrayList;
import java.util.List;

/**
 * The target device: everything that depends on the microcontroller / board and not on the
 * operating system. Loaded from a separate XML file (see {@link TargetXml}, {@link Targets}).
 *
 * <ul>
 *   <li>{@code types}   - data types of the device (e.g. the list of its inputs and outputs);
 *                         put in front of the OS types;</li>
 *   <li>{@code objects} - physical addresses of the I/O registers
 *                         (e.g. {@code system.IOA_phy = 0x50000014;}); put after the OS objects;</li>
 *   <li>{@code slots}   - named pieces of text that the OS asks for with {@code @@NAME@@}
 *                         (fields of the {@code System} type, I/O macros, the input and the
 *                         output scan); see {@link Targets#link}.</li>
 * </ul>
 * All texts are plain assembler/declaration source. An absent part is {@code null}.
 */
public class Target {
    public String Name;
    /** Microcontroller, e.g. STM32G030C8T6. */
    public String Device;
    /** CPU core, e.g. Cortex-M0+. Informational. */
    public String Core;
    public double Version;
    public String Description;

    public String types;
    public String objects;
    /** Slot name -> text. */
    public final Map<String, String> slots = new LinkedHashMap<>();
    /** Explicit global I/O declarations stored as direct XML elements (I_V, Q_V, IA_V, QA_V). */
    public final List<IoDeclaration> ioDeclarations = new ArrayList<>();

    public static final class IoDeclaration {
        public final String category;
        public final String declaration;
        public IoDeclaration(String category, String declaration) {
            this.category = category;
            this.declaration = declaration;
        }
    }

    public Target() {}

    @Override
    public String toString() {
        return Name == null ? "(unnamed target)" : Name;
    }
}
