// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.System;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Data types that come with the function blocks ({@code <types>} of a block in GUnits.xml or in the user
 * library, e.g. {@code TRG typedef { clk: byte; trig: byte; Q: byte; }}).
 *
 * <p>The build puts the types of the blocks that the program uses into the .Types section. A variable of such
 * a type that is declared by hand in the Vars window ({@code t1: TRG;}) is an error when the block is not in the
 * program: the type is unknown. So the types of all blocks are put into the types of the project
 * ({@code Project.DataTypes}) when the project is opened, and the build adds the ones that are still missing.
 *
 * <p>Only a type that the text does not declare yet is added, so the text that the user wrote or edited is never
 * changed, and calling it again changes nothing.
 */
public final class UnitTypes {

    private UnitTypes() {}

    /** {@code Name typedef} - the start of a declaration (a dot before the name is a field, not a type). */
    private static final Pattern DECL = Pattern.compile("(?<![\\w.])([A-Za-z_]\\w*)\\s+typedef\\b");

    /** One declaration of a type: its name and its whole text, from the name to the closing brace. */
    private static final class Decl {
        final String name;
        final String text;

        Decl(String name, String text) {
            this.name = name;
            this.text = text;
        }
    }

    /** Names of the types that the text declares. */
    public static Set<String> declaredNames(String types) {
        Set<String> names = new LinkedHashSet<>();
        for (Decl d : declarations(types)) names.add(d.name);
        return names;
    }

    /**
     * The types of the project plus every type of the blocks that is not declared there yet.
     *
     * @param projectTypes  the types of the project ({@code Project.DataTypes}), may be null
     * @param blockTypeTexts the {@code types} texts of the blocks, in the order of priority (the first declaration
     *                       of a name wins); null and blank texts are skipped
     * @return the text to use; it is {@code projectTypes} itself (not null) when there is nothing to add
     */
    public static String merge(String projectTypes, List<String> blockTypeTexts) {
        String base = projectTypes == null ? "" : projectTypes;
        if (blockTypeTexts == null || blockTypeTexts.isEmpty()) return base;

        Set<String> known = declaredNames(base);
        StringBuilder add = new StringBuilder();
        for (String text : blockTypeTexts) {
            for (Decl d : declarations(text)) {
                if (known.add(d.name)) {
                    if (add.length() > 0) add.append('\n');
                    add.append(d.text);
                }
            }
        }
        if (add.length() == 0) return base;

        StringBuilder out = new StringBuilder(base);
        if (out.length() > 0 && out.charAt(out.length() - 1) != '\n') out.append('\n');
        if (out.length() > 0) out.append('\n');
        out.append(add).append('\n');
        return out.toString();
    }

    /** The declarations of a text, in order: {@code Name typedef { ... }} with the braces matched (they may nest). */
    private static List<Decl> declarations(String text) {
        List<Decl> list = new ArrayList<>();
        if (text == null || text.isBlank()) return list;

        Matcher m = DECL.matcher(text);
        int from = 0;
        while (from < text.length() && m.find(from)) {
            int start = m.start();
            int open = text.indexOf('{', m.end());
            if (open < 0) break;                                   // a declaration without a body: nothing to copy
            int depth = 0, end = -1;
            for (int i = open; i < text.length(); i++) {
                char c = text.charAt(i);
                if (c == '{') depth++;
                else if (c == '}' && --depth == 0) { end = i + 1; break; }
            }
            if (end < 0) end = text.length();                      // the closing brace is missing: take the rest
            list.add(new Decl(m.group(1), text.substring(start, end)));
            from = end;
        }
        return list;
    }
}
