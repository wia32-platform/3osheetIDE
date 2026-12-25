// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.System.StartOpenSystem;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.wia32ide.Project.Project;

/**
 * Where the operating systems come from.
 *
 * <p>The OS is not a part of {@code GUnits.xml}. Each OS is a separate file in the resource
 * folder {@code /OS/<Name>.xml}; the names are listed in {@code /OS/index.txt} (one file name per
 * line, {@code #} starts a comment). To add an OS: put the file into {@code resources/OS/} and add
 * its name to {@code index.txt}.
 *
 * <p><b>Every OS has a unique ID</b> - the attribute {@code Id} of the root element of its file
 * ({@code <OS Id="os.hybrid" Name="Hybrid" ...>}). The project stores this ID ({@code Project.OsId}) together
 * with the values of the OS parameters ({@code Project.OsParams}); the OS is chosen in the Project Settings and
 * opens with the project, it is not chosen at the build. An OS file without {@code Id} gets the ID
 * {@code os.<file name in lower case>}; two files with the same ID are a mistake: the first one in the index
 * is used and {@link #problems()} tells about the other.
 *
 * <p>The reference of an OS (what {@link #find}, {@link #describe} and {@link #forBuild} accept) is:
 * <ul>
 *   <li>the {@code Id} of an OS file; for the projects and settings made before the IDs existed the
 *       {@code Name} of the OS or the name of its file is accepted as well;</li>
 *   <li>{@link #EMBEDDED_REF} - the OS written inside the opened model file (old-style files made
 *       before the OS was moved out of {@code GUnits.xml}); only if that file has one;</li>
 *   <li>empty - the default: the OS of the model file when it has one, else the first OS of the index.</li>
 * </ul>
 */
public final class OsCatalog {

    public static final String EMBEDDED_REF = "embedded:";
    private static final String DIR = "/OS/";
    private static final String INDEX = DIR + "index.txt";
    private static final Pattern SAFE_NAME = Pattern.compile("[A-Za-z0-9_.\\-]+");
    /** {@code argument0}, {@code argument1}, ...: the place of an OS parameter in the OS text (like in a block). */
    private static final Pattern ARGUMENT = Pattern.compile("\\bargument(\\d+)\\b");

    private OsCatalog() {}

    /** One OS of the resource folder, as the Project Settings list it. */
    public static final class Entry {
        public final String id;
        public final String name;
        public final String file;          // the name of the file without ".xml"
        public final String description;

        Entry(String id, String name, String file, String description) {
            this.id = id;
            this.name = name;
            this.file = file;
            this.description = description;
        }

        @Override public String toString() { return name; }
    }

    private static List<Entry> cache;
    private static List<String> cacheProblems = new ArrayList<>();

    /** Forgets what was read (the files are read again by the next call); for tests. */
    public static synchronized void reload() {
        cache = null;
    }

    /** The OS of the resource folder in the order of the index. */
    public static synchronized List<Entry> entries() {
        if (cache != null) return cache;
        List<Entry> list = new ArrayList<>();
        List<String> problems = new ArrayList<>();
        Map<String, String> idOwner = new HashMap<>();
        for (String file : builtinNames()) {
            try {
                OS os = OsXml.read(readResource(file));
                String name = (os.Name == null || os.Name.isBlank()) ? file : os.Name.strip();
                String id = (os.Id == null || os.Id.isBlank()) ? "os." + file.toLowerCase(Locale.ROOT) : os.Id.strip();
                if (!ID_FORMAT.matcher(id).matches()) {
                    problems.add(file + ".xml: the Id \"" + id + "\" is not valid (letters, digits, '.', '_' and '-')");
                    continue;
                }
                if (idOwner.containsKey(id)) {
                    problems.add(file + ".xml: the Id \"" + id + "\" is already used by " + idOwner.get(id)
                            + ".xml, this OS is skipped");
                    continue;
                }
                idOwner.put(id, file);
                list.add(new Entry(id, name, file, os.Description));
            } catch (IOException | RuntimeException e) {
                problems.add(file + ".xml: " + e.getMessage());
            }
        }
        cache = list;
        cacheProblems = problems;
        return cache;
    }

    /** Mistakes found in the OS files (a duplicate Id, a file that cannot be read); empty when all is well. */
    public static synchronized List<String> problems() {
        entries();
        return new ArrayList<>(cacheProblems);
    }

    private static final Pattern ID_FORMAT = Pattern.compile("[A-Za-z0-9_.\\-]{1,64}");

