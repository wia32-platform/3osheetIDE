// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.LinkUtil;

import java.io.ByteArrayOutputStream;
import java.util.function.LongSupplier;

/**
 * Parser of the incoming byte stream from STM32 (state machine, no threads or Swing).
 *
 * What the device sends:
 *   0x06 code   - ACK (code is the acknowledged opcode / 0)
 *   0x15 code   - NACK (code is the reason, see PacketService.ERR_*)
 *   0x06 0xDD + 64 bytes - data frame (reply to OP_REQ_VAR)
 *   everything else is text (device printf)
 *
 * If a data frame is incomplete and the pause between bytes exceeds
 * {@link #FRAME_GAP_NS}, reception of the frame is dropped.
 */
final class FrameParser {

    interface Listener {
        void onResponse(int type, int code);

        void onDataFrame(byte[] frame);

        void onText(byte[] data);
    }

    static final long FRAME_GAP_NS = 500_000_000L;

    private static final int ACK = PacketService.RSP_ACK & 0xFF;
    private static final int NACK = PacketService.RSP_NACK & 0xFF;

    private final Listener out;
    private final LongSupplier clockNs;
    private final byte[] frame = new byte[PacketService.TOTAL_PACKET_SIZE];
    private final ByteArrayOutputStream text = new ByteArrayOutputStream();

    private int framePos = -1;
    private long frameLastByteNs;
    private boolean waitCode;
    private int pendingType;

    FrameParser(Listener out) {
        this(out, System::nanoTime);
    }

    FrameParser(Listener out, LongSupplier clockNs) {
        this.out = out;
        this.clockNs = clockNs;
    }

    synchronized void reset() {
        framePos = -1;
        waitCode = false;
        text.reset();
    }

    synchronized void feed(byte[] data, int len) {
        text.reset();
        for (int i = 0; i < len; i++) {
            int b = data[i] & 0xFF;

            if (framePos >= 0) {
                long now = clockNs.getAsLong();
                if (now - frameLastByteNs > FRAME_GAP_NS) {
                    framePos = -1;                      // frame cut off, parse the byte as a regular one
                } else {
                    frameLastByteNs = now;
                    frame[framePos++] = (byte) b;
                    if (framePos == frame.length) {
                        out.onDataFrame(frame.clone());
                        framePos = -1;
                    }
                    continue;
                }
            }

            if (waitCode) {
                waitCode = false;
                if (pendingType == ACK && b == PacketService.RSP_DATA_MARKER) {
                    framePos = 0;
                    frameLastByteNs = clockNs.getAsLong();
                } else {
                    out.onResponse(pendingType, b);
                }
            } else if (b == ACK || b == NACK) {
                waitCode = true;
                pendingType = b;
            } else {
                text.write(b);
            }
        }
        if (text.size() > 0) {
            out.onText(text.toByteArray());
        }
    }
}
