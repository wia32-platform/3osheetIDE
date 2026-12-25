// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.LinkUtil;

/**
 * Minimal serial port abstraction: open, write bytes,
 * receive bytes. Knows nothing about Swing or the bootloader protocol,
 * so the protocol can be tested on a fake transport.
 */
public interface SerialTransport {

    /** Receiver of port events. Called from the driver thread, not the Swing thread. */
    interface Listener {
        void onBytes(byte[] data, int len);

        /** The port disappeared (e.g. the USB adapter was unplugged). */
        default void onPortLost() {
        }
    }

    String name();

    boolean open(int baudRate, Listener listener);

    boolean isOpen();

    /** @return number of bytes written, or -1 on error. */
    int write(byte[] data, int len);

    void close();
}
