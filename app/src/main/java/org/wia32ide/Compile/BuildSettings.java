// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.Compile;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.prefs.BackingStoreException;
import java.util.prefs.Preferences;

import org.wia32ide.App;

/**
 * Build settings: where to save the translated file (.asm), where to put the compiler
 * result and how the binary is named. The values are remembered between IDE runs.
 *
 * <p>Paths are remembered per project (the key is the project file path).
 * Until the user changes something, everything is in the project folder:
 * {@code <folder>/<name>.asm}, {@code <folder>/<name>.wia} and {@code <folder>/<name>.wia_dump.txt}
 * (the dump is written by the compiler). The compiler command is shared by all projects.
 */
public class BuildSettings {

    private static final Preferences PREFS = Preferences.userNodeForPackage(BuildSettings.class);

    /** Full path of the pseudo-assembler file, e.g. /path/to/project/IDEGen.asm */
    public String asmPath;
    /** Folder where the compiler puts its result. */
    public String outputDir;
    /** Name of the single firmware file (metadata + image), e.g. IDEGen.wia */
    public String binName;
    /** Full path of the compiler file; chosen by hand (Project Settings), empty until the user chooses it. */
    public String compilerCommand;
    /** The DME mode is on: the build uses the DME compiler (see BuildOptions.DME_COMPILER). */
    public boolean dme;

    public static BuildSettings load() {
        BuildSettings s = new BuildSettings();
        Path base = defaultDir();
        String stem = projectStem();
        s.asmPath         = PREFS.get(key("asmPath"),   base.resolve(stem + ".asm").toString());
        s.outputDir       = PREFS.get(key("outputDir"), base.toString());
        s.binName         = migrateImageName(PREFS.get(key("binName"), stem + ".wia"));
        s.compilerCommand = "";                 // chosen by hand in Project Settings, there is no default
        s.dme             = PREFS.getBoolean(key("dme"), false);



            String projCompiler = null;
            try {
                if (App.session().project != null) {
                    projCompiler = App.session().project.CompilerPath;
                }
            } catch (RuntimeException ignored) {}

            s.compilerCommand = (projCompiler != null && !projCompiler.isBlank()) ? projCompiler.strip() : "";







        return s;
    }

    /**
     * Forgets the saved build paths of the open project so that the defaults apply again
     * (next to the project file). Called when a new project is created:
     * an old project with other paths may have been in the same folder.
     */
    public static void resetForCurrentProject() {
        PREFS.remove(key("asmPath"));
        PREFS.remove(key("outputDir"));
        PREFS.remove(key("binName"));
        PREFS.remove(key("osRef"));
        PREFS.remove(key("dme"));
        try {
            String prefix = key("osParams") + ".";
            for (String k : PREFS.keys()) {
                if (k.startsWith(prefix)) PREFS.remove(k);
            }
        } catch (BackingStoreException ignored) {
            // the values stay; they are only defaults for the fields
        }
    }

    /**
     * The OS is not chosen at the build any more: it is part of the project (Project Settings, saved in the
     * project file). The two methods below only read what the old Build Options had remembered for the open project,
     * so that a project file made before that gets the same OS when it is opened (see {@code OsCatalog.migrateProject}).
     *
     * @return the OS name remembered for the open project, or "" when there is none
     */
    public static String legacyOsRef() {
        return PREFS.get(key("osRef"), "");
    }

    /** Key of the saved parameters of one OS (Preferences keys are limited to 80 characters). */
    private static String osParamsKey(String osRef) {
        String name = (osRef == null || osRef.isBlank()) ? "default" : osRef.replaceAll("[^A-Za-z0-9_.\\-]", "_");
        if (name.length() > 30) name = name.substring(0, 30);
        return key("osParams") + "." + name;
    }

