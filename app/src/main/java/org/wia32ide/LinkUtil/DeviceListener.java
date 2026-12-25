// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.LinkUtil;

import java.util.List;

/**
 * Listener of {@link DeviceController} events.
 * IMPORTANT: methods are called from service threads, not the Swing thread;
 * the UI must switch to the EDT itself (SwingUtilities.invokeLater).
 */
public interface DeviceListener {

    /** Line for the console. */
    default void onLog(String line) {
    }

    /** The device sent "%clear_": clear the console. */
    default void onConsoleClear() {
    }

    /** The connection or mode changed (see DeviceController.mode()). */
    default void onStateChanged() {
    }

    /** Symbol values were updated, repaint is possible. */
    default void onVariablesUpdated() {
    }

    /** Result of refreshPorts(). */
    default void onPortsListed(List<ComPortService.PortInfo> ports) {
    }
}
