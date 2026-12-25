// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.CreateFBD;

import javax.swing.*;


import org.wia32ide.System.StartOpenSystem.LD_Unit;
import org.wia32ide.System.StartOpenSystem.ModelXml;

import java.io.IOException;

import java.awt.*;

public class GScriptDialog extends JDialog {
    private String text;
    private JTextArea textArea;
    DrawingPanel drawingpanel;
    StringBuilder sb;
    CreateFBD owner;
    
    
    public GScriptDialog(CreateFBD owner,DrawingPanel drawingpanel,StringBuilder sb) {
        super(owner, "Edit Script", true);

        this.owner = owner;

        this.drawingpanel = drawingpanel;
        this.sb=sb;
        initializeDialog();
    }
    
    private void initializeDialog() {
        setSize(600, 400);
        setLocationRelativeTo(getOwner());
        setLayout(new BorderLayout());
        
        // Text field with scrolling
        textArea = new JTextArea(text, 20, 50);
        textArea.setLineWrap(true);
        textArea.setWrapStyleWord(true);
        textArea.setFont(new Font("Monospaced", Font.PLAIN, 12));

        textArea.setText(sb.toString());
        
        JScrollPane scrollPane = new JScrollPane(textArea);
        scrollPane.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_ALWAYS);
        
        // OK button
        JButton okButton = new JButton("OK");
        okButton.addActionListener(e -> {
            text = textArea.getText().trim();

            try {
                LD_Unit unit = ModelXml.readUnit(text);
                if (unit == null) {
                    JOptionPane.showMessageDialog(
                            this,
                            "The script must contain a valid LD unit.",
                            "Invalid script",
                            JOptionPane.ERROR_MESSAGE);
                    return;
                }

                drawingpanel.figures = unit.lists;
               // owner.updateFiguresList();
                dispose();
            } catch (IOException exception) {
                JOptionPane.showMessageDialog(
                        this,
                        "The script is not valid XML for an LD unit.\n" + exception.getMessage(),
                        "Invalid script",
                        JOptionPane.ERROR_MESSAGE);
            }
        });
        
        // Panel for the button (centered or on the right)
        JPanel bottomPanel = new JPanel(new FlowLayout(FlowLayout.CENTER));
        bottomPanel.add(okButton);
        
        // Add the components
        add(scrollPane, BorderLayout.CENTER);
        add(bottomPanel, BorderLayout.SOUTH);
        
        // Optional: add a title
        JLabel titleLabel = new JLabel("Script Editor", SwingConstants.CENTER);
        titleLabel.setFont(new Font("Arial", Font.BOLD, 14));
        add(titleLabel, BorderLayout.NORTH);
    }
    
    public String getText() {
        return text;
    }
    
    public void setText(String newText) {
        this.text = newText;
        if (textArea != null) {
            textArea.setText(newText);
        }
    }
    
    public void showDialog() {
        setVisible(true);
    }

    

}