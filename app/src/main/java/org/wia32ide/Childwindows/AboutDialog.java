// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.Childwindows;

import java.awt.BorderLayout;
import java.awt.Desktop;
import java.awt.Dialog;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Frame;
import java.awt.Image;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;

import javax.swing.BorderFactory;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JEditorPane;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTextArea;
import javax.swing.KeyStroke;
import javax.swing.event.HyperlinkEvent;

/** About the program: description, license (AGPL-3.0) and the third-party components. */
public class AboutDialog extends JDialog {

    public static final String PRODUCT = "3o|||sheet";
    public static final String SOURCE_URL = "https://github.com/wia32plc-dot";
    private static final String LICENSE_URL = "https://www.gnu.org/licenses/agpl-3.0.html";
    private static final String LICENSE_RESOURCE = "/licenses/AGPL-3.0.txt";

    public static final int TAB_ABOUT = 0;
    public static final int TAB_LICENSE = 1;
    public static final int TAB_THIRD_PARTY = 2;

    public AboutDialog(Frame owner, int tab) {
        super(owner, "About " + PRODUCT, Dialog.ModalityType.APPLICATION_MODAL);

        JTabbedPane tabs = buildTabs(tab);

        JButton close = new JButton("Close");
        close.addActionListener(e -> dispose());
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        buttons.add(close);

        setLayout(new BorderLayout());
        add(tabs, BorderLayout.CENTER);
        add(buttons, BorderLayout.SOUTH);
        getRootPane().setDefaultButton(close);
        getRootPane().registerKeyboardAction(e -> dispose(), KeyStroke.getKeyStroke("ESCAPE"),
                javax.swing.JComponent.WHEN_IN_FOCUSED_WINDOW);

        setSize(760, 600);
        setMinimumSize(new Dimension(520, 420));
        setLocationRelativeTo(owner);
    }

    /** The tabs of the dialog (separate from the window, so they can be built and checked without a screen). */
    static JTabbedPane buildTabs(int tab) {
        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("About", aboutTab());
        tabs.addTab("License", licenseTab());
        tabs.addTab("Third-party", thirdPartyTab());
        tabs.setSelectedIndex(Math.max(0, Math.min(tab, tabs.getTabCount() - 1)));
        return tabs;
    }

    // ------------------------------------------------------------------------------ About

    private static JPanel aboutTab() {
        JPanel head = new JPanel(new FlowLayout(FlowLayout.LEFT, 14, 10));
        java.net.URL logo = AboutDialog.class.getResource("/logo2.png");
        if (logo != null) {
            Image img = new ImageIcon(logo).getImage().getScaledInstance(64, 64, Image.SCALE_SMOOTH);
            head.add(new JLabel(new ImageIcon(img)));
        }
        JLabel name = new JLabel(PRODUCT);
        name.setFont(name.getFont().deriveFont(Font.BOLD, 24f));
        JLabel subtitle = new JLabel("<html>Development environment for the WIA32 virtual PLC machine<br>"
                + "<span style='color:#666666'>Version: " + version() + "</span></html>");
        JPanel titleBox = new JPanel();
        titleBox.setLayout(new javax.swing.BoxLayout(titleBox, javax.swing.BoxLayout.Y_AXIS));
        titleBox.add(name);
        titleBox.add(subtitle);
        head.add(titleBox);

        String javaInfo = System.getProperty("java.vendor", "") + " " + System.getProperty("java.version", "");

        JEditorPane text = new JEditorPane("text/html",
            "<html><body style='font-family:SansSerif; font-size:12pt; margin:6px'>"
          + "<p>" + PRODUCT + " is an integrated environment for programming controllers that run the WIA32 virtual machine. "
          + "A program is drawn as a <b>ladder diagram</b> (LD) from function blocks or written in the WIA32 <b>assembler</b> (ASM); "
          + "<b>SCH</b> sheets hold the operator screens (HMI). The environment generates the assembler text, builds the program image "
          + "(<tt>.wia</tt>) with the compiler you select, loads it into the controller and shows the variables of the running program.</p>"
          + "<ul>"
          + "<li>Ladder editor with function blocks, variables and scripts; HMI sheets</li>"
          + "<li>Operating system of the target chosen per project: Linear, Scan, RTOS or Hybrid</li>"
          + "<li>Target devices are described by XML files (the STM32G030F6P6 is included)</li>"
          + "<li>Programmer over a serial port: write the image, erase, write memory, online polling of the variables</li>"
          + "</ul>"
          + "<p><b>Copyright &copy; 2026 the " + PRODUCT + " authors.</b></p>"
          + "<p>This program is free software: you can redistribute it and/or modify it under the terms of the "
          + "<b>GNU Affero General Public License</b>, version 3, as published by the Free Software Foundation. "
          + "It is distributed in the hope that it will be useful, but <b>WITHOUT ANY WARRANTY</b>; without even the implied warranty of "
          + "MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. The full text is on the License tab and at "
          + "<a href='" + LICENSE_URL + "'>" + LICENSE_URL + "</a>.</p>"
          + "<p>Source code: <a href='" + SOURCE_URL + "'>" + SOURCE_URL + "</a></p>"
          + "<p style='color:#666666'>Java: " + javaInfo + "</p>"
          + "</body></html>");
        text.setEditable(false);
        text.setCaretPosition(0);
        text.addHyperlinkListener(e -> {
            if (e.getEventType() == HyperlinkEvent.EventType.ACTIVATED) browse(e.getDescription());
        });

        JPanel p = new JPanel(new BorderLayout());
        p.add(head, BorderLayout.NORTH);
        p.add(new JScrollPane(text), BorderLayout.CENTER);
        return p;
    }

