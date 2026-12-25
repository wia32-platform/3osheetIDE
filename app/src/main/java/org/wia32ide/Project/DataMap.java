// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.Project;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.wia32ide.LinkUtil.DebugBuild.Symbol;
import org.wia32ide.System.XmlUtil;

/**
 * Memory map of the last successful build: which variable lives at which address.
 *
 * <pre>
 * &lt;DataMap&gt;
 *   &lt;Hash&gt;3f9a...&lt;/Hash&gt;
 *   &lt;symbols&gt;
 *     &lt;symbol name="Br1" type="byte" address="536870912" size="1"/&gt;
 *   &lt;/symbols&gt;
 * &lt;/DataMap&gt;
 * </pre>
 *
 * The hash is SHA-256 over the layout only (name, type, address, size of every symbol, sorted),
 * never over live values. A recompile that moves anything in memory gives a different hash, so
 * the hash tells "this map belongs to that memory layout". It is also used on load to reject a
 * map that was edited by hand or damaged.
 */
public final class DataMap {

    public String hash = "";
    public List<Symbol> symbols = new ArrayList<>();

    public DataMap() {}

    /** Builds a map from freshly compiled symbols and computes its hash. */
    public static DataMap of(List<Symbol> symbols) {
        DataMap m = new DataMap();
        if (symbols != null) {
            m.symbols = symbols;
        }
        m.hash = computeHash(m.symbols);
        return m;
    }

    public boolean isEmpty() {
        return symbols == null || symbols.isEmpty();
    }

    /** true when the stored hash matches the symbols (an empty map is always consistent). */
    public boolean isConsistent() {
        if (isEmpty()) return true;
        return hash != null && hash.equalsIgnoreCase(computeHash(symbols));
    }

    // ------------------------------------------------------------------- hash

    public static String computeHash(List<Symbol> symbols) {
        if (symbols == null || symbols.isEmpty()) return "";
        List<String> lines = new ArrayList<>(symbols.size());
        List<Symbol> sorted = new ArrayList<>(symbols);
        // Sort so that the order the compiler printed the symbols in does not matter.
        sorted.sort(Comparator.<Symbol>comparingInt(s -> s.Address)
                .thenComparing(s -> s.complexid == null ? "" : s.complexid));
        for (Symbol s : sorted) {
            lines.add(s.Address + "|" + nz(s.complexid) + "|" + nz(s.Type) + "|" + s.size);
        }
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            md.update(String.join("\n", lines).getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : md.digest()) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e); // SHA-256 is required on every JVM
        }
    }

    private static String nz(String s) {
        return s == null ? "" : s;
    }

    // -------------------------------------------------------------------- xml

    /** Same attribute names and UNNAMED/NONE placeholders as the compiler's *_dump.txt. */
    public static Element toElement(Document doc, DataMap map) {
        DataMap m = map == null ? new DataMap() : map;
        Element root = doc.createElement("DataMap");
        XmlUtil.addText(doc, root, "Hash", m.hash == null ? "" : m.hash, false);

        Element list = doc.createElement("symbols");
        root.appendChild(list);
        for (Symbol s : m.symbols) {
            Element el = doc.createElement("symbol");
            el.setAttribute("name", s.complexid == null ? "UNNAMED" : s.complexid);
            el.setAttribute("type", s.Type == null ? "NONE" : s.Type);
            el.setAttribute("address", String.valueOf(s.Address));
            el.setAttribute("size", String.valueOf(s.size));
            list.appendChild(el);
        }
        return root;
    }

    /**
     * Reads {@code <DataMap>} from the project root. Never throws: a missing, empty, damaged or
     * hash-mismatching map yields an empty one, because wrong addresses are worse than none
     * (the project just has to be compiled again).
     */
    public static DataMap fromParent(Element projectRoot) {
        Element el = XmlUtil.child(projectRoot, "DataMap");
        if (el == null) return new DataMap();

        DataMap m = new DataMap();
        String h = XmlUtil.childText(el, "Hash");
        m.hash = h == null ? "" : h.strip();

        Element list = XmlUtil.child(el, "symbols");
        if (list == null) return new DataMap();
        try {
            for (Element se : XmlUtil.children(list, "symbol")) {
                String name = se.getAttribute("name");
                String type = se.getAttribute("type");
                String sz = se.getAttribute("size");
                int address = Integer.parseInt(se.getAttribute("address").strip());
                int size = sz.isBlank() ? 0 : Integer.parseInt(sz.strip());
                m.symbols.add(new Symbol(address,
                        name.isEmpty() || "UNNAMED".equals(name) ? null : name,
                        type.isEmpty() || "NONE".equals(type) ? null : type,
                        size));
            }
        } catch (NumberFormatException e) {
            System.err.println("DataMap ignored, bad number: " + e.getMessage());
            return new DataMap();
        }

        if (m.hash.isEmpty()) {
            m.hash = computeHash(m.symbols);          // hand-written map without a hash
        } else if (!m.isConsistent()) {
            System.err.println("DataMap ignored: hash does not match the symbols, recompile the project");
            return new DataMap();
        }
        return m;
    }
}
