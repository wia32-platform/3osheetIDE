// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.Childwindows.BuildDialogs;

import javax.swing.*;
import java.awt.*;

public class RtosSettingsDialog extends JDialog {

    private JTextField timerField;
    private JButton okButton;
    private JButton cancelButton;
    private boolean confirmed = false;
    private int timerPeriod = 1;

    public RtosSettingsDialog(JDialog parent, int currentPeriod) {
        super(parent, "RTOS Settings", true);
        this.timerPeriod = currentPeriod;
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setSize(280, 140);
        setLocationRelativeTo(parent);
        setLayout(new BorderLayout(10, 10));

        JPanel contentPanel = new JPanel(new GridBagLayout());
        contentPanel.setBorder(BorderFactory.createEmptyBorder(15, 15, 15, 15));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(5, 5, 5, 5);
        gbc.anchor = GridBagConstraints.WEST;

        gbc.gridx = 0; gbc.gridy = 0;
        contentPanel.add(new JLabel("Timer (ms):"), gbc);

        gbc.gridx = 1;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;
        timerField = new JTextField(String.valueOf(currentPeriod), 8);
        contentPanel.add(timerField, gbc);

        add(contentPanel, BorderLayout.CENTER);

        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        okButton = new JButton("OK");
        cancelButton = new JButton("Cancel");
        buttonPanel.add(okButton);
        buttonPanel.add(cancelButton);
        add(buttonPanel, BorderLayout.SOUTH);

        okButton.addActionListener(e -> {
            try {
                timerPeriod = Integer.parseInt(timerField.getText().trim());
                confirmed = true;
                dispose();
            } catch (NumberFormatException ex) {
                JOptionPane.showMessageDialog(this, "Please enter a valid integer.", "Error", JOptionPane.ERROR_MESSAGE);
            }
        });
        cancelButton.addActionListener(e -> dispose());
    }

    public boolean isConfirmed() { return confirmed; }
    public int getTimerPeriod() { return timerPeriod; }
}