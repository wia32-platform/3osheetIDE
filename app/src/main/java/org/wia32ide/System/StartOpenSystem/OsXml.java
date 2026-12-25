// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.System.StartOpenSystem;

import java.io.IOException;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import javax.xml.parsers.ParserConfigurationException;
import javax.xml.transform.TransformerException;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.wia32ide.System.XmlUtil;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;

/**
 * Reads and writes one OS file ({@code resources/OS/<Name>.xml}):
 *
 * <pre>
 * &lt;OS Id="os.hybrid" Name="Hybrid" Date="25.10.2026" Version="1"&gt;
 *   &lt;Description&gt;...&lt;/Description&gt;
 *   &lt;InParameter&gt;&lt;p Name="IO_PERIOD_MS" Type="int" Default="5" Min="1" Max="1000" Unit="ms"&gt;I/O period:&lt;/p&gt;&lt;/InParameter&gt;
 *   &lt;types&gt;TON typedef { En: byte; Start: dword; }&lt;/types&gt;
 *   &lt;variables&gt;system: typesystem; size: dword;&lt;/variables&gt;   (declaration of the data of the OS)
 *   &lt;objects&gt;system.size = 4;&lt;/objects&gt;                          (what is set up after the declaration)
 *   &lt;code&gt;IO_Scan_: MOVI R15 0; ...&lt;/code&gt;   (plain assembler text)
 * &lt;/OS&gt;
 * </pre>
 *
 * The same {@code <OS>} element can also stand inside a {@code <Model>} file (old-style files
 * that carry their own OS); {@link ModelXml} uses {@link #fromElement} / {@link #toElement} for it.
 */
public final class OsXml {

    public static final String ROOT = "OS";

    private OsXml() {}

    public static OS read(String xml) throws IOException {
        try {
            Document doc = XmlUtil.newBuilder().parse(new InputSource(new StringReader(xml.strip().replace("\uFEFF", ""))));
            Element root = doc.getDocumentElement();
            if (!ROOT.equals(root.getNodeName())) {
                throw new IOException("Expected root element <" + ROOT + "> but found <" + root.getNodeName() + ">");
            }
            return fromElement(root);
        } catch (SAXException | ParserConfigurationException e) {
            throw new IOException("Invalid OS XML: " + e.getMessage(), e);
        } catch (IllegalArgumentException e) {
            throw new IOException("Invalid OS XML: " + e.getMessage(), e);
        }
    }

    public static String write(OS os) throws IOException {
        try {
            Document doc = XmlUtil.newBuilder().newDocument();
            doc.appendChild(toElement(doc, os != null ? os : new OS()));
            return XmlUtil.serialize(doc);
        } catch (ParserConfigurationException | TransformerException e) {
            throw new IOException("Unable to write OS XML: " + e.getMessage(), e);
        }
    }

    /** An absent element reads as an empty {@link OS}. */
    static OS fromElement(Element e) {
        OS os = new OS();
        if (e == null) return os;
        String id = XmlUtil.attrOrChild(e, "Id");
        os.Id = (id == null || id.isBlank()) ? null : id.strip();
        os.Name = XmlUtil.attrOrChild(e, "Name");
        os.Date = XmlUtil.attrOrChild(e, "Date");
        String version = XmlUtil.attrOrChild(e, "Version");
        os.Version = (version == null || version.isBlank()) ? 0 : Double.parseDouble(version.strip());
        os.Description = XmlUtil.childText(e, "Description");
        // the data of the OS is declared like in a project file: DataTypes / Variables are accepted as well
        os.types = firstText(e, "types", "DataTypes");
        os.objects = XmlUtil.childText(e, "objects");
        os.variables = firstText(e, "variables", "Variables");
        os.code = XmlUtil.childText(e, "code");
        os.InParameter = readParameters(XmlUtil.child(e, "InParameter"));
        return os;
    }

    private static String firstText(Element e, String name, String alias) {
        String text = XmlUtil.childText(e, name);
        return text != null ? text : XmlUtil.childText(e, alias);
    }

    /** {@code <InParameter><p Name=.. Type=..>label</p>...</InParameter>}; an absent element is an empty list. */
    static List<OsParameter> readParameters(Element ip) {
        List<OsParameter> list = new ArrayList<>();
        if (ip == null) return list;
        Set<String> names = new HashSet<>();
        for (Element p : XmlUtil.children(ip, "p")) {
            OsParameter prm = new OsParameter();
            prm.Name = p.getAttribute("Name").strip();
            prm.Label = p.getTextContent() == null ? "" : p.getTextContent().strip();
            prm.Type = OsParameter.Kind.parse(p.getAttribute("Type"));
            prm.parseOptions(p.hasAttribute("Options") ? p.getAttribute("Options") : null);
            if (p.hasAttribute("Default")) prm.Default = p.getAttribute("Default");
            if (p.hasAttribute("Min") && !p.getAttribute("Min").isBlank()) prm.Min = Long.parseLong(p.getAttribute("Min").strip());
            if (p.hasAttribute("Max") && !p.getAttribute("Max").isBlank()) prm.Max = Long.parseLong(p.getAttribute("Max").strip());
            if (p.hasAttribute("Unit")) prm.Unit = p.getAttribute("Unit");
            if (p.hasAttribute("Hint")) prm.Hint = p.getAttribute("Hint");
            prm.check();
            if (!names.add(prm.Name)) {
                throw new IllegalArgumentException("the parameter " + prm.Name + " is declared twice");
            }
            list.add(prm);
        }
        return list;
    }

    static Element parametersToElement(Document doc, List<OsParameter> params) {
        Element ip = doc.createElement("InParameter");
        for (OsParameter prm : params) {
            Element p = doc.createElement("p");
            XmlUtil.setAttr(p, "Name", prm.Name);
            p.setAttribute("Type", prm.Type.xmlName());
            XmlUtil.setAttr(p, "Default", prm.Default);
            if (prm.Min != null) p.setAttribute("Min", String.valueOf(prm.Min));
            if (prm.Max != null) p.setAttribute("Max", String.valueOf(prm.Max));
            XmlUtil.setAttr(p, "Unit", prm.Unit);
            XmlUtil.setAttr(p, "Options", prm.OptionsText);
            XmlUtil.setAttr(p, "Hint", prm.Hint);
            p.setTextContent(prm.Label);
            ip.appendChild(p);
        }
        return ip;
    }

    static Element toElement(Document doc, OS os) {
        Element el = doc.createElement(ROOT);
        XmlUtil.setAttr(el, "Id", os.Id);
        XmlUtil.setAttr(el, "Name", os.Name);
        XmlUtil.setAttr(el, "Date", os.Date);
        if (os.Version != 0) el.setAttribute("Version", os.Version == Math.rint(os.Version)
                ? String.valueOf((long) os.Version) : String.valueOf(os.Version));
        XmlUtil.addText(doc, el, "Description", os.Description, false);
        if (os.hasParameters()) el.appendChild(parametersToElement(doc, os.InParameter));
        XmlUtil.addText(doc, el, "types", os.types, true);
        XmlUtil.addText(doc, el, "variables", os.variables, true);
        XmlUtil.addText(doc, el, "objects", os.objects, true);
        XmlUtil.addText(doc, el, "code", os.code, true);
        return el;
    }
}
