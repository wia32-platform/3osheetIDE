// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.System.StartOpenSystem;

import java.io.IOException;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.List;

import javax.xml.parsers.ParserConfigurationException;
import javax.xml.transform.TransformerException;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.wia32ide.GraphicsLib.Figures;
import org.wia32ide.GraphicsLib.FiguresXml;
import org.wia32ide.System.XmlUtil;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;

/**
 * Reads and writes the function block model ({@code GUnits.xml}) and single function blocks.
 *
 * <pre>
 * &lt;Model Name="LogicGather" Date="09.07.2025" Version="1" Memory="118784"&gt;
 *   &lt;Description/&gt;
 *   &lt;!-- no &lt;OS&gt; here: the OS is external, see {@link OsCatalog} / {@link OsXml};
 *        an old-style file may still carry one, it is read into {@link Model#OS} --&gt;
 *   &lt;code&gt;&lt;Line&gt;...&lt;/Line&gt;&lt;/code&gt;
 *   &lt;LD&gt;
 *     &lt;LD_Unit Name="MSG" Group="Program" Width="60" Height="70"&gt;
 *       &lt;InParameter&gt;&lt;p&gt;text&lt;/p&gt;&lt;/InParameter&gt;
 *       &lt;types&gt;free text&lt;/types&gt;   (optional, complex blocks only)
 *       &lt;lists&gt;&lt;Item Type="TEXT" color="#ffaa50"&gt;...&lt;/Item&gt;&lt;/lists&gt;
 *       &lt;icon&gt;&lt;Item Type="LINE" ...&gt;...&lt;/Item&gt;&lt;/icon&gt;
 *       &lt;code&gt;&lt;Line&gt;ANDM R0 Variable0;&lt;/Line&gt;&lt;/code&gt;
 *     &lt;/LD_Unit&gt;
 *   &lt;/LD&gt;
 * &lt;/Model&gt;
 * </pre>
 *
 * An absent {@code InputVariables}/{@code RetainVariables}/{@code Variables}/{@code code}
 * element reads as {@code null}; a present but empty one reads as an empty array.
 * An absent {@code OS} element (the normal case: the OS is external) reads as an empty {@link OS};
 * it is written only when the model has one.
 */
public final class ModelXml {

    public static final String MODEL = "Model";
    public static final String UNIT = "LD_Unit";

    private ModelXml() {}

    // ------------------------------------------------------------------- read

    public static Model read(String xml) throws IOException {
        Element root = parseRoot(xml, MODEL);
        try {
            Model m = new Model();
            m.Name = XmlUtil.attrOrChild(root, "Name");
            m.Date = XmlUtil.attrOrChild(root, "Date");
            String version = XmlUtil.attrOrChild(root, "Version");
            m.Version = (version == null || version.isBlank()) ? 0 : Double.parseDouble(version.strip());
            m.Memory = XmlUtil.intVal(root, "Memory");
            m.Description = XmlUtil.childText(root, "Description");
            m.OS = OsXml.fromElement(XmlUtil.child(root, "OS"));
            m.code = XmlUtil.readStrings(root, "code", "Line");

            List<LD_Unit> units = new ArrayList<>();
            Element ld = XmlUtil.child(root, "LD");
            if (ld != null) {
                for (Element ue : XmlUtil.children(ld, UNIT)) {
                    units.add(unitFromElement(ue));
                }
            }
            m.LD = units;
            return m;
        } catch (IllegalArgumentException e) {
            // covers bad numbers and unknown figure types
            throw new IOException("Invalid model XML: " + e.getMessage(), e);
        }
    }

    /** Reads a single {@code <LD_Unit>} document (used by the function block script editor). */
    public static LD_Unit readUnit(String xml) throws IOException {
        Element root = parseRoot(xml, UNIT);
        try {
            return unitFromElement(root);
        } catch (IllegalArgumentException e) {
            throw new IOException("Invalid function block XML: " + e.getMessage(), e);
        }
    }

    private static Element parseRoot(String xml, String expectedRoot) throws IOException {
        try {
            Document doc = XmlUtil.newBuilder().parse(new InputSource(new StringReader(xml.strip())));
            Element root = doc.getDocumentElement();
            if (!expectedRoot.equals(root.getNodeName())) {
                throw new IOException("Expected root element <" + expectedRoot + "> but found <"
                        + root.getNodeName() + ">");
            }
            return root;
        } catch (SAXException | ParserConfigurationException e) {
            throw new IOException("Invalid XML: " + e.getMessage(), e);
        }
    }

