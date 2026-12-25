// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.System.StartOpenSystem;

import java.io.IOException;
import java.io.StringReader;

import javax.xml.parsers.ParserConfigurationException;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.wia32ide.System.XmlUtil;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;

/**
 * Reads a target device description.
 *
 * <pre>
 * &lt;Target Name="STM32G030C8T6" Device="STM32G030C8T6" Core="Cortex-M0+" Version="1"&gt;
 *   &lt;Description&gt;...&lt;/Description&gt;
 *   &lt;types&gt;EModule_ typedef { DI_0: byte; ... }&lt;/types&gt;
 *   &lt;objects&gt;system.IOA_phy = 0x50000014;&lt;/objects&gt;
 *   &lt;slot Name="SYSTEM_PHY"&gt;IOA_phy: pointer; ...&lt;/slot&gt;
 *   &lt;slot Name="SCAN_IN"&gt;LDRI R3 system.INB_phy; ...&lt;/slot&gt;
 * &lt;/Target&gt;
 * </pre>
 */
public final class TargetXml {

    public static final String ROOT = "Target";

    private TargetXml() {}

    public static Target read(String xml) throws IOException {
        try {
            Document doc = XmlUtil.newBuilder().parse(new InputSource(new StringReader(xml.strip())));
            Element root = doc.getDocumentElement();
            if (!ROOT.equals(root.getNodeName())) {
                throw new IOException("Not a target file: root element is <" + root.getNodeName()
                        + ">, expected <" + ROOT + ">");
            }
            Target t = new Target();
            t.Name = XmlUtil.attrOrChild(root, "Name");
            t.Device = XmlUtil.attrOrChild(root, "Device");
            t.Core = XmlUtil.attrOrChild(root, "Core");
            String version = XmlUtil.attrOrChild(root, "Version");
            t.Version = (version == null || version.isBlank()) ? 0 : Double.parseDouble(version.strip());
            t.Description = XmlUtil.childText(root, "Description");
            t.types = XmlUtil.childText(root, "types");
            t.objects = XmlUtil.childText(root, "objects");
            // These elements are target-level declarations, not slots or OS objects.
            // Keep their text verbatim so symbolic sizes such as [NAN] are still visible.
            org.w3c.dom.NodeList children = root.getChildNodes();
            for (int i = 0; i < children.getLength(); i++) {
                if (!(children.item(i) instanceof Element child)) continue;
                String tag = child.getTagName();
                if ("I_V".equals(tag) || "Q_V".equals(tag) || "IA_V".equals(tag) || "QA_V".equals(tag)) {
                    String declaration = child.getTextContent() == null ? "" : child.getTextContent().strip();
                    if (!declaration.isEmpty()) t.ioDeclarations.add(new Target.IoDeclaration(tag, declaration));
                }
            }
            for (Element slot : XmlUtil.children(root, "slot")) {
                String name = slot.getAttribute("Name");
                if (name == null || name.isBlank()) {
                    throw new IOException("A <slot> without the Name attribute");
                }
                t.slots.put(name.strip(), slot.getTextContent());
            }
            if (t.Name == null || t.Name.isBlank()) {
                throw new IOException("The target has no Name");
            }
            return t;
        } catch (SAXException | ParserConfigurationException | NumberFormatException e) {
            throw new IOException("Invalid target XML: " + e.getMessage(), e);
        }
    }
}
