// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.System;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;


public final class VarCatalog {


    public static final class Node {
        public final String name;
        public final String type; 
        public final String path;
        public final List<Node> children = new ArrayList<>();

        Node(String name, String type, String path) {
            this.name = name;
            this.type = type;
            this.path = path;
        }

        public boolean isStruct() { return !children.isEmpty(); }

        @Override public String toString() {
            return type == null || type.isEmpty() ? name : name + " : " + type;
        }
    }

    private static final Pattern TYPEDEF =
            Pattern.compile("([A-Za-z_]\\w*)\\s+typedef\\s*\\{([^{}]*)\\}");
    private static final Pattern ARRAY = Pattern.compile("^(.*?)\\s*\\[\\s*(\\d+)\\s*\\]\\s*$");
    private static final int MAX_DEPTH = 8;
    private static final int MAX_ARRAY_EXPAND = 16;

    private VarCatalog() {}

    public static List<Node> build(String dataTypes, String variables) {
        Map<String, List<String[]>> types = parseTypes(dataTypes);
        List<Node> result = new ArrayList<>();
        for (String[] v : parseDeclarations(variables)) {
            result.add(makeNode(v[0], v[1], v[0], types, 0));
        }
        return result;
    }


    private static String stripComments(String s) {
        if (s == null) return "";
        return s.replaceAll("(?s)/\\*.*?\\*/", " ").replaceAll("//[^\\n]*", " ");
    }

    /** Type name -> list of {fieldName, fieldType}. */
    static Map<String, List<String[]>> parseTypes(String text) {
        Map<String, List<String[]>> map = new LinkedHashMap<>();
        Matcher m = TYPEDEF.matcher(stripComments(text));
        while (m.find()) {
            map.put(m.group(1), parseDeclarations(m.group(2)));
        }
        return map;
    }

    /** "a, b: byte; c: Type[4];" -> {a,byte} {b,byte} {c,Type[4]}. */
    static List<String[]> parseDeclarations(String text) {
        List<String[]> out = new ArrayList<>();
        for (String part : stripComments(text).split(";")) {
            String p = part.trim();
            int eq = p.indexOf('=');
            if (eq >= 0) p = p.substring(0, eq).trim();
            int colon = p.indexOf(':');
            if (colon <= 0) continue;
            String type = p.substring(colon + 1).trim();
            for (String name : p.substring(0, colon).split(",")) {
                String n = name.trim();
                if (n.matches("[A-Za-z_]\\w*")) out.add(new String[] { n, type });
            }
        }
        return out;
    }

 
    private static Node makeNode(String name, String type, String path,
                                 Map<String, List<String[]>> types, int depth) {
        Node node = new Node(name, type, path);
        if (depth >= MAX_DEPTH) return node;

        Matcher arr = ARRAY.matcher(type);
        if (arr.matches()) {
            String base = arr.group(1).trim();
            int n = Integer.parseInt(arr.group(2));
            if (types.containsKey(base) && n <= MAX_ARRAY_EXPAND) {
                for (int i = 0; i < n; i++) {
                    String el = "[" + i + "]";
                    node.children.add(makeNode(el, base, path + el, types, depth + 1));
                }
            }
            return node;
        }
        List<String[]> fields = types.get(type);
        if (fields != null) {
            for (String[] f : fields) {
                node.children.add(makeNode(f[0], f[1], path + "." + f[0], types, depth + 1));
            }
        }
        return node;
    }
}