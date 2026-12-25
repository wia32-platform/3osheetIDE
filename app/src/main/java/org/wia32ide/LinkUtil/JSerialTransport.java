// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.LinkUtil;

import com.fazecast.jSerialComm.SerialPort;
import com.fazecast.jSerialComm.SerialPortDataListener;
import com.fazecast.jSerialComm.SerialPortEvent;

/** {@link SerialTransport} implementation on top of jSerialComm (8N1). */
public final class JSerialTransport implements SerialTransport {

    private final String portName;
    private volatile SerialPort port;

    public JSerialTransport(String portName) {
        this.portName = portName;
    }

    @Override
    public String name() {
        return portName;
    }

    @Override
    public boolean open(int baudRate, Listener listener) {
        SerialPort p = SerialPort.getCommPort(portName);
        p.setBaudRate(baudRate);
        p.setNumDataBits(8);
        p.setNumStopBits(SerialPort.ONE_STOP_BIT);
        p.setParity(SerialPort.NO_PARITY);
        if (!p.openPort()) {
            return false;
        }
        p.addDataListener(new SerialPortDataListener() {
            @Override
            public int getListeningEvents() {
                return SerialPort.LISTENING_EVENT_DATA_AVAILABLE
                        | SerialPort.LISTENING_EVENT_PORT_DISCONNECTED;
            }

            @Override
            public void serialEvent(SerialPortEvent event) {
                int type = event.getEventType();
                if (type == SerialPort.LISTENING_EVENT_PORT_DISCONNECTED) {
                    listener.onPortLost();
                    return;
                }
                if (type != SerialPort.LISTENING_EVENT_DATA_AVAILABLE) {
                    return;
                }
                SerialPort sp = event.getSerialPort();
                int n = sp.bytesAvailable();
                if (n <= 0) {
                    return;
                }
                byte[] buf = new byte[n];
                int got = sp.readBytes(buf, n);
                if (got > 0) {
                    listener.onBytes(buf, got);
                }
            }
        });
        port = p;
        return true;
    }

    @Override
    public boolean isOpen() {
        SerialPort p = port;
        return p != null && p.isOpen();
    }

    @Override
    public int write(byte[] data, int len) {
        SerialPort p = port;
        return p == null ? -1 : p.writeBytes(data, len);
    }

    @Override
    public void close() {
        SerialPort p = port;
        port = null;
        if (p != null) {
            p.removeDataListener();
            p.closePort();
        }
    }
}
