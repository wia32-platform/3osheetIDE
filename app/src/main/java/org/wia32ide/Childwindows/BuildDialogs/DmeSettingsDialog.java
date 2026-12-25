// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.Childwindows.BuildDialogs;

import javax.swing.*;
import java.awt.*;

public class DmeSettingsDialog extends JDialog {

    private JSpinner replicaCountSpinner;
    private JCheckBox signedPlacementCheck;
    private JCheckBox dataDecorrelationCheck;
    private JComboBox<String> hashAlgorithmCombo;
    private JSpinner hashBitsSpinner;
    
    private JButton okButton;
    private JButton cancelButton;
    private boolean confirmed = false;

    public DmeSettingsDialog(JDialog parent, int replicas, boolean signed, boolean decorr, String hashAlgo, int bits) {
        super(parent, "DME Settings", true);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setSize(320, 260);
        setLocationRelativeTo(parent);
        setLayout(new BorderLayout(10, 10));

        JPanel contentPanel = new JPanel(new GridBagLayout());
        contentPanel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(4, 6, 4, 6);
        gbc.anchor = GridBagConstraints.WEST;
        gbc.fill = GridBagConstraints.HORIZONTAL;

        // Replicas
        gbc.gridx = 0; gbc.gridy = 0;
        contentPanel.add(new JLabel("Replicas:"), gbc);
        gbc.gridx = 1;
        replicaCountSpinner = new JSpinner(new SpinnerNumberModel(replicas, 2, 16, 1));
        contentPanel.add(replicaCountSpinner, gbc);

        // Checks
        gbc.gridx = 0; gbc.gridy = 1; gbc.gridwidth = 2;
        signedPlacementCheck = new JCheckBox("Signed placement", signed);
        contentPanel.add(signedPlacementCheck, gbc);

        gbc.gridy = 2;
        dataDecorrelationCheck = new JCheckBox("Data decorrelation", decorr);
        contentPanel.add(dataDecorrelationCheck, gbc);

        // Hash
        gbc.gridy = 3; gbc.gridwidth = 1; gbc.gridx = 0;
        contentPanel.add(new JLabel("Hash:"), gbc);
        gbc.gridx = 1;
        hashAlgorithmCombo = new JComboBox<>(new String[]{"CRC-64", "FNV-1a-64", "xxHash-64", "SipHash-64"});
        hashAlgorithmCombo.setSelectedItem(hashAlgo);
        contentPanel.add(hashAlgorithmCombo, gbc);

        // Bits
        gbc.gridx = 0; gbc.gridy = 4;
        contentPanel.add(new JLabel("Bits:"), gbc);
        gbc.gridx = 1;
        hashBitsSpinner = new JSpinner(new SpinnerNumberModel(bits, 16, 128, 16));
        contentPanel.add(hashBitsSpinner, gbc);

        add(contentPanel, BorderLayout.CENTER);

        // Buttons
        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        okButton = new JButton("OK");
        cancelButton = new JButton("Cancel");
        buttonPanel.add(okButton);
        buttonPanel.add(cancelButton);
        add(buttonPanel, BorderLayout.SOUTH);

        okButton.addActionListener(e -> {
            confirmed = true;
            dispose();
        });
        cancelButton.addActionListener(e -> dispose());
    }

    public boolean isConfirmed() { return confirmed; }
    public int getReplicaCount() { return (int) replicaCountSpinner.getValue(); }
    public boolean isSignedPlacement() { return signedPlacementCheck.isSelected(); }
    public boolean isDataDecorrelation() { return dataDecorrelationCheck.isSelected(); }
    public String getHashAlgorithm() { return (String) hashAlgorithmCombo.getSelectedItem(); }
    public int getHashBits() { return (int) hashBitsSpinner.getValue(); }
}