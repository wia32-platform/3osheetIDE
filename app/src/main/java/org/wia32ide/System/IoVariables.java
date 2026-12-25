// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.System;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Sorts the data of the OS into inputs, outputs and system variables, for the "Global Variables" branch of the
 * project tree.
 *
 * <p>The target file says it itself: the slot {@code SCAN_IN} is the code that reads the device and puts the values
 * into variables of {@code system} (e.g. {@code SDRI R4 system.emodule_.DI;}), and {@code SCAN_OUT} is the code that
 * takes them and writes the device. So the variables that the input scan names are the inputs, and the ones that the
 * output scan names are the outputs. A name of a structure is expanded into its fields. Physical addresses
 * (pointers, {@code ..._phy}) are not variables of the program and are left out.
 */
public final class IoVariables {

    private IoVariables() {}

    /** A variable: its full name ({@code system.emodule_.DI}) and its type. */
    public static final class Var {
        public final String path;
        public final String type;

        Var(String path, String type) {
            this.path = path;
            this.type = type == null ? "" : type;
        }

        @Override
        public String toString() {
            return type.isEmpty() ? path : path + " : " + type;
        }
    }

    public static final class Result {
        public final List<Var> inputs = new ArrayList<>();
        public final List<Var> outputs = new ArrayList<>();
        /** Scalar variables of the OS objects that are neither inputs nor outputs. */
        public final List<Var> system = new ArrayList<>();
    }

    private static final Pattern NAME = Pattern.compile("(?<![\\w.])[A-Za-z_]\\w*(?:\\.[A-Za-z_]\\w*|\\[\\d+\\])+");
    /** Fields of the OS that are its own working data, not something to show to the user. */
    private static final Pattern INTERNAL = Pattern.compile("(?i)(pad|spare|addr\\w*|\\w*ptr|kick|sysSP)");

    /**
     * @param scanIn      the text of the slot SCAN_IN (may be null)
     * @param scanOut     the text of the slot SCAN_OUT (may be null)
     * @param osVariables the variables of the OS as {@link VarCatalog} built them (system, sched, ...)
     */
    public static Result classify(String scanIn, String scanOut, List<VarCatalog.Node> osVariables) {
        Result r = new Result();
        Set<String> used = new LinkedHashSet<>();

        for (String name : names(scanIn)) {
            collect(find(osVariables, name), r.inputs, used);
        }
        for (String name : names(scanOut)) {
            collect(find(osVariables, name), r.outputs, used);
        }

        // the rest: the top-level scalars of every OS object (system.Time, sched.Scans, ...)
        if (osVariables != null) {
            for (VarCatalog.Node obj : osVariables) {
                for (VarCatalog.Node f : obj.children) {
                    if (f.isStruct() || isArray(f.type) || isPointer(f) || INTERNAL.matcher(f.name).matches()) continue;
                    if (used.contains(f.path)) continue;
                    r.system.add(new Var(f.path, f.type));
                }
            }
        }
        return r;
    }

    /** The names {@code object.field...} that the text mentions, in the order of the first mention. */
    static List<String> names(String text) {
        Set<String> out = new LinkedHashSet<>();
        if (text == null) return new ArrayList<>(out);
        String clean = text.replaceAll("(?s)/\\*.*?\\*/", " ").replaceAll("//[^\\n]*", " ");
        Matcher m = NAME.matcher(clean);
        while (m.find()) out.add(m.group());
        return new ArrayList<>(out);
    }

    private static VarCatalog.Node find(List<VarCatalog.Node> nodes, String path) {
        if (nodes == null) return null;
        for (VarCatalog.Node n : nodes) {
            if (n.path.equals(path)) return n;
            if (path.startsWith(n.path + ".") || path.startsWith(n.path + "[")) {
                VarCatalog.Node deeper = find(n.children, path);
                if (deeper != null) return deeper;
            }
        }
        return null;
    }

    /** The variable itself, or the fields of the structure (and of the array elements) when it is one. */
    private static void collect(VarCatalog.Node node, List<Var> into, Set<String> used) {
        if (node == null) return;
        if (node.isStruct()) {
            for (VarCatalog.Node c : node.children) collect(c, into, used);
            return;
        }
        if (isPointer(node) || !used.add(node.path)) return;
        into.add(new Var(node.path, node.type));
    }

    private static boolean isArray(String type) {
        return type != null && type.contains("[");
    }

    private static boolean isPointer(VarCatalog.Node n) {
        return "pointer".equalsIgnoreCase(n.type) || n.name.toLowerCase().endsWith("_phy");
    }
}
