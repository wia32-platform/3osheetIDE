// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.LinkUtil;

import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.function.LongSupplier;

/**
 * Protocol for talking to the STM32 bootloader: flashing, reading and writing memory.
 *
 * No Swing. All operations are BLOCKING and meant to be called from ONE I/O
 * thread (provided by {@link DeviceController}), so no separate
 * ioLock is needed. {@link #onBytes} is called from the port driver thread.
 */
final class DeviceLink {

    /** Events that the parser queues during an exchange. */
    sealed interface Rx {
        record Response(int type, int code) implements Rx {
            boolean isAck() {
                return type == (PacketService.RSP_ACK & 0xFF);
            }

            boolean isNack() {
                return type == (PacketService.RSP_NACK & 0xFF);
            }
        }

        record Data(byte[] frame) implements Rx {
        }
    }

    private final SerialTransport transport;
    private final Consumer<String> log;
    private final Consumer<byte[]> textSink;
    private final FrameParser parser;
    private final LongSupplier clockNs;

    private final BlockingQueue<Rx> rx = new LinkedBlockingQueue<>();
    /** true: a request-response exchange is running; the caller awaits ACK/NACK and data frames. */
    private volatile boolean exchangeActive;

    DeviceLink(SerialTransport transport, Consumer<String> log, Consumer<byte[]> textSink) {
        this(transport, log, textSink, System::nanoTime);
    }

    DeviceLink(SerialTransport transport, Consumer<String> log, Consumer<byte[]> textSink,
               LongSupplier clockNs) {
        this.transport = transport;
        this.log = log;
        this.textSink = textSink;
        this.clockNs = clockNs;
        this.parser = new FrameParser(new FrameParser.Listener() {
            @Override
            public void onResponse(int type, int code) {
                if (exchangeActive) {
                    rx.offer(new Rx.Response(type, code));
                } else {
                    DeviceLink.this.log.accept("RX " + (type == (PacketService.RSP_ACK & 0xFF)
                            ? "ACK" : "NACK, code " + code));
                }
            }

            @Override
            public void onDataFrame(byte[] frame) {
                if (exchangeActive) {
                    rx.offer(new Rx.Data(frame));
                }
            }

            @Override
            public void onText(byte[] data) {
                DeviceLink.this.textSink.accept(data);
            }
        }, clockNs);
    }

    /** Entry point for {@link SerialTransport.Listener#onBytes}. */
    void onBytes(byte[] data, int len) {
        parser.feed(data, len);
    }

    boolean isOpen() {
        return transport.isOpen();
    }

    // ------------------------------------------------------------ Program

    /** Flashes an image: META frame, then packets with retries on CRC errors. */
    boolean program(byte[] image, int roEnd, int ramNeed) throws InterruptedException {
        exchangeActive = true;
        try {
            List<byte[]> packets = PacketService.preparePackets(image, PacketService.OP_PROGRAM);
            log.accept("TX Upload [PROGRAM] packets=" + packets.size());

            if (!sendProgramMeta(image.length, roEnd, ramNeed)) {
                return false;
            }

            int idx = 0;
            for (byte[] packet : packets) {
                idx++;
                boolean isLast = packet[5] == (byte) 0xFF && packet[6] == (byte) 0xFF
                        && packet[7] == (byte) 0xFF && packet[8] == (byte) 0xFF;

                int timeoutMs = isLast ? 10000 : 2000;
                int maxTries = isLast ? 1 : 3;

                boolean ok = false;
                for (int attempt = 1; attempt <= maxTries && !ok; attempt++) {
                    Rx.Response rsp = exchange(packet, timeoutMs);
                    if (rsp == null) {
                        log.accept("WARN: no response, packet " + idx + ", attempt " + attempt);
                    } else if (rsp.isAck()) {
                        ok = true;
                    } else if (rsp.code() == PacketService.ERR_CRC) {
                        log.accept("WARN: NACK CRC, packet " + idx + ", attempt " + attempt);
                    } else {
                        log.accept("ERROR: NACK " + PacketService.errorName(rsp.code()) + " on packet " + idx);
                        return false;
                    }
                }
                if (!ok) {
                    log.accept("ERROR: packet " + idx + " failed");
                    return false;
                }
                if (idx % 20 == 0 && !isLast) {
                    log.accept("TX " + idx + "/" + packets.size());
                }
            }
            log.accept("Upload finished successfully");
            return true;
        } finally {
            exchangeActive = false;
        }
    }

