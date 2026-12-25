// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.LinkUtil;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/**
 * Collects text (device printf) arriving in chunks and, after a pause of
 * {@code idleMs}, emits it as one formatted record with a timestamp.
 * This used to be done by a javax.swing.Timer inside ComPortPanel.
 *
 * Output modes:
 *  - a packet starting with "%s" (or containing "%clear_") is printed as text
 *    (non-printable bytes are shown as \\xHH);
 *  - any other packet is raw bytes: "RAW: 41 42 0A ...", even if it
 *    consists only of printable characters (message.message may be a byte array).
 */
final class UartTextCollector implements AutoCloseable {

    /** Formatting result: clear the console and/or print text. */
    record Output(boolean clear, String text) {
    }

    private final Consumer<Output> sink;
    private final long idleMs;
    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "uart-text");
        t.setDaemon(true);
        return t;
    });

    private final Object lock = new Object();
    private final ByteArrayOutputStream buffer = new ByteArrayOutputStream();
    private ScheduledFuture<?> pending;

    private final DateTimeFormatter dtf = DateTimeFormatter.ofPattern("HH:mm:ss.SSS");
    private LocalTime lastMessageTime;     // only from the scheduler thread

    UartTextCollector(Consumer<Output> sink, long idleMs) {
        this.sink = sink;
        this.idleMs = idleMs;
    }

    void accept(byte[] data)
    {
        synchronized (lock) {
            buffer.write(data, 0, data.length);
            if (pending != null) {
                pending.cancel(false);
            }
            pending = scheduler.schedule(this::flush, idleMs, TimeUnit.MILLISECONDS);
        }
    }

    private void flush()
    {
        byte[] data;
        synchronized (lock) {
            if (buffer.size() == 0) {
                return;
            }
            data = buffer.toByteArray();
            buffer.reset();
        }
        Output o = format(data, LocalTime.now());
        if (o != null) {
            sink.accept(o);
        }
    }

    /** null means there is nothing to print. */
    Output format(byte[] data, LocalTime now) {
        String output;
        boolean clear = false;

        boolean printable = isPrintableText(data);
        boolean asText = startsWithPercentS(data) || containsClear(data);

        if (asText) {
            String raw = printable
                    ? new String(data, StandardCharsets.UTF_8)
                    : decodeLossless(data);

            raw = raw.replace("\\n", "\n")
                     .replace("\r\n", "\n")
                     .replace("\r", "\n");

            if (raw.contains("%clear_")) {
                clear = true;
                raw = raw.replace("%clear_", "");
            }

            raw = raw.replace("%s ", "").replace("%s", "");

            raw = raw.replaceAll("(?m)\n[ \t]*(?=\n)", "")
                     .replaceAll("(?m)[ \t]+$", "")
                     .strip();
            output = raw;
        } else {
            StringBuilder hex = new StringBuilder("RAW:");
            for (byte b : data) {
                hex.append(String.format(" %02X", b & 0xFF));
            }
            output = hex.toString();
        }

        if (output.isEmpty()) {
            return clear ? new Output(true, "") : null;
        }

        String timeStr = now.format(dtf);
        String deltaStr = "";
        if (lastMessageTime != null) {
            deltaStr = "[+" + Duration.between(lastMessageTime, now).toMillis() + "ms]";
        }
        lastMessageTime = now;

        String line = output.contains("\n")
                ? "RX[" + timeStr + "]" + deltaStr + ":\n" + output
                : "RX:" + output + "[" + timeStr + "]" + deltaStr;
        return new Output(clear, line);
    }

    /** A packet starting with the "%s" marker is a text message. */
    static boolean startsWithPercentS(byte[] data) {
        return data.length >= 2 && data[0] == '%' && data[1] == 's';
    }

    /** The console clear command "%clear_" is also textual. */
    static boolean containsClear(byte[] data) {
        byte[] key = "%clear_".getBytes(StandardCharsets.US_ASCII);
        outer:
        for (int i = 0; i + key.length <= data.length; i++) {
            for (int j = 0; j < key.length; j++) {
                if (data[i + j] != key[j]) {
                    continue outer;
                }
            }
            return true;
        }
        return false;
    }

    private static boolean isTextByte(int c) {
        return (c >= 0x20 && c <= 0x7E) || c == 0x09 || c == 0x0A || c == 0x0D;
    }

    /** Printable ASCII as is, other bytes as \\xHH (no data loss). */
    private static String decodeLossless(byte[] data) {
        StringBuilder sb = new StringBuilder(data.length);
        for (byte value : data) {
            int c = value & 0xFF;
            if (isTextByte(c)) {
                sb.append((char) c);
            } else {
                sb.append(String.format("\\x%02X", c));
            }
        }
        return sb.toString();
    }

    static boolean isPrintableText(byte[] data) {
        if (data.length == 0) {
            return false;
        }
        for (byte value : data) {
            if (!isTextByte(value & 0xFF)) {
                return false;
            }
        }
        return true;
    }

    @Override
    public void close() {
        scheduler.shutdownNow();
    }
}