    /**
     * The parameter values that the old Build Options had remembered for the OS {@code osRef} of the open project;
     * empty when nothing was saved (see {@link #legacyOsRef()}).
     */
    public static Map<String, String> osParamsFor(String osRef) {
        Map<String, String> values = new LinkedHashMap<>();
        String text = PREFS.get(osParamsKey(osRef), "");
        for (String line : text.split("\\R")) {
            int eq = line.indexOf('=');
            if (eq > 0) values.put(line.substring(0, eq), line.substring(eq + 1));
        }
        return values;
    }

    /** Name without extension: "Plant.xml" -> "Plant". */
    private static String stemOf(Path file) {
        String n = file.getFileName() == null ? "" : file.getFileName().toString();
        int dot = n.lastIndexOf('.');
        String stem = dot > 0 ? n.substring(0, dot) : n;
        return stem.isBlank() ? "IDEGen" : stem;
    }

    private static String currentProjectPath() {
        try {
            String p = App.session().projectPath;
            return (p == null || p.isBlank()) ? null : p;
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static String projectStem() {
        String p = currentProjectPath();
        if (p == null) return "IDEGen";
        try {
            return stemOf(Paths.get(p));
        } catch (RuntimeException e) {
            return "IDEGen";
        }
    }

    /**
     * Preferences key: with an open project it includes a short hash of the project path
     * (Preferences keys are limited to 80 characters), without one it is the shared key.
     */
    private static String key(String base) {
        String p = currentProjectPath();
        if (p == null) return base;
        try {
            byte[] h = java.security.MessageDigest.getInstance("SHA-256")
                    .digest(Paths.get(p).toAbsolutePath().normalize().toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder();
            for (int i = 0; i < 8; i++) hex.append(String.format("%02x", h[i]));
            return base + "." + hex;
        } catch (java.security.NoSuchAlgorithmException | RuntimeException e) {
            return base;
        }
    }

    /**
     * The compiler used to write a raw *.bin + *.bin.meta. Now there is one *.wia file,
     * so a previously saved *.bin name is replaced with *.wia.
     */
    private static String migrateImageName(String name) {
        if (name != null && name.toLowerCase().endsWith(".bin")) {
            return name.substring(0, name.length() - 4) + ".wia";
        }
        return name;
    }

    public void save() {
        PREFS.put(key("asmPath"),   asmPath);
        PREFS.put(key("outputDir"), outputDir);
        PREFS.put(key("binName"),   binName);
        PREFS.putBoolean(key("dme"), dme);
    }

    /** Default folder: next to the project file, otherwise ~/3osheet_build. */
    private static Path defaultDir() {
        try {
            if (App.session().projectPath != null && !App.session().projectPath.isBlank()) {
                Path parent = Paths.get(App.session().projectPath).toAbsolutePath().getParent();
                if (parent != null) {
                    return parent;
                }
            }
        } catch (RuntimeException ignored) {
            // invalid path, use the fallback
        }
        return Paths.get(System.getProperty("user.home"), "3osheet_build");
    }

    /** Validation and normalization. Returns the error text, or null if everything is fine. */
    public String validate() {
        if (isBlank(asmPath))   return "The .asm file path is not set";
        if (isBlank(outputDir)) return "The output folder is not set";
        if (isBlank(binName))   return "The firmware file name (.wia) is not set";
        if (!dme) {
            if (isBlank(compilerCommand))
                return "The compiler is not selected.\nOpen Project > Project Settings and press \"...\" next to Compiler to choose it.";
            try {
                if (!java.nio.file.Files.isRegularFile(Paths.get(compilerCommand.strip())))
                    return "The compiler was not found:\n" + compilerCommand + "\nChoose it again in Project > Project Settings.";
            } catch (RuntimeException e) {
                return "Incorrect compiler path: " + compilerCommand;
            }
        }
        try {
            Paths.get(asmPath);
            Paths.get(outputDir);
        } catch (RuntimeException e) {
            return "Invalid path: " + e.getMessage();
        }
        return null;
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }
}
