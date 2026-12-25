// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.Childwindows;

import javax.swing.*;

import org.wia32ide.TabButtAction.AddSheet;

import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;

public class SheetDialog extends JDialog {
    private JTextField nameField;
    private JComboBox<String> typeBox;
    private boolean confirmed = false;

    // The constructor takes the parent window (Frame)
    public SheetDialog(Frame parent) {
        super(parent, "Sheet", true); // "Sheet" is the title, true means modal
        initUI();
    }

    private void initUI() {
        setSize(350, 200);
        setLayout(new GridBagLayout());
        setLocationRelativeTo(getOwner()); // Center relative to the parent window

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(10, 10, 10, 10);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        // Name field
        gbc.gridx = 0; gbc.gridy = 0;
        add(new JLabel("Name:"), gbc);

        nameField = new JTextField(15);
        gbc.gridx = 1; gbc.gridy = 0;
        add(nameField, gbc);

        // Type field
        gbc.gridx = 0; gbc.gridy = 1;
        add(new JLabel("Type:"), gbc);

        String[] types = {"LD", "ASM", "ST","SCH"};
        typeBox = new JComboBox<>(types);
        gbc.gridx = 1; gbc.gridy = 1;
        add(typeBox, gbc);

        // OK button
        JButton okButton = new JButton("OK");
        gbc.gridx = 0; gbc.gridy = 2;
        gbc.gridwidth = 2;
        gbc.anchor = GridBagConstraints.CENTER;
        add(okButton, gbc);

        // Button click handler
        okButton.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                if (getInputName().isEmpty()) {
                    JOptionPane.showMessageDialog(SheetDialog.this, 
                            "Please enter a Name", "Warning", JOptionPane.WARNING_MESSAGE);
                } else {
                    confirmed = true; 
                  //  new AddSheet().Edit(nameField.getText().trim(),(String) typeBox.getSelectedItem());

                   new AddSheet().Action(nameField.getText().trim(),(String) typeBox.getSelectedItem());
                    dispose(); 
                }
            }
        });
    }


    public boolean isConfirmed() {
        return confirmed;
    }


    public String getInputName() {
        return nameField.getText().trim();
    }


    public String getInputType() {
        return (String) typeBox.getSelectedItem();
    }
}
