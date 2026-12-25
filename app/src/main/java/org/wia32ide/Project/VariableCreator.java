// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.Project;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.wia32ide.System.StartOpenSystem.LD_Unit;

/** Declares the global variables of a block, for the "create" checkbox of the Vars window. */
public final class VariableCreator {

    private static final Pattern NAME = Pattern.compile("[A-Za-z_]\\w*");
    private static final Pattern TYPEDEF = Pattern.compile("(\\w+)\\s+typedef");

    private VariableCreator() {
    }

    /**
     * Returns the declaration lines ("name:type;") for the operands that are new plain names.
     *
     * @param operands  operands of the block, as typed
     * @param dataTypes B / W / R chosen for every operand (empty for blocks without a data type)
     * @param declared  names that exist already (project and operating system)
     */
    public static List<String> declarations(LD_Unit unit, List<String> operands, List<String> dataTypes,
                                            Set<String> declared) {
        List<String> lines = new ArrayList<>();
        List<String> added = new ArrayList<>();
        for (int i = 0; i < operands.size(); i++) {
            String name = operands.get(i) == null ? "" : operands.get(i).trim();
            String type = typeOf(unit, i, i < dataTypes.size() ? dataTypes.get(i) : "");
            if (type == null || !NAME.matcher(name).matches() || declared.contains(name) || added.contains(name)) {
                continue;
            }
            added.add(name);
            lines.add(name + ":" + type + ";");
        }
        return lines;
    }

    /** Type of the variable behind operand {@code index}, or null if the operand is not a variable. */
    static String typeOf(LD_Unit unit, int index, String dataType) {
        if ("View".equals(unit.Group)) {
            return null;                                    // view blocks only show existing variables
        }
        // Blocks with their own data type (TON, CTU, TRG, ...): the first operand is the object.
        if (unit.types != null) {
            Matcher m = TYPEDEF.matcher(unit.types);
            if (m.find()) {
                return index == 0 ? m.group(1) : null;
            }
        }
        // Contacts and coils (LOD, LDN, OTU, SET, RST, ...)
        if ("Binary".equals(unit.Group)) {
            return "byte";
        }
        // Otherwise the type follows from the statements of the code that read or write the operand.
        String code = unit.code == null ? "" : String.join("\n", unit.code);
        Pattern operand = Pattern.compile("\\bargument" + index + "\\b" + (index == 0 ? "|\\bthis\\b" : ""));
        for (String statement : code.split(";")) {
            String s = statement.trim();
            if (!operand.matcher(s).find()) {
                continue;
            }
            if (s.contains("DATA_TYPE%")) {                 // chosen by the user in the window
                return "B".equals(dataType) ? "byte" : "R".equals(dataType) ? "real" : "word";
            }
            Matcher m = Pattern.compile("^(?:LD|SD)([BWR])I?\\s+\\S+\\s+(?:argument" + index + "|this)\\b").matcher(s);
            if (m.find()) {
                return "B".equals(m.group(1)) ? "byte" : "W".equals(m.group(1)) ? "word" : "dword";
            }
            if (s.startsWith("ADDRL") && unit.getInputs()[index].contains("dword")) {
                return "dword";
            }
        }
        return null;                                        // a constant, an offset, a label, an array...
    }
}
