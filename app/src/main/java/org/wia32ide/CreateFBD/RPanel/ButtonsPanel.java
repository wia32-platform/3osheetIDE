// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.CreateFBD.RPanel;

import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import javax.swing.JButton;
import javax.swing.JPanel;
import org.wia32ide.CreateFBD.CreateFBD;

public class ButtonsPanel extends  JPanel{


    private final CreateFBD owner;

    public ButtonsPanel(CreateFBD owner)
    {
        this.owner = owner;
        this.setLayout(new GridLayout(2, 3, 5, 5));
        init();

    }


    private void init()
    {

        this.setLayout(new FlowLayout(FlowLayout.RIGHT));
        this.setPreferredSize(new Dimension(250, 40));
        
        JButton okButton = new JButton("OK");
        JButton cancelButton = new JButton("Cancel");
        okButton.addActionListener(e -> saveAndClose());
        cancelButton.addActionListener(e -> { if (owner != null) owner.dispose(); });
        
        this.add(okButton);
        this.add(cancelButton);
    }
    public void saveAndClose() {
        if (owner != null) owner.save();
    }

    
}
