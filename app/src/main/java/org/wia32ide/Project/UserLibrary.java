// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.Project;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.wia32ide.System.StartOpenSystem.LD_Unit;
import org.wia32ide.System.StartOpenSystem.Model;
import org.wia32ide.System.StartOpenSystem.ModelXml;

/**
 * User function block library: a separate XML file, either in the {@code GUnits.xml} format
 * (root {@code <Model>} with {@code <LD><LD_Unit>...</LD_Unit></LD>}, any number of blocks)
 * or a single {@code <LD_Unit>} document (one block, as saved by the block editor).
 * The project stores only the path to that file ({@link Project#LibraryPath}).
 * A relative path is resolved against the folder of the project file.
 */
public final class UserLibrary {

    private UserLibrary() {}

    /** Absolute path of the library file, or null when the project has no library. */
    public static Path resolve(String libraryPath, String projectPath) {
        if (libraryPath == null || libraryPath.isBlank()) return null;
        Path p = Paths.get(libraryPath.strip());
        if (p.isAbsolute()) return p.normalize();
        Path base = null;
        if (projectPath != null && !projectPath.isBlank()) {
            base = Paths.get(projectPath).toAbsolutePath().getParent();
        }
        return (base != null ? base.resolve(p) : p.toAbsolutePath()).normalize();
    }

    /** Function blocks of the library; empty list when no library is set. */
    public static List<LD_Unit> load(String libraryPath, String projectPath) throws IOException {
        Path file = resolve(libraryPath, projectPath);
        if (file == null) return new ArrayList<>();
        if (!Files.isRegularFile(file)) {
            throw new IOException("Library file not found: " + file);
        }
        return parse(Files.readString(file, StandardCharsets.UTF_8));
    }

    private static final Pattern ROOT = Pattern.compile(
            "^(?:\\s|<\\?.*?\\?>|<!--.*?-->)*<([A-Za-z_][\\w.\\-]*)", Pattern.DOTALL);

    /** Accepts a {@code <Model>} with many blocks or a single {@code <LD_Unit>} (as saved by the block editor). */
    static List<LD_Unit> parse(String xml) throws IOException {
        Model model = readModel(xml);
        List<LD_Unit> units = new ArrayList<>();
        if (model.LD != null) {
            for (LD_Unit u : model.LD) {
                if (u != null) units.add(u);
            }
        }
        return units;
    }

    /** Reads a library as a model; a lone {@code <LD_Unit>} document becomes a model with one block. */
    static Model readModel(String xml) throws IOException {
        Matcher m = ROOT.matcher(xml.stripLeading().replace("\uFEFF", ""));
        String root = m.find() ? m.group(1) : "";
        if (ModelXml.UNIT.equals(root)) {
            Model model = new Model();
            model.LD = new ArrayList<>(List.of(ModelXml.readUnit(xml)));
            return model;
        }
        return ModelXml.read(xml);
    }

    /** True when the library file already has a block with this name (false when the file does not exist). */
    public static boolean contains(Path file, String name) throws IOException {
        if (!Files.isRegularFile(file)) return false;
        for (LD_Unit u : parse(Files.readString(file, StandardCharsets.UTF_8))) {
            if (name.equals(u.Name)) return true;
        }
        return false;
    }

    /**
     * Adds the block to the library file; a block with the same name is replaced.
     * A missing file (and its folder) is created, and a single-{@code <LD_Unit>} file is converted to
     * the {@code <Model>} format. The file is written to a temporary file first, so a failure
     * cannot leave the library half-written.
     */
    public static void save(Path file, LD_Unit unit) throws IOException {
        Model model;
        if (Files.isRegularFile(file)) {
            model = readModel(Files.readString(file, StandardCharsets.UTF_8));
        } else {
            model = new Model();
            String fileName = file.getFileName().toString();
            int dot = fileName.lastIndexOf('.');
            model.Name = dot > 0 ? fileName.substring(0, dot) : fileName;
            model.Version = 1;
            model.Date = java.time.LocalDate.now()
                    .format(java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy"));
        }
        List<LD_Unit> units = new ArrayList<>(model.LD == null ? List.of() : model.LD);
        boolean replaced = false;
        for (int i = 0; i < units.size(); i++) {
            LD_Unit u = units.get(i);
            if (u != null && unit.Name != null && unit.Name.equals(u.Name)) {
                units.set(i, unit);
                replaced = true;
                break;
            }
        }
        if (!replaced) units.add(unit);
        model.LD = units;

        String xml = ModelXml.write(model);
        Path abs = file.toAbsolutePath();
        if (abs.getParent() != null) Files.createDirectories(abs.getParent());
        Path tmp = Files.createTempFile(abs.getParent(), "lib", ".tmp");
        try {
            Files.writeString(tmp, xml, StandardCharsets.UTF_8);
            try {
                Files.move(tmp, abs, java.nio.file.StandardCopyOption.REPLACE_EXISTING,
                        java.nio.file.StandardCopyOption.ATOMIC_MOVE);
            } catch (java.nio.file.AtomicMoveNotSupportedException e) {
                Files.move(tmp, abs, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(tmp);
        }
    }

    /** Path to store in the project: relative to the project folder when possible, otherwise absolute. */
    public static String toStoredPath(Path chosen, String projectPath) {
        Path abs = chosen.toAbsolutePath().normalize();
        if (projectPath != null && !projectPath.isBlank()) {
            Path base = Paths.get(projectPath).toAbsolutePath().getParent();
            if (base != null) {
                try {
                    return base.relativize(abs).toString().replace('\\', '/');
                } catch (IllegalArgumentException e) {
                    // different root (e.g. another drive): keep absolute
                }
            }
        }
        return abs.toString();
    }
}