    /** Metadata of the only format: size, Flash/RAM boundary and required RAM. */
    private boolean sendProgramMeta(int imageSize, int roEnd, int ramNeed) throws InterruptedException {
        byte[] meta = PacketService.buildProgramMetaPacket(imageSize, roEnd, ramNeed);
        log.accept("TX META: image=" + imageSize + ", ro_end=" + roEnd + ", ram_need=" + ramNeed);

        final int maxTries = 3;
        for (int attempt = 1; attempt <= maxTries; attempt++) {
            Rx.Response rsp = exchange(meta, 2000);
            if (rsp == null) {
                log.accept("WARN: no response to META, attempt " + attempt);
            } else if (rsp.isAck()) {
                return true;
            } else if (rsp.code() == PacketService.ERR_CRC) {
                log.accept("WARN: NACK CRC on META, attempt " + attempt);
            } else if (rsp.code() == PacketService.ERR_RANGE) {
                log.accept("ERROR: device rejected image size " + imageSize
                        + " (NACK " + PacketService.errorName(rsp.code()) + ")");
                return false;
            } else if (rsp.code() == PacketService.ERR_OPCODE) {
                log.accept("ERROR: device does not know META frame - "
                        + "update STM32 firmware (loader without OP_PROGRAM_META)");
                return false;
            } else {
                log.accept("ERROR: NACK " + PacketService.errorName(rsp.code()) + " on META");
                return false;
            }
        }
        log.accept("ERROR: META failed");
        return false;
    }

    // ------------------------------------------------------------ Erase

    /**
     * Erases the program from device Flash (OP_ERASE). Blocks until ACK/NACK.
     * Erasing is idempotent, so on no response or NACK CRC the frame is safely repeated.
     * The device halts while erasing Flash, so the response timeout is long.
     *
     * @return true if the device replied ACK
     */
    boolean eraseProgram() throws InterruptedException {
        if (!transport.isOpen()) {
            log.accept("ERROR: COM port is not connected");
            return false;
        }
        byte[] pkt = PacketService.buildErasePacket();
        log.accept("TX ERASE [program]");

        exchangeActive = true;
        try {
            final int maxTries = 3;
            for (int attempt = 1; attempt <= maxTries; attempt++) {
                Rx.Response rsp = exchange(pkt, 10000);
                if (rsp == null) {
                    log.accept("WARN: no response to ERASE, attempt " + attempt);
                } else if (rsp.isAck()) {
                    log.accept("Program erased from device Flash");
                    return true;
                } else if (rsp.code() == PacketService.ERR_CRC) {
                    log.accept("WARN: NACK CRC on ERASE, attempt " + attempt);
                } else if (rsp.code() == PacketService.ERR_OPCODE) {
                    log.accept("ERROR: device does not know ERASE command - update STM32 firmware");
                    return false;
                } else {
                    log.accept("ERROR: NACK " + PacketService.errorName(rsp.code()) + " on ERASE");
                    return false;
                }
            }
            log.accept("ERROR: ERASE failed");
            return false;
        } finally {
            exchangeActive = false;
        }
    }

    // ------------------------------------------------------------ Read

