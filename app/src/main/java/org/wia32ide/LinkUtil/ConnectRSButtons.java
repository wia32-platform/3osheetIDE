// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.LinkUtil;

import javax.swing.JButton;

public class ConnectRSButtons {

    public ConnectRSButtons() {
    }

    public JButton get(String Name, int[] param) {
        JButton button = new JButton(Name);
        
        if (param != null && param.length >= 4) {
            button.setBounds(param[0], param[1], param[2], param[3]);
        }

        if (Name.equals("COMUpdate")) {
            button.setText("COMUpdate"); 
        } 
        else if (Name.equals("Connect")) {
            button.setText("Connect");
        } 
        else if (Name.equals("File")) {
            button.setText("File");
        } 
        else if (Name.equals("Program")) {
            button.setText("Program");
        } 
        else if (Name.equals("PartCode")) {
            button.setText("PartCode");
        } 
        else {
            return null;
        }

        return button;
    }
}
