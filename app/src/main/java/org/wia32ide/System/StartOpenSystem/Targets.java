// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.System.StartOpenSystem;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.wia32ide.Project.UserLibrary;

/**
 * Where targets come from and how the OS and a target are put together.
 *
 * <p>A project stores a <em>target reference</em> ({@code Project.TargetRef}):
 * <ul>
 *   <li>{@code builtin:<Name>} - a target shipped with the IDE (resources {@code /targets/<Name>.xml},
 *       listed in {@code /targets/index.txt});</li>
 *   <li>a file path - a target loaded from outside; a relative path is resolved against the
 *       folder of the project file;</li>
 *   <li>{@code none:} - the target was not chosen yet (it can be set later in the project
 *       settings); a build asks to choose it;</li>
 *   <li>empty - the first built-in target (projects made before targets existed).</li>
 * </ul>
 */
public final class Targets {

    public static final String BUILTIN_PREFIX = "builtin:";
    /** Reference of a project whose target has not been chosen yet. ':' cannot be in a file name on Windows. */
    public static final String NONE_REF = "none:";
    private static final String DIR = "/targets/";
    private static final String INDEX = DIR + "index.txt";
    private static final Pattern SAFE_NAME = Pattern.compile("[A-Za-z0-9_.\\-]+");
    /**
     * {@code @@NAME@@}: the place in the OS text where the target puts its own text.
     * Alone on a line (group 1) it replaces the whole line, and the text keeps the
     * indentation it has in the target file; inside a line (group 2) it is replaced by the
     * trimmed text.
     */
    private static final Pattern SLOT = Pattern.compile(
            "(?m)^[ \\t]*@@([A-Za-z0-9_]+)@@[ \\t]*$|@@([A-Za-z0-9_]+)@@");

    /** Message when the project has no target; the build shows it after "Target device: ". */
    public static final String NOT_SELECTED =
            "not selected. Choose it in Project > Project Settings (or right-click \"System Info\" in the project tree).";

    private Targets() {}

    // ----------------------------------------------------------------- built-in

    /** Names of the built-in targets (the lines of targets/index.txt without ".xml"). */
    public static List<String> builtinNames() {
        List<String> names = new ArrayList<>();
        try (InputStream in = Targets.class.getResourceAsStream(INDEX)) {
            if (in == null) return names;
            for (String line : new String(in.readAllBytes(), StandardCharsets.UTF_8).split("\\R")) {
                String n = line.strip();
                if (n.endsWith(".xml")) n = n.substring(0, n.length() - 4);
                if (!n.isEmpty() && !n.startsWith("#") && SAFE_NAME.matcher(n).matches()) names.add(n);
            }
        } catch (IOException e) {
            // no index: no built-in targets
        }
        return names;
    }

    /** True when the reference says "no target chosen yet". */
    public static boolean isNone(String ref) {
        return ref != null && NONE_REF.equals(ref.strip());
    }

    /** Reference of the target used when a project has none. */
    public static String defaultRef() {
        List<String> names = builtinNames();
        return names.isEmpty() ? null : BUILTIN_PREFIX + names.get(0);
    }

    private static Target loadBuiltin(String name) throws IOException {
        if (!SAFE_NAME.matcher(name).matches() || !builtinNames().contains(name)) {
            throw new IOException("There is no built-in target \"" + name + "\"");
        }
        try (InputStream in = Targets.class.getResourceAsStream(DIR + name + ".xml")) {
            if (in == null) throw new IOException("The resource of the target \"" + name + "\" is missing");
            return TargetXml.read(new String(in.readAllBytes(), StandardCharsets.UTF_8));
        }
    }

    // ------------------------------------------------------------------ resolve

    /**
     * Loads the target a project refers to.
     *
     * @param ref         {@code Project.TargetRef} (null/blank = the default target)
     * @param projectPath path of the project file, to resolve a relative target path (may be null)
     */
    public static Target resolve(String ref, String projectPath) throws IOException {
        if (isNone(ref)) {
            throw new IOException(NOT_SELECTED);
        }
        String r = (ref == null || ref.isBlank()) ? defaultRef() : ref.strip();
        if (r == null) {
            throw new IOException(NOT_SELECTED);
        }
        if (r.startsWith(BUILTIN_PREFIX)) {
            return loadBuiltin(r.substring(BUILTIN_PREFIX.length()));
        }
        Path file = UserLibrary.resolve(r, projectPath);
        if (file == null || !Files.isRegularFile(file)) {
            throw new IOException("Target file not found: " + (file == null ? r : file));
        }
        return TargetXml.read(Files.readString(file, StandardCharsets.UTF_8));
    }

    /** The reference to store in a project for a chosen file (relative to the project when possible). */
    public static String refForFile(Path file, String projectPath) {
        return UserLibrary.toStoredPath(file, projectPath);
    }

    // --------------------------------------------------------------------- link

    /**
     * Puts the OS and the target together. The result is the {@link OS} that goes to the code
     * generator:
     * <ul>
     *   <li>types   = target types + OS types (the OS {@code System} type uses the device types);</li>
     *   <li>objects = OS objects + target objects (addresses are set after the objects exist);</li>
     *   <li>code    = OS code;</li>
     * </ul>
     * and in every OS text each {@code @@NAME@@} is replaced by the target's slot {@code NAME}.
     *
     * <p>An OS without any slot is an old-style model that carries the description of its
     * device itself (e.g. a file opened with "Open PLC"): it is returned as it is, the target
     * is not added (it would declare the same types twice).
     *
     * @throws IllegalStateException when the OS asks for a slot that the target does not have
     */
    public static OS link(OS os, Target target) {
        if (os == null) os = new OS();
        String all = (os.types == null ? "" : os.types) + (os.objects == null ? "" : os.objects)
                + (os.variables == null ? "" : os.variables) + (os.code == null ? "" : os.code);
        if (!SLOT.matcher(all).find()) {
            return os;
        }
        Set<String> missing = new LinkedHashSet<>();

        OS out = new OS();
        out.types = join(target == null ? null : target.types, fill(os.types, target, missing));
        out.objects = join(fill(os.objects, target, missing), target == null ? null : target.objects);
        out.variables = fill(os.variables, target, missing);
        out.code = fill(os.code, target, missing);

        if (!missing.isEmpty()) {
            throw new IllegalStateException("The target \"" + target + "\" does not provide the slot(s) the OS needs: "
                    + String.join(", ", missing));
        }
        return out;
    }

    /** Replaces the slots of {@code text}; names not found in the target are added to {@code missing}. */
    static String fill(String text, Target target, Set<String> missing) {
        if (text == null) return null;
        Matcher m = SLOT.matcher(text);
        StringBuilder sb = new StringBuilder();
        while (m.find()) {
            boolean wholeLine = m.group(1) != null;
            String name = wholeLine ? m.group(1) : m.group(2);
            String value = target == null ? null : target.slots.get(name);
            if (value == null) {
                missing.add(name);
                value = "";
            }
            // whole line: drop only the blank lines around the text, keep its own indentation
            String piece = wholeLine ? value.replaceFirst("^(?:[ \\t]*\\R)+", "").stripTrailing() : value.strip();
            m.appendReplacement(sb, Matcher.quoteReplacement(piece));
        }
        m.appendTail(sb);
        return sb.toString();
    }

    private static String join(String a, String b) {
        if (a == null) return b;
        if (b == null) return a;
        return a + "\n" + b;
    }
}
