// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.Project;

import java.io.IOException;
import java.io.StringReader;
import java.util.Base64;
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
 * Reads and writes a {@link Project} as XML.
 *
 * <pre>
 * &lt;Project Version="2" Type="LD" Name="demo"&gt;
 *   &lt;Description&gt;...&lt;/Description&gt;
 *   &lt;Variables&gt;&lt;![CDATA[...]]&gt;&lt;/Variables&gt;
 *   &lt;LibraryPath&gt;libs/my_blocks.xml&lt;/LibraryPath&gt;   (optional, user function block library)
 *   &lt;Target&gt;builtin:STM32G030C8T6&lt;/Target&gt;        (optional, target device: built-in name or file path)
 *   &lt;OS Id="os.hybrid" Name="Hybrid"&gt;                 (the operating system: its unique Id, chosen in the Project Settings)
 *     &lt;Param Name="IO_PERIOD_MS"&gt;5&lt;/Param&gt;       (values of the settings of the OS, optional)
 *   &lt;/OS&gt;
 *   &lt;Tasks&gt;
 *     &lt;Task Name="Main" Type="..."&gt;
 *       &lt;Variables&gt;&lt;![CDATA[...]]&gt;&lt;/Variables&gt;
 *       &lt;Program&gt;&lt;![CDATA[plain program text]]&gt;&lt;/Program&gt;
 *       &lt;lists&gt;
 *         &lt;Item Type="RECT" color="#000000" Value="..."&gt;
 *           &lt;xy x="1" y="2"/&gt; &lt;dimension width="10" height="5"/&gt; ...
 *         &lt;/Item&gt;
 *       &lt;/lists&gt;
 *     &lt;/Task&gt;
 *   &lt;/Tasks&gt;
 *   &lt;DataMap&gt;
 *     &lt;Hash&gt;sha-256 of the layout&lt;/Hash&gt;
 *     &lt;symbols&gt;&lt;symbol name="x" type="byte" address="1" size="1"/&gt;&lt;/symbols&gt;
 *   &lt;/DataMap&gt;
 * &lt;/Project&gt;
 * </pre>
 *
 * Files without the {@code Version} attribute were written by the older
 * Jackson-based code, which stored {@code Program} as Base64; those are still
 * read correctly.
 */
public final class ProjectXml {

    public static final int FORMAT_VERSION = 2;

    private ProjectXml() {}

    // ------------------------------------------------------------------ write

    public static String write(Project project) throws IOException {
        try {
            project.ensureTaskIds();
            Document doc = XmlUtil.newBuilder().newDocument();
            Element root = doc.createElement("Project");
            doc.appendChild(root);

            root.setAttribute("Version", String.valueOf(FORMAT_VERSION));
            XmlUtil.setAttr(root, "Type", project.Type);
            XmlUtil.setAttr(root, "Name", project.Name);
            XmlUtil.addText(doc, root, "Description", project.Description, false);
            XmlUtil.addText(doc, root, "DataTypes", project.DataTypes, true);
            XmlUtil.addText(doc, root, "Variables", project.Variables, true);
            if (project.LibraryPath != null && !project.LibraryPath.isBlank()) {
                XmlUtil.addText(doc, root, "LibraryPath", project.LibraryPath.strip(), false);
            }

            if (project.TargetRef != null && !project.TargetRef.isBlank()) {
                XmlUtil.addText(doc, root, "Target", project.TargetRef.strip(), false);
            }

            if (project.OsId != null && !project.OsId.isBlank()) {
                root.appendChild(osToElement(doc, project));
            }
            if (project.CompilerPath != null && !project.CompilerPath.isBlank()) {
               XmlUtil.addText(doc, root, "CompilerPath", project.CompilerPath.strip(), false);
             }


            Element tasks = doc.createElement("Tasks");
            root.appendChild(tasks);
            if (project.Tasks != null) {
                for (Task task : project.Tasks) {
                    if (task != null) {
                        tasks.appendChild(taskToElement(doc, task));
                    }
                }
            }
            root.appendChild(DataMap.toElement(doc, project.DataMap));
            return XmlUtil.serialize(doc);
        } catch (ParserConfigurationException | TransformerException e) {
            throw new IOException("Unable to write project XML: " + e.getMessage(), e);
        }
    }

    private static Element osToElement(Document doc, Project project) {
        Element el = doc.createElement("OS");
        XmlUtil.setAttr(el, "Id", project.OsId.strip());
        XmlUtil.setAttr(el, "Name", project.OsName);
        if (project.OsParams != null) {
            for (java.util.Map.Entry<String, String> p : project.OsParams.entrySet()) {
                if (p.getKey() == null || p.getKey().isBlank() || p.getValue() == null) continue;
                Element pe = doc.createElement("Param");
                pe.setAttribute("Name", p.getKey());
                pe.setTextContent(p.getValue());
                el.appendChild(pe);
            }
        }
        return el;
    }

