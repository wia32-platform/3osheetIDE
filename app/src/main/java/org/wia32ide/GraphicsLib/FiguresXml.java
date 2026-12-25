// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.GraphicsLib;

import java.awt.Dimension;
import java.awt.Point;
import java.util.ArrayList;
import java.util.List;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.wia32ide.System.XmlUtil;

/**
 * XML form of a {@link Figures} item, shared by project files and function block models:
 *
 * <pre>
 * &lt;Item Type="RECT" color="#000000"&gt;
 *   &lt;Value&gt;text&lt;/Value&gt;
 *   &lt;xy x="1" y="2"/&gt; &lt;x2y2 x="3" y="4"/&gt; &lt;dimension width="10" height="5"/&gt;
 *   &lt;stroke Stroke="1"/&gt; &lt;fill Fill="1"/&gt;
 *   &lt;polygon&gt;&lt;point x="0" y="0"/&gt;...&lt;/polygon&gt;
 * &lt;/Item&gt;
 * </pre>
 */
public final class FiguresXml {

    public static final String ITEM = "Item";

    private FiguresXml() {}

    // ------------------------------------------------------------------ write

    /** Adds {@code <wrapper><Item/>...</wrapper>} to {@code parent}; a null list adds nothing. */
    public static void addList(Document doc, Element parent, String wrapper, List<Figures> figures) {
        if (figures == null) return;
        Element w = doc.createElement(wrapper);
        parent.appendChild(w);
        for (Figures f : figures) {
            if (f != null) {
                w.appendChild(toElement(doc, f));
            }
        }
    }

    public static Element toElement(Document doc, Figures f) {
        Element el = doc.createElement(ITEM);
        if (f.Type != null) el.setAttribute("Type", f.Type.name());
        XmlUtil.setAttr(el, "color", f.color);
        //XmlUtil.setAttr(el, "FType", f.FType);
        XmlUtil.setAttr(el, "Group", f.Group);
        XmlUtil.setAttr(el, "Block", f.Block);
        XmlUtil.setAttr(el, "BlockArgs", f.BlockArgs);
        XmlUtil.setAttr(el, "Style", f.Style);
        // GUnits.xml layout: a TEXT item has <Tag> (fixed text) and/or <Value> (text substituted at run time);
        // every other item carries an empty <Value/>. Plain text, no CDATA.
        if (f.Tag != null && !f.Tag.isEmpty()) {
            XmlUtil.addText(doc, el, "Tag", f.Tag, false);
        }
        if (f.Value != null && !f.Value.isEmpty()) {
            XmlUtil.addText(doc, el, "Value", f.Value, false);
        } else if (f.Type != FigureType.TEXT) {
            el.appendChild(doc.createElement("Value"));
        }

        if (f.xy != null) el.appendChild(pointElement(doc, "xy", f.xy));
        if (f.x2y2 != null) el.appendChild(pointElement(doc, "x2y2", f.x2y2));
        // TEXT width is computed while drawing; it is not part of the template (as in GUnits.xml)
        if (f.dimension != null && f.Type != FigureType.TEXT) {
            Element d = doc.createElement("dimension");
            d.setAttribute("width", String.valueOf(f.dimension.width));
            d.setAttribute("height", String.valueOf(f.dimension.height));
            el.appendChild(d);
        }
        if (f.stroke != null) {
            Element s = doc.createElement("stroke");
            s.setAttribute("Stroke", String.valueOf(f.stroke.Stroke));
            el.appendChild(s);
        }
        if (f.fill != null) {   // drawing treats any non-null fill as filled, so save it the same way
            Element s = doc.createElement("fill");
            s.setAttribute("Fill", String.valueOf(f.fill.Fill == 0 ? 1 : f.fill.Fill));
            el.appendChild(s);
        }
        if (f.polygon != null) {
            Element poly = doc.createElement("polygon");
            el.appendChild(poly);
            for (Point p : f.polygon) {
                if (p != null) poly.appendChild(pointElement(doc, "point", p));
            }
        }
        return el;
    }

    private static Element pointElement(Document doc, String name, Point p) {
        Element el = doc.createElement(name);
        el.setAttribute("x", String.valueOf(p.x));
        el.setAttribute("y", String.valueOf(p.y));
        return el;
    }

    // ------------------------------------------------------------------- read

    /** Reads the {@code <Item>} children of {@code parent/wrapper}; null when the wrapper is absent. */
    public static List<Figures> readList(Element parent, String wrapper) {
        Element w = XmlUtil.child(parent, wrapper);
        if (w == null) return null;
        List<Figures> out = new ArrayList<>();
        for (Element fe : XmlUtil.children(w, ITEM)) {
            out.add(fromElement(fe));
        }
        return out;
    }

    /** @throws IllegalArgumentException for unknown figure types or malformed numbers */
    public static Figures fromElement(Element fe) {
        Figures f = new Figures();
        String type = XmlUtil.attrOrChild(fe, "Type");
        if (type != null && !type.isBlank()) {
            f.Type = FigureType.valueOf(type.strip());
        }
        f.color = XmlUtil.attrOrChild(fe, "color");
        f.Group = XmlUtil.attrOrChild(fe, "Group");
        f.Block = XmlUtil.attrOrChild(fe, "Block");
        f.BlockArgs = XmlUtil.attrOrChild(fe, "BlockArgs");
        f.Style = XmlUtil.attrOrChild(fe, "Style");
        f.Value = XmlUtil.childText(fe, "Value");
        f.Tag = XmlUtil.attrOrChild(fe, "Tag");

        f.xy = readPoint(XmlUtil.child(fe, "xy"));
        f.x2y2 = readPoint(XmlUtil.child(fe, "x2y2"));

        Element d = XmlUtil.child(fe, "dimension");
        if (d != null) {
            f.dimension = new Dimension(XmlUtil.intVal(d, "width"), XmlUtil.intVal(d, "height"));
        }
        Element s = XmlUtil.child(fe, "stroke");
        if (s != null) f.stroke = new StrokeParam(XmlUtil.intVal(s, "Stroke"));
        Element fl = XmlUtil.child(fe, "fill");
        if (fl != null) f.fill = new FillParam(XmlUtil.intVal(fl, "Fill"));

        Element poly = XmlUtil.child(fe, "polygon");
        if (poly != null) {
            f.polygon = new ArrayList<>();
            for (Element pe : XmlUtil.children(poly, "point")) {
                f.polygon.add(readPoint(pe));
            }
        }
        return f;
    }

    private static Point readPoint(Element e) {
        if (e == null) return null;
        return new Point(XmlUtil.intVal(e, "x"), XmlUtil.intVal(e, "y"));
    }
}
