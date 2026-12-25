// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.Compile;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Runs the external compiler:  wia32 "<asm>" "<folder>" "<.wia file>"
 * Knows only about the command line; saving the .asm is done by {@link BuildPipeline}.
 */
public class wia32compile {

    private final String command;

    public wia32compile(String command) {
        this.command = command == null ? "" : command.trim();
    }

    /**
     * @param asmPath    path to the already saved .asm file
     * @param outputPath destination folder
     * @param binName    output firmware file name (.wia: metadata header + image)
     * @param log        receives the compiler output lines (may be null)
     * @return process exit code; -1 if the process could not be started
     */
    public int compile(String asmPath, String outputPath, String binName, Consumer<String> log) {
        if (command.isEmpty()) {
            emit(log, "The compiler is not selected (Project > Project Settings > Compiler)");
            return -1;
        }
        List<String> cmd = new ArrayList<>();
        boolean isWin = System.getProperty("os.name").toLowerCase().contains("win");

        if (command.toLowerCase().endsWith(".jar")) {
            // Run a .jar directly with the Java that runs the IDE (no cmd /c)
            String javaBin = Paths.get(System.getProperty("java.home"), "bin", isWin ? "java.exe" : "java").toString();
            cmd.add(javaBin);
            cmd.add("-jar");
            cmd.add(command);
        } else {
            // Handling of .bat/.cmd/.exe or commands from PATH
            if (isWin) {
                cmd.add("cmd");
                cmd.add("/c");
            }
            cmd.add(command);
        }

        cmd.add(asmPath);
        cmd.add(outputPath);
        cmd.add(binName);

        emit(log, "> " + String.join(" ", cmd));

        try {
            ProcessBuilder pb = new ProcessBuilder(cmd);
            pb.redirectErrorStream(true);
            Process process = pb.start();
            process.getOutputStream().close();

            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    emit(log, "[wia32] " + line);
                }
            }
            return process.waitFor();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            emit(log, "Compilation interrupted");
            return -1;
        } catch (Exception e) {
            emit(log, "Failed to start the compiler '" + command + "': " + e.getMessage());
            return -1;
        }
    }

    private static void emit(Consumer<String> log, String line) {
        if (log != null) {
            log.accept(line);
        }
    }
}
