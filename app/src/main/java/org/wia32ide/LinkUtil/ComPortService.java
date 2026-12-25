// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.LinkUtil;

import com.fazecast.jSerialComm.SerialPort;
import java.util.ArrayList;
import java.util.List;

public class ComPortService {


    public record PortInfo(String name, String description) {
    }


    public static List<PortInfo> listPorts() {
        List<PortInfo> result = new ArrayList<>();
        for (SerialPort port : SerialPort.getCommPorts()) {
            result.add(new PortInfo(port.getSystemPortName(), port.getDescriptivePortName()));
        }
        return result;
    }

    public static void printAvailablePorts() {

        SerialPort[] ports = SerialPort.getCommPorts();


        if (ports.length == 0) {
            return;
        }

    }

    /**
     * Returns an array of port names (e.g. for a drop-down list in the GUI)
     */
    public static String[] getPortNames() {
        SerialPort[] ports = SerialPort.getCommPorts();
        String[] names = new String[ports.length];
        for (int i = 0; i < ports.length; i++) {
            names[i] = ports[i].getSystemPortName();
        }
        return names;
    }
}