    // ------------------------------------------------------------------------------ License

    private static JPanel licenseTab() {
        JTextArea area = new JTextArea(readLicense());
        area.setEditable(false);
        area.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setMargin(new java.awt.Insets(8, 10, 8, 10));
        area.setCaretPosition(0);

        JPanel p = new JPanel(new BorderLayout());
        p.add(new JLabel("  GNU Affero General Public License, version 3 (AGPL-3.0)"), BorderLayout.NORTH);
        p.add(new JScrollPane(area), BorderLayout.CENTER);
        return p;
    }

    private static String readLicense() {
        try (InputStream in = AboutDialog.class.getResourceAsStream(LICENSE_RESOURCE)) {
            if (in != null) return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException ignored) { }
        return "The license text was not found in this build.\nRead it at " + LICENSE_URL;
    }

    // ------------------------------------------------------------------------------ Third-party

    private static JPanel thirdPartyTab() {
        JEditorPane text = new JEditorPane("text/html",
            "<html><body style='font-family:SansSerif; font-size:12pt; margin:6px'>"
          + "<p>" + PRODUCT + " uses the following open-source libraries. Each one stays under its own license.</p>"
          + "<table cellpadding='4' border='0'>"
          + "<tr><td><b>Component</b></td><td><b>Used for</b></td><td><b>License</b></td></tr>"
          + "<tr><td>Jackson (JSON and XML data binding)</td><td>project and device files</td><td>Apache License 2.0</td></tr>"
          + "<tr><td>jSerialComm</td><td>serial port of the programmer</td><td>Apache License 2.0 or LGPL 3.0</td></tr>"
          + "</table>"
          + "<p>These licenses are compatible with the AGPL-3.0 under which " + PRODUCT + " is distributed.</p>"
          + "</body></html>");
        text.setEditable(false);
        text.setCaretPosition(0);
        JPanel p = new JPanel(new BorderLayout());
        p.add(new JScrollPane(text), BorderLayout.CENTER);
        return p;
    }

    // ------------------------------------------------------------------------------ helpers

    /** Version from the jar manifest (Implementation-Version); a development run has none. */
    private static String version() {
        String v = AboutDialog.class.getPackage() == null ? null : AboutDialog.class.getPackage().getImplementationVersion();
        return (v == null || v.isBlank() || "unspecified".equals(v)) ? "development build" : v;
    }

    private static void browse(String url) {
        try {
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                Desktop.getDesktop().browse(URI.create(url));
            }
        } catch (IOException | RuntimeException ignored) { }
    }
}