    private static Element taskToElement(Document doc, Task task) {
        Element el = doc.createElement("Task");
        XmlUtil.setAttr(el, "Name", task.Name);
        XmlUtil.setAttr(el, "Type", task.Type);
        if (task.Id > 0) XmlUtil.setAttr(el, "Id", String.valueOf(task.Id));
        if (task.Width > 0)  XmlUtil.setAttr(el, "Width",  String.valueOf(task.Width));
        if (task.Height > 0) XmlUtil.setAttr(el, "Height", String.valueOf(task.Height));
        XmlUtil.addText(doc, el, "Variables", task.Variables, true);
        XmlUtil.addText(doc, el, "Program", task.Program, true);

        FiguresXml.addList(doc, el, "lists", task.lists);
        return el;
    }

    // ------------------------------------------------------------------- read

    public static Project read(String xml) throws IOException {
        try {
            Document doc = XmlUtil.newBuilder().parse(new InputSource(new StringReader(xml.strip())));
            Element root = doc.getDocumentElement();
            if (!"Project".equals(root.getNodeName())) {
                throw new IOException("Not a project file: root element is <" + root.getNodeName() + ">");
            }

            // Files from the old Jackson writer have no Version and keep Program in Base64.
            boolean legacy = !root.hasAttribute("Version");

            Project p = new Project();
            // Old files had Type/Name/Description/Variables as child elements, new ones use
            // attributes for Type/Name; accept both.
            p.Type = XmlUtil.attrOrChild(root, "Type");
            p.Name = XmlUtil.attrOrChild(root, "Name");
            p.Description = XmlUtil.childText(root, "Description");
            p.DataTypes  = XmlUtil.childText(root, "DataTypes");
            p.Variables = XmlUtil.childText(root, "Variables");
            String libraryPath = XmlUtil.childText(root, "LibraryPath");
            p.LibraryPath = (libraryPath == null || libraryPath.isBlank()) ? null : libraryPath.strip();

            String compilerPath = XmlUtil.childText(root, "CompilerPath");
            p.CompilerPath = (compilerPath == null || compilerPath.isBlank()) ? null : compilerPath.strip();


            String targetRef = XmlUtil.childText(root, "Target");
            p.TargetRef = (targetRef == null || targetRef.isBlank()) ? null : targetRef.strip();

            Element osEl = XmlUtil.child(root, "OS");
            if (osEl != null) {
                String osId = XmlUtil.attrOrChild(osEl, "Id");
                p.OsId = (osId == null || osId.isBlank()) ? null : osId.strip();
                String osName = osEl.getAttribute("Name");
                p.OsName = (osName == null || osName.isBlank()) ? null : osName.strip();
                for (Element pe : XmlUtil.children(osEl, "Param")) {
                    String key = pe.getAttribute("Name").strip();
                    if (!key.isEmpty()) p.OsParams.put(key, pe.getTextContent() == null ? "" : pe.getTextContent().strip());
                }
            }

            Element tasks = XmlUtil.child(root, "Tasks");
            if (tasks != null) {
                for (Element te : XmlUtil.children(tasks, "Task")) {
                    p.Tasks.add(readTask(te, legacy));
                }
            }
            p.ensureTaskIds();   // old files have no Id: number the tasks in file order
            p.DataMap = DataMap.fromParent(root);
            return p;
        } catch (SAXException | ParserConfigurationException | IllegalArgumentException e) {
            // IllegalArgumentException covers bad numbers and unknown figure types
            throw new IOException("Invalid project XML: " + e.getMessage(), e);
        }
    }

    private static Task readTask(Element te, boolean legacy) {
        Task t = new Task();
        t.Name = XmlUtil.attrOrChild(te, "Name");
        t.Type = XmlUtil.attrOrChild(te, "Type");
        try {
            String id = XmlUtil.attrOrChild(te, "Id");
            t.Id = (id == null || id.isBlank()) ? 0 : Integer.parseInt(id.strip());
        } catch (NumberFormatException e) {
            t.Id = 0;   // reassigned by ensureTaskIds()
        }
        try {
            t.Width = XmlUtil.intVal(te, "Width");
            t.Height = XmlUtil.intVal(te, "Height");
        } catch (NumberFormatException e) {
            t.Width = 0;
            t.Height = 0;
        }
        t.Variables = XmlUtil.childText(te, "Variables");
        String program = XmlUtil.childText(te, "Program");
        t.Program = legacy ? decodeLegacyBase64(program) : program;

        // New files and old Jackson files both use <Item>.
        List<Figures> lists = FiguresXml.readList(te, "lists");
        if (lists != null) {
            t.lists = lists;
        }
        return t;
    }

    private static String decodeLegacyBase64(String s) {
        if (s == null || s.isEmpty()) return s;
        try {
            return new String(Base64.getDecoder().decode(s.strip()), java.nio.charset.StandardCharsets.UTF_8);
        } catch (IllegalArgumentException e) {
            return s; // was not Base64 after all
        }
    }
}
