// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.Project;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Locale;
import java.util.Set;

/**
 * Creates new projects ("New Project" button / File menu) and writes them to disk.
 *
 * <p>The project lives in one folder chosen by the user. The project file
 * {@code <Name>.xml} is created there, and the build puts its files (.asm, .wia and the
 * compiler's *_dump.txt) into the same folder; see {@code BuildSettings}.
 *
 * <p>A new ladder (LD) project has one task, {@link #FIRST_TASK_NAME}, whose program
 * holds the first rung ({@code @SRG(); @ENRG();}), so the diagram is not empty.
 */
public final class ProjectFactory {

    public static final String TYPE_LD  = "LD";
    public static final String TYPE_ASM = "ASM";
    public static final String PROJECT_TYPE = TYPE_LD;
    public static final String FIRST_TASK_NAME = "Main";
    /** Program of a sheet with exactly one (empty) rung; same text as AddSheet uses. */
    public static final String FIRST_RUNG_PROGRAM = "@START(); @SRG(); @ENRG(); @END();";
    /**
     * Program of a new ASM project: an empty data section and a program that loops on itself, so the project builds
     * at once and the text shows the structure the compiler expects.
     */
    public static final String FIRST_ASM_PROGRAM =
            "/* Program of the project. Build it with Build > Build... */\n"
          + ".DataSection\n.Types\n.EndTypes\n.Declaration\n.EndDeclaration\n.EndDataSection\n"
          + ".Program\nmain:\n    NOP 0;\n    JMPI main;\n.EndProgram\n";
    public static final String FILE_EXTENSION = ".xml";

    private static final int MAX_NAME_LENGTH = 100;
    private static final String FORBIDDEN_CHARS = "\\/:*?\"<>|";
    private static final Set<String> RESERVED = Set.of(
            "CON", "PRN", "AUX", "NUL",
            "COM1", "COM2", "COM3", "COM4", "COM5", "COM6", "COM7", "COM8", "COM9",
            "LPT1", "LPT2", "LPT3", "LPT4", "LPT5", "LPT6", "LPT7", "LPT8", "LPT9");

    private ProjectFactory() {}

    /** Why the name cannot be used as a project (file) name, or null when it is fine. */
    public static String validateName(String name) {
        if (name == null || name.isBlank()) {
            return "Enter the project name.";
        }
        String n = name.strip();
        if (n.length() > MAX_NAME_LENGTH) {
            return "The project name is too long (max " + MAX_NAME_LENGTH + " characters).";
        }
        for (int i = 0; i < n.length(); i++) {
            char c = n.charAt(i);
            if (c < 32 || FORBIDDEN_CHARS.indexOf(c) >= 0) {
                return "The project name must not contain  " + FORBIDDEN_CHARS + "  or control characters.";
            }
        }
        if (n.endsWith(".")) {
            return "The project name must not end with a dot.";
        }
        if (RESERVED.contains(n.toUpperCase(Locale.ROOT))) {
            return "\"" + n + "\" is a reserved system name.";
        }
        return null;
    }

    /**
     * Why the project folder cannot be used, or null when it is fine. The folder may not exist
     * yet (it is created on save), but it must be an absolute path that can be written to.
     */
    public static String validateDirectory(String dir) {
        if (dir == null || dir.isBlank()) {
            return "Choose the folder for the project.";
        }
        Path p;
        try {
            p = Paths.get(dir.strip());
        } catch (RuntimeException e) {
            return "The project path is not valid.";
        }
        if (!p.isAbsolute()) {
            return "Enter the full path of the folder (not a relative one).";
        }
        if (Files.exists(p) && !Files.isDirectory(p)) {
            return "The project path is a file, not a folder.";
        }
        // nearest existing folder up the path: that is where the new folder would be created
        Path existing = p;
        while (existing != null && !Files.exists(existing)) {
            existing = existing.getParent();
        }
        if (existing == null) {
            return "The drive or root of this path does not exist.";
        }
        if (!Files.isWritable(existing)) {
            return "No permission to write to \"" + existing + "\".";
        }
        return null;
    }

    /** The project file for a name in a folder: {@code <dir>/<name>.xml}. */
    public static Path projectFile(String dir, String name) {
        return Paths.get(dir.strip()).resolve(name.strip() + FILE_EXTENSION);
    }

    /** New ladder project for the default target. */
    public static Project createLadder(String name, String description) {
        return createLadder(name, description, null);
    }

    /**
     * New ladder project with one task holding the first rung. Name is validated by the caller.
     *
     * @param targetRef {@code builtin:<Name>} or a path to a target file; null = the default target
     */
    public static Project createLadder(String name, String description, String targetRef) {
        return createLadder(name, description, targetRef, null);
    }

    /**
     * New ladder project, see {@link #createLadder(String, String, String)}.
     *
     * @param osId the Id of the operating system (see {@code OsCatalog}); null = the default OS
     */
    public static Project createLadder(String name, String description, String targetRef, String osId) {
        return create(TYPE_LD, name, description, targetRef, osId);
    }

    /**
     * New project of the given kind ({@link #TYPE_LD} or {@link #TYPE_ASM}) with one task named
     * {@link #FIRST_TASK_NAME}: the first rung for LD, the program skeleton for ASM.
     */
    public static Project create(String type, String name, String description, String targetRef, String osId) {
        if (!TYPE_LD.equals(type) && !TYPE_ASM.equals(type)) {
            throw new IllegalArgumentException("Unknown project type: " + type);
        }
        boolean asm = TYPE_ASM.equals(type);
        Project p = new Project();
        org.wia32ide.System.StartOpenSystem.OsCatalog.Entry os = org.wia32ide.System.StartOpenSystem.OsCatalog.find(
                (osId == null || osId.isBlank()) ? org.wia32ide.System.StartOpenSystem.OsCatalog.defaultId(null) : osId);
        if (os != null) {
            p.OsId = os.id;
            p.OsName = os.name;
        }
        p.TargetRef = (targetRef == null || targetRef.isBlank()) ? null : targetRef.strip();
        p.Type = type;
        p.Name = name.strip();
        p.Description = description == null ? "" : description.strip();
        p.DataTypes = "";
        p.Variables = "";

        Task task = new Task();
        task.Name = FIRST_TASK_NAME;
        task.Type = asm ? TYPE_ASM : TYPE_LD;
        task.Variables = "";
        task.Program = asm ? FIRST_ASM_PROGRAM : FIRST_RUNG_PROGRAM;
        p.addTask(task);
        return p;
    }

    /** Writes the project as {@code <dir>/<Name>.xml} (creates the folder); returns the file. */
    public static Path save(Project project, String dir) throws IOException {
        Path file = projectFile(dir, project.Name);
        Files.createDirectories(file.getParent());
        Files.writeString(file, ProjectXml.write(project), StandardCharsets.UTF_8);
        return file;
    }
}