    private static LD_Unit unitFromElement(Element ue) {
        LD_Unit u = new LD_Unit();
        u.Name = XmlUtil.attrOrChild(ue, "Name");
        u.Group = XmlUtil.attrOrChild(ue, "Group");
        u.Width = XmlUtil.intVal(ue, "Width");
        u.Height = XmlUtil.intVal(ue, "Height");

        // <InParameter><p/></InParameter> (GUnits.xml); older block-editor files used <Variables><Var/></Variables>
        String[] params = XmlUtil.readStrings(ue, "InParameter", "p");
        if (params == null) params = XmlUtil.readStrings(ue, "Variables", "Var");
        u.InParameter = params;
        u.define = readDefine(ue);
        u.code = readCode(ue);
        u.types = XmlUtil.childText(ue, "types");
        u.initdata = XmlUtil.childText(ue, "initdata");

        List<Figures> lists = FiguresXml.readList(ue, "lists");
        if (lists != null) u.lists = lists;
        List<Figures> icon = FiguresXml.readList(ue, "icon");
        if (icon != null) u.icon = icon;
        return u;
    }


    // ------------------------------------------------------------------ write

    public static String write(Model model) throws IOException {
        try {
            Document doc = XmlUtil.newBuilder().newDocument();
            Element root = doc.createElement(MODEL);
            doc.appendChild(root);

            XmlUtil.setAttr(root, "Name", model.Name);
            XmlUtil.setAttr(root, "Date", model.Date);
            root.setAttribute("Version", formatNumber(model.Version));
            root.setAttribute("Memory", String.valueOf(model.Memory));
            XmlUtil.addText(doc, root, "Description", model.Description, false);
            // the OS is external (resources/OS); an old-style model that carries its own keeps it
            if (model.OS != null && !model.OS.isEmpty()) root.appendChild(OsXml.toElement(doc, model.OS));
            XmlUtil.addStrings(doc, root, "code", "Line", model.code);

            Element ld = doc.createElement("LD");
            root.appendChild(ld);
            if (model.LD != null) {
                for (LD_Unit u : model.LD) {
                    if (u != null) ld.appendChild(unitToElement(doc, u));
                }
            }
            return XmlUtil.serialize(doc);
        } catch (ParserConfigurationException | TransformerException e) {
            throw new IOException("Unable to write model XML: " + e.getMessage(), e);
        }
    }

    /** Writes a single function block as a standalone {@code <LD_Unit>} document. */
    public static String writeUnit(LD_Unit unit) throws IOException {
        try {
            Document doc = XmlUtil.newBuilder().newDocument();
            doc.appendChild(unitToElement(doc, unit));
            return XmlUtil.serialize(doc);
        } catch (ParserConfigurationException | TransformerException e) {
            throw new IOException("Unable to write function block XML: " + e.getMessage(), e);
        }
    }

    private static Element unitToElement(Document doc, LD_Unit u) {
        Element el = doc.createElement(UNIT);
        XmlUtil.setAttr(el, "Name", u.Name);
        XmlUtil.setAttr(el, "Group", u.Group);
        el.setAttribute("Width", String.valueOf(u.Width));
        el.setAttribute("Height", String.valueOf(u.Height));

        // same layout as GUnits.xml: plain text (no CDATA) for <p>, <types> and <Line>
        XmlUtil.addStrings(doc, el, "InParameter", "p", u.InParameter, false);
        XmlUtil.addText(doc, el, "types", u.types, false);
        XmlUtil.addText(doc, el, "initdata", u.initdata, false);
        FiguresXml.addList(doc, el, "lists", u.lists);
        FiguresXml.addList(doc, el, "icon", u.icon);
        // plain text as is (no <Line> wrappers); the whole code is one text node
        if (u.code != null) XmlUtil.addText(doc, el, "code", String.join("\n", u.code), false);
        return el;
    }


        private static String[] readDefine(Element ue) 
    {
        Element c = XmlUtil.child(ue, "define");
        if (c == null) return null;
        String[] lines = XmlUtil.readStrings(ue, "define", "Line");
        if (lines != null && lines.length > 0) return lines;
        String text = c.getTextContent();
        return (text == null || text.isBlank()) ? new String[0] : new String[] { text };
    }


    /**
     * Reads {@code <code>}: new format is plain text (returned as a single element, whole text as is);
     * old files with {@code <Line>} children are still read line by line.
     */
    private static String[] readCode(Element ue) {
        Element c = XmlUtil.child(ue, "code");
        if (c == null) return null;
        String[] lines = XmlUtil.readStrings(ue, "code", "Line");
        if (lines != null && lines.length > 0) return lines;
        String text = c.getTextContent();
        return (text == null || text.isBlank()) ? new String[0] : new String[] { text };
    }


    private static String formatNumber(double d) {
        return d == Math.rint(d) ? String.valueOf((long) d) : String.valueOf(d);
    }
}