    /** Names of the OS files in the resource folder (the lines of index.txt without ".xml"). */
    public static List<String> builtinNames() {
        List<String> names = new ArrayList<>();
        try (InputStream in = OsCatalog.class.getResourceAsStream(INDEX)) {
            if (in == null) return names;
            for (String line : new String(in.readAllBytes(), StandardCharsets.UTF_8).split("\\R")) {
                String n = line.strip();
                if (n.endsWith(".xml")) n = n.substring(0, n.length() - 4);
                if (!n.isEmpty() && !n.startsWith("#") && SAFE_NAME.matcher(n).matches() && !names.contains(n)) {
                    names.add(n);
                }
            }
        } catch (IOException e) {
            // no index: no OS
        }
        return names;
    }

    private static String readResource(String file) throws IOException {
        try (InputStream in = OsCatalog.class.getResourceAsStream(DIR + file + ".xml")) {
            if (in == null) throw new IOException("The file of the OS \"" + file + "\" is missing");
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    /** The OS with this ID (or, for the old projects, this name / file name); null when there is none. */
    public static Entry find(String ref) {
        if (ref == null || ref.isBlank()) return null;
        String r = ref.strip();
        List<Entry> all = entries();
        for (Entry e : all) if (e.id.equals(r)) return e;
        for (Entry e : all) if (e.name.equalsIgnoreCase(r) || e.file.equalsIgnoreCase(r)) return e;
        return null;
    }

    /** True when the model file carries its own OS. */
    public static boolean hasEmbedded(Model model) {
        return model != null && model.OS != null && !model.OS.isEmpty();
    }

    /** The ID used when the project has none chosen: the OS of the model file, else the first OS of the index. */
    public static String defaultId(Model model) {
        if (hasEmbedded(model)) return EMBEDDED_REF;
        List<Entry> all = entries();
        return all.isEmpty() ? null : all.get(0).id;
    }

    /** Same as {@link #defaultId}. */
    public static String defaultRef(Model model) {
        return defaultId(model);
    }

    /** Loads one OS of the resource folder by its ID (or name). The ID of the result is filled in. */
    public static OS load(String ref) throws IOException {
        Entry e = find(ref);
        if (e == null) {
            List<String> ids = new ArrayList<>();
            for (Entry x : entries()) ids.add(x.id);
            throw new IOException("There is no OS with the Id \"" + ref + "\" in the resource folder OS ("
                    + String.join(", ", ids) + ")");
        }
        OS os = OsXml.read(readResource(e.file));
        os.Id = e.id;
        os.Name = e.name;
        return os;
    }

    /**
     * The OS to build (and to show in the variables window) for the chosen reference, with the parameters
     * at their default values.
     *
     * @param model the opened function block model (its embedded OS is used for {@link #EMBEDDED_REF})
     * @param ref   the ID of the OS: {@code Project.OsId} (null/blank = the default)
     * @throws IOException the OS does not exist or cannot be read
     */
    public static OS forBuild(Model model, String ref) throws IOException {
        return forBuild(model, ref, null);
    }

    /**
     * The OS to build: the chosen one with its parameters replaced by {@code values}
     * (parameter Name -> entered text; a missing name takes the default of the parameter).
     *
     * @throws IllegalStateException a value does not fit its parameter, or the OS text uses a parameter it
     *                               does not declare
     */
    public static OS forBuild(Model model, String ref, Map<String, String> values) throws IOException {
        return applyParameters(describe(model, ref), values);
    }

    /**
     * The OS as it is in its file, parameters NOT replaced: Project Settings reads the list of
     * parameters ({@link OS#InParameter}) from it to show the fields.
     */
    public static OS describe(Model model, String ref) throws IOException {
        String r = (ref == null || ref.isBlank()) ? defaultRef(model) : ref.strip();
        if (r == null) {
            throw new IOException("No OS found. Put an OS file into resources/OS (and its name into index.txt), "
                    + "then choose it in the Project Settings.");
        }
        if (EMBEDDED_REF.equals(r)) {
            if (!hasEmbedded(model)) {
                throw new IOException("The opened model file has no OS of its own. Choose an OS in the Project Settings.");
            }
            return model.OS;
        }
        return load(r);
    }

    /**
     * Puts the parameter values into the OS text with replace: in {@code types}, {@code objects},
     * {@code variables} and {@code code} every {@code argumentN} becomes the value of the N-th parameter
     * of {@link OS#InParameter}. Same rule as for the blocks: the index is the position in the list.
     * An OS without parameters is returned as it is (its text is not touched at all).
     *
     * @param values parameter Name -> entered text; null or a missing name = the default of the parameter
     * @return a new OS; the given one is not changed
     * @throws IllegalStateException a value does not fit its parameter, or the text uses an index that
     *                               the OS does not declare
     */
    public static OS applyParameters(OS os, Map<String, String> values) {
        if (os == null || !os.hasParameters()) return os;

        List<String> resolved = new ArrayList<>();
        for (OsParameter p : os.InParameter) {
            try {
                resolved.add(p.effective(values));
            } catch (IllegalArgumentException e) {
                throw new IllegalStateException("OS " + os + ", parameter " + e.getMessage(), e);
            }
        }

        OS out = new OS();
        out.Id = os.Id;
        out.Name = os.Name;
        out.Date = os.Date;
        out.Version = os.Version;
        out.Description = os.Description;
        out.InParameter = os.InParameter;
        out.types = substitute(os.types, resolved, os);
        out.objects = substitute(os.objects, resolved, os);
        out.variables = substitute(os.variables, resolved, os);
        out.code = substitute(os.code, resolved, os);
        return out;
    }

    private static String substitute(String text, List<String> resolved, OS os) {
        if (text == null) return null;
        Matcher m = ARGUMENT.matcher(text);
        StringBuilder sb = new StringBuilder();
        while (m.find()) {
            int index;
            try {
                index = Integer.parseInt(m.group(1));
            } catch (NumberFormatException e) {
                index = Integer.MAX_VALUE;
            }
            if (index >= resolved.size()) {
                throw new IllegalStateException("OS " + os + " uses " + m.group() + " but declares only "
                        + resolved.size() + " parameter(s) (argument0.." + (resolved.size() - 1) + ")");
            }
            m.appendReplacement(sb, Matcher.quoteReplacement(resolved.get(index)));
        }
        m.appendTail(sb);
        return sb.toString();
    }

    /**
     * The OS of the project (the ID and the parameter values stored in the project file), parameters put in.
     * This is what the build and the Var window use.
     *
     * @throws IOException           the OS of the project does not exist
     * @throws IllegalStateException a stored value does not fit its parameter
     */
    public static OS forProject(Project project, Model model) throws IOException {
        String id = project == null ? null : project.OsId;
        try {
            return forBuild(model, id, project == null ? null : project.OsParams);
        } catch (IOException e) {
            if (project != null && project.OsName != null && !project.OsName.isBlank()) {
                throw new IOException("The OS of the project (" + project.OsName + ", Id " + id + ") is not available: "
                        + e.getMessage(), e);
            }
            throw e;
        }
    }

    /**
     * Gives a project that has no OS stored (a file made before the OS was part of the project) the OS and
     * the parameters it was built with: the legacy ones (the choice that used to be kept in Build Options), if any,
     * else the default OS. A project that has an OS is only normalized: the name of an old choice becomes the ID.
     *
     * @param legacyRef    the OS name remembered by the old Build Options for this project, or null
     * @param legacyParams the parameter values remembered with it, or null
     * @return true when the project was changed (it should be saved)
     */
    public static boolean migrateProject(Project project, Model model, String legacyRef, Map<String, String> legacyParams) {
        if (project == null) return false;
        boolean had = project.OsId != null && !project.OsId.isBlank();
        String ref = had ? project.OsId.strip() : ((legacyRef == null || legacyRef.isBlank()) ? null : legacyRef.strip());
        String id;
        if (EMBEDDED_REF.equals(ref)) {
            id = EMBEDDED_REF;
        } else {
            Entry e = find(ref);
            if (e != null) {
                id = e.id;
                project.OsName = e.name;
            } else if (had) {
                return false;              // an OS that is not here (yet): keep what the file says, the build will report it
            } else {
                String d = defaultId(model);
                if (d == null) return false;
                id = d;
                Entry de = find(d);
                project.OsName = de == null ? null : de.name;
                ref = null;                // the legacy values belong to another OS
            }
        }
        boolean changed = !id.equals(project.OsId);
        project.OsId = id;
        if (!had && ref != null && legacyParams != null && !legacyParams.isEmpty()) {
            project.OsParams = new java.util.LinkedHashMap<>(legacyParams);
            changed = true;
        }
        return changed;
    }
}
