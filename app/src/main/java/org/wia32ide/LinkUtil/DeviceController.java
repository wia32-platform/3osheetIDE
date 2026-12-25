// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.LinkUtil;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;
import java.util.function.Supplier;


public final class DeviceController implements AutoCloseable 
{

    public static final int BAUD_RATE =  19200;
    private static final int FRAME_PAUSE_MS = 30;

    /** Firmware size accepted by the device; 0 means do not check. */
    private static final int DEVICE_PROG_SIZE = 0;
    private static final int ONLINE_MAX_FAILS = 5;
    private static final long TEXT_IDLE_MS  = 100;

    /** What the device is doing now. */
    public enum Mode {
        IDLE,
        STARTING,
        ONLINE,
        UPLOADING
    }

    private final Supplier<List<DebugBuild.Symbol>> symbols;
    private final Supplier<Path> firmwarePath;
    private final Function<String, SerialTransport> transportFactory;
    private final int maxGap;

    private final List<DeviceListener> listeners = new CopyOnWriteArrayList<>();
    private final ScheduledExecutorService io = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "device-io");
        t.setDaemon(true);
        return t;
    });
    private final UartTextCollector text = new UartTextCollector(this::onText, TEXT_IDLE_MS);

    private final Object stateLock = new Object();
    private volatile Mode mode = Mode.IDLE;
    private ScheduledFuture<?> pollTask;          // guarded by stateLock

    // Changed only on the device-io thread:
    private volatile SerialTransport transport;
    private volatile DeviceLink link;
    private int pollFails;
    private volatile int onlinePeriodSeconds = 5;

    /**
     * @param symbols      source of the symbol list (e.g. App.session()::symbols)
     * @param firmwarePath path of the .bin to flash
     */
    public DeviceController(Supplier<List<DebugBuild.Symbol>> symbols, Supplier<Path> firmwarePath) {
        this(symbols, firmwarePath, JSerialTransport::new, SymbolMemory.DEFAULT_MAX_GAP);
    }

    DeviceController(Supplier<List<DebugBuild.Symbol>> symbols, Supplier<Path> firmwarePath,
                     Function<String, SerialTransport> transportFactory, int maxGap) {
        this.symbols = symbols;
        this.firmwarePath = firmwarePath;
        this.transportFactory = transportFactory;
        this.maxGap = maxGap;
    }

    // ------------------------------------------------------------ State / listeners

    public void addListener(DeviceListener l) {
        listeners.add(l);
    }

    public void removeListener(DeviceListener l) {
        listeners.remove(l);
    }

    public Mode mode() {
        return mode;
    }

    public boolean isOnline() {
        return mode == Mode.ONLINE;
    }

    public boolean isConnected() {
        SerialTransport t = transport;
        return t != null && t.isOpen();
    }

    // ------------------------------------------------------------ Commands (non-blocking)

    /** Refreshes the port list; the result goes to {@link DeviceListener#onPortsListed}. */
    public void refreshPorts() {
        submit(() -> {
            log("Update COM ports list...");
            List<ComPortService.PortInfo> ports = ComPortService.listPorts();
            for (ComPortService.PortInfo p : ports) {
                log("Port: " + p.name() + " - " + p.description());
            }
            for (DeviceListener l : listeners) {
                safe(() -> l.onPortsListed(ports));
            }
        });
    }

    public void connect(String portName) {
        submit(() -> {
            ensureConnected(portName);
        });
    }

    /** Stops polling and closes the port. Ignored while flashing. */
    public void disconnect() {
        if (mode == Mode.UPLOADING) {
            log("Cannot disconnect while upload is in progress");
            return;
        }
        stopOnline(true);
        submit(this::doDisconnect);
    }

    /** Flashes the file from the build settings (connects itself if needed). */
    public void program(String portName) {
        synchronized (stateLock) {
            if (mode != Mode.IDLE) {
                return;
            }
            mode = Mode.UPLOADING;
        }
        fireStateChanged();
        submit(() -> {
            try {
                runProgram(portName);
            } finally {
                setMode(Mode.IDLE);
            }
        });
    }

    /**
     * Flashes an arbitrary file (e.g. a third-party .bin without metadata).
     *
     * <ul>
     *   <li>File with the WIA signature: metadata comes from its header, {@code roEnd}/{@code ramNeed} are ignored.</li>
     *   <li>Raw .bin: if {@code roEnd} and {@code ramNeed} are given, they are used;
     *       otherwise the neighboring .meta file is looked up.</li>
     * </ul>
     * If the raw .bin size is not a multiple of 4, the image is padded with 0xFF to a word boundary.
     *
     * @param roEnd   end of the read-only area (Flash) or null; a multiple of 4 after alignment
     * @param ramNeed required amount of RAM or null
     */
    public void programFile(String portName, Path file, Integer roEnd, Integer ramNeed) {
        synchronized (stateLock) {
            if (mode != Mode.IDLE) {
                return;
            }
            mode = Mode.UPLOADING;
        }
        fireStateChanged();
        submit(() -> {
            try {
                runProgram(portName, file, roEnd, ramNeed);
            } finally {
                setMode(Mode.IDLE);
            }
        });
    }

    /**
     * Erases the program (bytecode image) from device Flash. Connects itself if needed.
     * Like flashing, it occupies the device (Mode.UPLOADING): polling and memory writes are unavailable.
     * Call only in IDLE mode (otherwise ignored).
     */
    public void eraseProgram(String portName) {
        synchronized (stateLock) {
            if (mode != Mode.IDLE) {
                return;
            }
            mode = Mode.UPLOADING;
        }
        fireStateChanged();
        submit(() -> {
            try {
                if (!ensureConnected(portName)) {
                    return;
                }
                if (!link.eraseProgram()) {
                    log("Erase failed");
                }
            } catch (InterruptedException ie) {
                Thread.currentThread().interrupt();
            } catch (Exception ex) {
                log("Erase error: " + ex.getMessage());
            } finally {
                setMode(Mode.IDLE);
            }
        });
    }

    /**
     * true if the file is a raw image without metadata: no WIA signature and no neighboring .meta.
     * For such a file the caller must ask for ro_end/ram_need.
     */
    public static boolean needsMetadata(Path file) throws java.io.IOException {
        try (java.io.InputStream in = Files.newInputStream(file)) {
            byte[] head = in.readNBytes(WiaImage.MAGIC.length);
            if (WiaImage.isContainer(head)) {
                return false;
            }
        }
        return !Files.isRegularFile(file.resolveSibling(file.getFileName().toString() + ".meta"));
    }

    /** Sets the polling period (at least 1 s). A running Online session picks it up at once. */
    public void setOnlinePeriod(int seconds) {
        int value = Math.max(1, seconds);
        if (value == onlinePeriodSeconds) {
            return;
        }
        onlinePeriodSeconds = value;
        // Runs on the I/O thread, so no poll is in progress while the task is replaced.
        io.execute(() -> {
            synchronized (stateLock) {
                if (mode == Mode.ONLINE && pollTask != null) {
                    pollTask.cancel(false);
                    pollTask = io.scheduleWithFixedDelay(this::pollOnce, value, value, TimeUnit.SECONDS);
                }
            }
        });
    }

    /** Online/Stop button: starts or stops variable polling. */
    public void toggleOnline(String portName) {
        Mode m = mode;
        if (m == Mode.ONLINE || m == Mode.STARTING) {
            stopOnline(true);
            log("Online stopped");
            return;
        }
        if (m != Mode.IDLE) {
            return;
        }
        if (symbols.get().isEmpty()) {
            log("ERROR: no memory map in the project (build the project first)");
            return;
        }
        synchronized (stateLock) {
            if (mode != Mode.IDLE) {
                return;
            }
            mode = Mode.STARTING;
        }
        fireStateChanged();
        submit(() -> startOnline(portName));
    }

    /**
     * Writes bytes at an address in device memory (1..53 bytes).
     * Does not block the calling thread; the result (ACK = true) is in the returned future.
     */
    public CompletableFuture<Boolean> writeMemory(int address, byte[] data) {
        CompletableFuture<Boolean> result = new CompletableFuture<>();
        if (mode == Mode.UPLOADING) {
            log("ERROR: upload in progress");
            result.complete(false);
            return result;
        }
        if (!isConnected()) {
            log("ERROR: COM port is not connected");
            result.complete(false);
            return result;
        }
        final byte[] copy = data == null ? null : data.clone();
        submit(() -> {
            try {
                DeviceLink l = link;
                result.complete(l != null && l.writeMemory(address, copy));
            } catch (InterruptedException ie) {
                Thread.currentThread().interrupt();
                result.complete(false);
            } catch (Throwable t) {
                log("ERROR: write failed: " + t);
                result.complete(false);
            }
        });
        return result;
    }

    @Override
    public void close() {
        stopOnline(true);
        io.execute(this::doDisconnect);
        io.shutdown();
        text.close();
    }

    // ------------------------------------------------------------ io thread: connection

    private boolean ensureConnected(String portName) {
        if (isConnected()) {
            return true;
        }
        if (portName == null) {
            log("ERROR: COM port is not selected");
            return false;
        }
        SerialTransport t = transportFactory.apply(portName);
        DeviceLink l = new DeviceLink(t, this::log, text::accept);
        boolean opened = t.open(BAUD_RATE, new SerialTransport.Listener() {
            @Override
            public void onBytes(byte[] data, int len) {
                l.onBytes(data, len);
            }

            @Override
            public void onPortLost() {
                submit(() -> handlePortLost(t));
            }
        });
        if (!opened) {
            log("ERROR: Cannot open port " + portName);
            return false;
        }
        transport = t;
        link = l;
        log("Connected to " + portName);
        fireStateChanged();
        return true;
    }

    private void doDisconnect() {
        SerialTransport t = transport;
        transport = null;
        link = null;
        if (t != null) {
            if (t.isOpen()) {
                t.close();
                log("Port disconnected");
            }
            fireStateChanged();
        }
    }

    private void handlePortLost(SerialTransport lost) {
        if (transport != lost) {
            return;
        }
        log("ERROR: COM port lost");
        stopOnline(false);
        lost.close();
        doDisconnect();
    }

    // ------------------------------------------------------------ io thread: program

    /**
     * LEGACY: reads the sidecar of the old compiler. Next to image.bin there is image.bin.meta
     * with ro_end=<decimal|0xHEX> and ram_need=<decimal|0xHEX>.
     * The new compiler writes a single WIA file, and this path is not used.
     */
    private static int[] readImageMetadata(Path bin) throws Exception {
        Path metaFile = bin.resolveSibling(bin.getFileName().toString() + ".meta");
        if (!Files.isRegularFile(metaFile)) {
            throw new IllegalArgumentException("metadata file not found: " + metaFile);
        }
        Integer roEnd = null;
        Integer ramNeed = null;
        for (String raw : Files.readAllLines(metaFile)) {
            String line = raw.replaceFirst("#.*$", "").trim();
            if (line.isEmpty()) continue;
            int eq = line.indexOf('=');
            if (eq <= 0) throw new IllegalArgumentException("bad metadata line: " + raw);
            String key = line.substring(0, eq).trim();
            long value = Long.decode(line.substring(eq + 1).trim());
            if (value < 0 || value > Integer.MAX_VALUE) {
                throw new IllegalArgumentException("value out of range for " + key);
            }
            if ("ro_end".equals(key)) roEnd = (int) value;
            else if ("ram_need".equals(key)) ramNeed = (int) value;
        }
        if (roEnd == null || ramNeed == null || roEnd <= 0 || (roEnd & 3) != 0
                || roEnd > Files.size(bin)) {
            throw new IllegalArgumentException("ro_end must be >0, 4-byte aligned and not exceed image size; ram_need is required");
        }
        return new int[] { roEnd, ramNeed };
    }

    /** Image to flash together with its metadata. */
    private static final class LoadedImage {
        final byte[] image;
        final int roEnd;
        final int ramNeed;

        LoadedImage(byte[] image, int roEnd, int ramNeed) {
            this.image = image;
            this.roEnd = roEnd;
            this.ramNeed = ramNeed;
        }
    }

    /**
     * Reads a firmware file. The main format is a single WIA file (header with ro_end/ram_need
     * + image, see {@link WiaImage}). A file without the WIA signature is an old raw .bin:
     * metadata is taken from the neighboring image.bin.meta.
     */
    private LoadedImage loadImage(Path file, Integer roEndOverride, Integer ramNeedOverride) throws Exception {
        byte[] raw = Files.readAllBytes(file);
        log("File: " + file + ", size=" + raw.length);
        if (raw.length == 0) {
            throw new IllegalArgumentException("file is empty");
        }
        if (WiaImage.isContainer(raw)) {
            WiaImage.Parsed p = WiaImage.parse(raw);
            log("WIA image: binary=" + p.image.length + ", ro_end=" + p.roEnd + ", ram_need=" + p.ramNeed);
            return new LoadedImage(p.image, p.roEnd, p.ramNeed);
        }
        if (roEndOverride != null && ramNeedOverride != null) {
            byte[] image = padToWord(raw);
            int roEnd = roEndOverride;
            if (roEnd <= 0 || (roEnd & 3) != 0 || roEnd > image.length) {
                throw new IllegalArgumentException("ro_end must be >0, 4-byte aligned and not exceed image size ("
                        + image.length + ")");
            }
            if (ramNeedOverride < 0) {
                throw new IllegalArgumentException("ram_need must be >= 0");
            }
            log("Raw .bin: binary=" + image.length + ", ro_end=" + roEnd + ", ram_need=" + ramNeedOverride);
            return new LoadedImage(image, roEnd, ramNeedOverride);
        }
        log("WARN: no WIA header, treating as legacy raw .bin + .meta");
        int[] meta = readImageMetadata(file);
        return new LoadedImage(raw, meta[0], meta[1]);
    }

    /** Pads the image with 0xFF bytes (erased Flash) to a multiple of 4. */
    private byte[] padToWord(byte[] raw) {
        int rem = raw.length & 3;
        if (rem == 0) {
            return raw;
        }
        byte[] padded = java.util.Arrays.copyOf(raw, raw.length + (4 - rem));
        java.util.Arrays.fill(padded, raw.length, padded.length, (byte) 0xFF);
        log("WARN: size " + raw.length + " is not a multiple of 4, padded to " + padded.length + " with 0xFF");
        return padded;
    }

    private void runProgram(String portName) {
        runProgram(portName, firmwarePath.get(), null, null);
    }

    private void runProgram(String portName, Path bin, Integer roEndOverride, Integer ramNeedOverride) {
        final byte[] image;
        final int roEnd;
        final int ramNeed;
        try {
            if (bin == null || !Files.exists(bin)) {
                log("ERROR: file not found: " + bin + (roEndOverride == null ? " (build the project first)" : ""));
                return;
            }
            LoadedImage li = loadImage(bin, roEndOverride, ramNeedOverride);
            image = li.image;
            roEnd = li.roEnd;
            ramNeed = li.ramNeed;
        } catch (Exception ex) {
            log("ERROR: cannot load firmware image: " + ex.getMessage());
            return;
        }

        if (DEVICE_PROG_SIZE > 0 && image.length > DEVICE_PROG_SIZE) {
            log("ERROR: file is " + image.length + " bytes, device accepts at most " + DEVICE_PROG_SIZE);
            return;
        }
        if (!ensureConnected(portName)) {
            return;
        }
        try {
            link.program(image, roEnd, ramNeed);
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
        } catch (Exception ex) {
            log("Upload error: " + ex.getMessage());
        }
    }

    // ------------------------------------------------------------ io thread: online

    private void startOnline(String portName) {
        if (!ensureConnected(portName)) {
            setMode(Mode.IDLE);
            return;
        }
        synchronized (stateLock) {
            if (mode != Mode.STARTING) {
                return;                                // the user has already pressed Stop
            }
            mode = Mode.ONLINE;
            pollFails = 0;
            pollTask = io.scheduleWithFixedDelay(this::pollOnce, 0, onlinePeriodSeconds, TimeUnit.SECONDS);
        }
        log("Online started");
        fireStateChanged();
    }

    /** One polling iteration. Exceptions are contained, otherwise the periodic task dies silently. */
    private void pollOnce() {
        try {
            if (mode != Mode.ONLINE) {
                return;
            }
            DeviceLink l = link;
            if (l == null || !l.isOpen()) {
                log("ERROR: Online stopped, port is closed");
                stopOnline(false);
                return;
            }
            boolean ok = readVariables(l);
            if (mode != Mode.ONLINE) {
                return;                                // stopped by the user
            }
            if (ok) {
                pollFails = 0;
                for (DeviceListener ls : listeners) {
                    safe(ls::onVariablesUpdated);
                }
            } else {
                pollFails++;
                log("WARN: no response to variable request");
                if (pollFails >= ONLINE_MAX_FAILS) {
                    log("ERROR: Online stopped, no valid response " + ONLINE_MAX_FAILS + " times in a row");
                    stopOnline(false);
                }
            }
        } catch (InterruptedException ie) {
            // stopOnline(true) interrupted the wait, exit silently
        } catch (Throwable t) {
            log("ERROR: poll failed: " + t);
            stopOnline(false);
        }
    }

    /**
     * Reads [start, end) one data frame per request, with a pause in between. At 19200 baud one frame takes about
     * 33 ms, and a long burst of frames can make the device exceed its scan watchdog.
     */
    private byte[] readInFrames(DeviceLink l, int start, int end) throws InterruptedException {
        byte[] image = new byte[end - start];
        for (int from = start; from < end; from += PacketService.PAYLOAD_SIZE) {
            int to = Math.min(end, from + PacketService.PAYLOAD_SIZE);
            byte[] part = l.readRange(from, to);
            if (part == null) {
                return null;
            }
            System.arraycopy(part, 0, image, from - start, part.length);
            Thread.sleep(FRAME_PAUSE_MS);              // lets the device run its scan
        }
        return image;
    }

    private boolean readVariables(DeviceLink l) throws InterruptedException {
        List<DebugBuild.Symbol> syms = new ArrayList<>(symbols.get());   // snapshot: the list may be changed from the UI
        if (syms.isEmpty()) {
            return false;
        }
        List<SymbolMemory.Range> ranges = SymbolMemory.plan(syms, maxGap);
        byte[][] images = new byte[ranges.size()][];
        for (int i = 0; i < ranges.size(); i++) {
            SymbolMemory.Range r = ranges.get(i);
            images[i] = readInFrames(l, r.start(), r.end());
            if (images[i] == null) {
                return false;
            }
        }
        for (int i = 0; i < ranges.size(); i++) {
            SymbolMemory.apply(syms, ranges.get(i), images[i]);
        }
        return true;
    }

    /**
     * @param interrupt true: interrupt polling if it is waiting for a reply
     *                  (false when called from the polling task itself)
     */
    private void stopOnline(boolean interrupt) {
        boolean changed;
        synchronized (stateLock) {
            if (pollTask != null) {
                pollTask.cancel(interrupt);
                pollTask = null;
            }
            changed = mode == Mode.ONLINE || mode == Mode.STARTING;
            if (changed) {
                mode = Mode.IDLE;
            }
        }
        if (changed) {
            fireStateChanged();
        }
    }

    // ------------------------------------------------------------ helpers

    private void setMode(Mode m) {
        boolean changed;
        synchronized (stateLock) {
            changed = mode != m;
            mode = m;
        }
        if (changed) {
            fireStateChanged();
        }
    }

    private void onText(UartTextCollector.Output out) {
        if (out.clear()) {
            for (DeviceListener l : listeners) {
                safe(l::onConsoleClear);
            }
        }
        if (!out.text().isEmpty()) {
            log(out.text());
        }
    }

    private void log(String line) {
        for (DeviceListener l : listeners) {
            safe(() -> l.onLog(line));
        }
    }

    private void fireStateChanged() {
        for (DeviceListener l : listeners) {
            safe(l::onStateChanged);
        }
    }

    private void submit(Runnable task) {
        try {
            io.execute(() -> {
                try {
                    task.run();
                } catch (Throwable t) {
                    log("ERROR: internal: " + t);
                }
            });
        } catch (java.util.concurrent.RejectedExecutionException ignored) {
            // controller closed
        }
    }

    private static void safe(Runnable r) {
        try {
            r.run();
        } catch (RuntimeException ignored) {
            // a listener error must not kill the I/O thread
        }
    }
}