    /**
     * Reads memory [start, end) with a single OP_REQ_VAR request.
     *
     * @return image of length end-start, or null on error/timeout
     */
    byte[] readRange(int start, int end) throws InterruptedException {
        if (start < 0 || end <= start) {
            log.accept("ERROR: bad address range " + start + ".." + end);
            return null;
        }
        final int total = end - start;
        final byte[] image = new byte[total];
        final boolean[] seen = new boolean[total];
        int got = 0;

        exchangeActive = true;
        try {
            rx.clear();
            byte[] req = PacketService.buildRangePacket(PacketService.OP_REQ_VAR, start, end);
            transport.write(req, req.length);

            long deadline = clockNs.getAsLong() + 1_500_000_000L;       // first frame
            while (got < total) {
                long left = deadline - clockNs.getAsLong();
                Rx ev = left <= 0 ? null : rx.poll(left, TimeUnit.NANOSECONDS);
                if (ev == null) {
                    return null;                                       // timeout
                }
                if (ev instanceof Rx.Response r) {
                    if (r.isNack()) {
                        log.accept("ERROR: NACK " + PacketService.errorName(r.code()) + " on variable request");
                        return null;
                    }
                    continue;                                          // extra ACK, ignore
                }
                byte[] fr = ((Rx.Data) ev).frame();
                if (!PacketService.checkFrameCrc(fr) || fr[0] != PacketService.OP_REQ_VAR) {
                    log.accept("WARN: bad data frame (CRC/opcode)");
                    return null;
                }
                int a = PacketService.getInt(fr, 1);
                int b = PacketService.getInt(fr, 5);
                if (a < start || b > end || b <= a || b - a > PacketService.PAYLOAD_SIZE) {
                    log.accept("WARN: data frame out of range " + a + ".." + b);
                    return null;
                }
                for (int k = a; k < b; k++) {
                    image[k - start] = fr[PacketService.HEADER_SIZE + (k - a)];
                    if (!seen[k - start]) {
                        seen[k - start] = true;
                        got++;
                    }
                }
                deadline = clockNs.getAsLong() + 1_000_000_000L;       // next frame
            }
            return image;
        } finally {
            exchangeActive = false;
        }
    }

    // ------------------------------------------------------------ Write

    /**
     * "Set value at address" (1..53 bytes). Blocks until ACK/NACK (up to ~3 s).
     *
     * @return true if the device replied ACK
     */
    boolean writeMemory(int address, byte[] data) throws InterruptedException {
        if (data == null || data.length == 0 || data.length > PacketService.PAYLOAD_SIZE) {
            log.accept("ERROR: write size must be 1..PAYLOAD_SIZE bytes (" + PacketService.PAYLOAD_SIZE + ")");
            return false;
        }
        if (!transport.isOpen()) {
            log.accept("ERROR: COM port is not connected");
            return false;
        }
        byte[] pkt = PacketService.buildWritePacket(address, data);
        StringBuilder hex = new StringBuilder();
        for (byte b : data) {
            hex.append(String.format("%02X ", b & 0xFF));
        }
        log.accept("TX SET addr=0x" + Integer.toHexString(address).toUpperCase()
                + " n=" + data.length + " data=" + hex.toString().trim());

        exchangeActive = true;
        try {
            for (int attempt = 1; attempt <= 3; attempt++) {
                Rx.Response rsp = exchange(pkt, 1000);
                if (rsp == null) {
                    log.accept("WARN: no response to SET, attempt " + attempt);
                } else if (rsp.isAck()) {
                    log.accept("RX ACK (SET)");
                    return true;
                } else if (rsp.code() == PacketService.ERR_CRC) {
                    log.accept("WARN: NACK CRC on SET, attempt " + attempt);
                } else {
                    log.accept("ERROR: NACK " + PacketService.errorName(rsp.code()) + " on SET");
                    return false;
                }
            }
            log.accept("ERROR: SET failed");
            return false;
        } finally {
            exchangeActive = false;
        }
    }

    // ------------------------------------------------------------ helpers

    /** Sends a frame and waits for ACK/NACK; null means timeout. Data frames are ignored here. */
    private Rx.Response exchange(byte[] packet, int timeoutMs) throws InterruptedException {
        rx.clear();
        transport.write(packet, packet.length);
        long deadline = clockNs.getAsLong() + TimeUnit.MILLISECONDS.toNanos(timeoutMs);
        while (true) {
            long left = deadline - clockNs.getAsLong();
            if (left <= 0) {
                return null;
            }
            Rx ev = rx.poll(left, TimeUnit.NANOSECONDS);
            if (ev == null) {
                return null;
            }
            if (ev instanceof Rx.Response r) {
                return r;
            }
        }
    }
}
