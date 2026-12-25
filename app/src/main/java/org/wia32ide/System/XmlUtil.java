// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.System;

import java.io.StringWriter;
import java.util.ArrayList;
import java.util.List;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import javax.xml.transform.OutputKeys;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerException;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

/** Small DOM helpers shared by the XML readers/writers (project files, function block models). */
public final class XmlUtil {

    private XmlUtil() {}

    // ------------------------------------------------------------------ parse

    public static DocumentBuilder newBuilder() throws ParserConfigurationException {
        DocumentBuilderFactory f = DocumentBuilderFactory.newInstance();
        // Input files are untrusted: no DTDs, no external entities (XXE).
        f.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
        f.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        f.setXIncludeAware(false);
        f.setExpandEntityReferences(false);
        return f.newDocumentBuilder();
    }

    public static String attrOrChild(Element e, String name) {
        if (e.hasAttribute(name)) return e.getAttribute(name);
        return childText(e, name);
    }

    public static Element child(Element parent, String name) {
        for (Node n = parent.getFirstChild(); n != null; n = n.getNextSibling()) {
            if (n.getNodeType() == Node.ELEMENT_NODE && name.equals(n.getNodeName())) {
                return (Element) n;
            }
        }
        return null;
    }

    public static List<Element> children(Element parent, String name) {
        List<Element> out = new ArrayList<>();
        NodeList nl = parent.getChildNodes();
        for (int i = 0; i < nl.getLength(); i++) {
            Node n = nl.item(i);
            if (n.getNodeType() == Node.ELEMENT_NODE && name.equals(n.getNodeName())) {
                out.add((Element) n);
            }
        }
        return out;
    }

    /** Text of a child element, or null when the element is absent. */
    public static String childText(Element parent, String name) {
        Element c = child(parent, name);
        return c == null ? null : c.getTextContent();
    }

    /** Reads an int from an attribute or child element; tolerates "12.0". Missing means 0. */
    public static int intVal(Element e, String name) {
        String v = attrOrChild(e, name);
        if (v == null || v.isBlank()) return 0;
        return (int) Math.round(Double.parseDouble(v.strip()));
    }

    /**
     * Reads {@code <wrapper><item>a</item><item>b</item></wrapper>} from {@code parent}.
     * Returns null when the wrapper is absent and an empty array when it is present but empty.
     */
    public static String[] readStrings(Element parent, String wrapper, String item) {
        Element w = child(parent, wrapper);
        if (w == null) return null;
        List<Element> items = children(w, item);
        String[] out = new String[items.size()];
        for (int i = 0; i < out.length; i++) {
            out[i] = items.get(i).getTextContent();
        }
        return out;
    }

    // ------------------------------------------------------------------ write

    public static void setAttr(Element el, String name, String value) {
        if (value != null) el.setAttribute(name, value);
    }

    /** Adds {@code <name>value</name>}; a null value produces no element at all. */
    public static void addText(Document doc, Element parent, String name, String value, boolean cdata) {
        if (value == null) return;
        Element el = doc.createElement(name);
        // CDATA cannot contain "]]>", and XML 1.0 cannot hold most control chars.
        boolean safe = cdata && !value.contains("]]>") && isXmlSafe(value);
        el.appendChild(safe ? doc.createCDATASection(value) : doc.createTextNode(sanitize(value)));
        parent.appendChild(el);
    }

    /** Adds {@code <wrapper><item>..</item>..</wrapper>}; a null array produces no element at all. */
    public static void addStrings(Document doc, Element parent, String wrapper, String item, String[] values) {
        addStrings(doc, parent, wrapper, item, values, true);
    }

    public static void addStrings(Document doc, Element parent, String wrapper, String item, String[] values, boolean cdata) {
        if (values == null) return;
        Element w = doc.createElement(wrapper);
        parent.appendChild(w);
        for (String v : values) {
            addText(doc, w, item, v == null ? "" : v, cdata);
        }
    }

    private static boolean isXmlSafe(String s) {
        return sanitize(s).equals(s);
    }

    /** Drops characters that are illegal in XML 1.0 (keeps tab, LF, CR). */
    public static String sanitize(String s) {
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); ) {
            int cp = s.codePointAt(i);
            i += Character.charCount(cp);
            boolean ok = cp == 0x9 || cp == 0xA || cp == 0xD
                    || (cp >= 0x20 && cp <= 0xD7FF)
                    || (cp >= 0xE000 && cp <= 0xFFFD)
                    || (cp >= 0x10000 && cp <= 0x10FFFF);
            if (ok) sb.appendCodePoint(cp);
        }
        return sb.toString();
    }

    public static String serialize(Document doc) throws TransformerException {
        TransformerFactory tf = TransformerFactory.newInstance();
        tf.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
        tf.setAttribute(XMLConstants.ACCESS_EXTERNAL_STYLESHEET, "");
        Transformer t = tf.newTransformer();
        t.setOutputProperty(OutputKeys.ENCODING, "UTF-8");
        t.setOutputProperty(OutputKeys.INDENT, "yes");
        t.setOutputProperty("{http://xml.apache.org/xslt}indent-amount", "2");
        StringWriter out = new StringWriter();
        t.transform(new DOMSource(doc), new StreamResult(out));
        return restoreAttributeOrder(out.toString());
    }

    private static final java.util.regex.Pattern UNIT_ATTRS = java.util.regex.Pattern.compile(
            "<LD_Unit( Group=\"[^\"]*\")?( Height=\"[^\"]*\")?( Name=\"[^\"]*\")?( Width=\"[^\"]*\")?>");
    private static final java.util.regex.Pattern DIM_ATTRS = java.util.regex.Pattern.compile(
            "<dimension( height=\"[^\"]*\") (width=\"[^\"]*\")\s*/>");

    /**
     * The DOM serializer writes attributes alphabetically; GUnits.xml uses
     * {@code Name Group Width Height} on {@code <LD_Unit>} and {@code width height} on {@code <dimension>}.
     */
    private static String restoreAttributeOrder(String xml) {
        xml = UNIT_ATTRS.matcher(xml).replaceAll(m -> {
            StringBuilder sb = new StringBuilder("<LD_Unit");
            for (int g : new int[] {3, 1, 4, 2}) {
                if (m.group(g) != null) sb.append(m.group(g));
            }
            return java.util.regex.Matcher.quoteReplacement(sb.append('>').toString());
        });
        return DIM_ATTRS.matcher(xml).replaceAll(m ->
                java.util.regex.Matcher.quoteReplacement("<dimension " + m.group(2) + m.group(1) + "/>"));
    }
}
