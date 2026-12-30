// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.Compile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import org.wia32ide.App;
import org.wia32ide.LinkUtil.DebugBuild;
import org.wia32ide.LinkUtil.WiaImage;
import org.wia32ide.Project.DataMap;
import org.wia32ide.Project.Project;
import org.wia32ide.Project.Task;


public final class BuildPipeline {

    private BuildPipeline() {}

    /** Result of the last successful build (null until the first one). */
    public static volatile Result lastResult;

    private static final List<Consumer<Result>> buildListeners = new java.util.concurrent.CopyOnWriteArrayList<>();

    public static void addBuildListener(Consumer<Result> l) { if (l != null) buildListeners.add(l); }
    public static void removeBuildListener(Consumer<Result> l) { buildListeners.remove(l); }

    private static void fireBuilt(Result r) {
        lastResult = r;
        javax.swing.SwingUtilities.invokeLater(() -> { for (Consumer<Result> l : buildListeners) l.accept(r); });
    }

    public static final class Result {
        public boolean ok;
        public Path asmFile;
        public Path binFile;
        /** Size of the produced .bin (bytecode) in bytes; -1 until a successful build. */
        public long binSize = -1;
        public String error;
        /** Symbols from *_dump.txt (populated after a successful build). */
        public List<DebugBuild.Symbol> symbols = new ArrayList<>();
        public final StringBuilder log = new StringBuilder();
    }


    // ---------- step 1: translation ----------

    /**
     * Translation LD -> ASM. The OS is not chosen here: it is the OS of the project ({@code Project.OsId} and
     * {@code Project.OsParams}, set in the Project Settings and saved in the project file).
     */
    public static String translate()
    {
        if (App.session().project == null) {
            throw new IllegalStateException("\n The project is not open.");
        }
        if (!"LD".equals(App.session().project.Type)) {
            throw new IllegalStateException("\n The translate is available only for LD projects");
        }

        List<org.wia32ide.FBD.FBD> fbdsLocal = new ArrayList<>();
        StringBuilder allVars = new StringBuilder();
        if (App.session().project.Variables != null) {
            allVars.append(App.session().project.Variables).append("\n");
        }

        boolean hasLdTask = false;
        List<String> unfilled = new ArrayList<>();
        if (App.session().project.Tasks != null) {
            for (Task t : App.session().project.Tasks) {
                if (t != null && "LD".equals(t.Type) && t.Program != null) {
                    hasLdTask = true;
                    // Add the local variables of the sheet (if used)
                    if (t.Variables != null && !t.Variables.isBlank()) {
                        //allVars.append(t.Variables).append("\n");
                    }
                    // Collect the FBD blocks of all LD sheets into one list
                    List<org.wia32ide.FBD.FBD> taskFbds = t.getFBD(App.session().model);
                    if (taskFbds != null) {
                        fbdsLocal.addAll(taskFbds);
                        int rung = 0;   // numbered as on the screen: from 00000 on every sheet
                        for (org.wia32ide.FBD.FBD f : taskFbds) {
                            String error = GetCode.checkOperands(f);
                            if (error != null) {
                                unfilled.add(String.format("Sheet %s, rung %05d. %s", t.Name, rung, error));
                            }
                            if ("ENRG".equals(f.instruction.name)) { rung++; }
                        }
                    }
                }
            }
        }

        if (!hasLdTask) {
            throw new IllegalStateException("\n No LD task with a program to translate.");
        }

        if (!unfilled.isEmpty()) {
            throw new IllegalStateException("\n" + String.join("\n", unfilled));
        }

        List<String>       TypesRes = new ArrayList<>();
        List<String>       DataRes  = new ArrayList<>();
        List<String>       CodeRes  = new ArrayList<>();
        Map<String, String> pasteto = new HashMap<>();

        org.wia32ide.System.StartOpenSystem.OS os;
        try {
            org.wia32ide.System.StartOpenSystem.Target target = org.wia32ide.System.StartOpenSystem.Targets
                    .resolve(App.session().project.TargetRef, App.session().projectPath);
            // the OS is external (resources/OS) and belongs to the project: its Id and settings are in the project file
            org.wia32ide.System.StartOpenSystem.OS chosen;
            try {
                chosen = org.wia32ide.System.StartOpenSystem.OsCatalog.forProject(App.session().project, App.session().model);
            } catch (IOException e) {
                throw new IllegalStateException("OS: " + e.getMessage(), e);
            }
            os = org.wia32ide.System.StartOpenSystem.Targets.link(chosen, target);
        } catch (IOException e) {
            throw new IllegalStateException("Target device: " + e.getMessage(), e);
        }

        TypesRes.add(os.types);
        // the types of the function blocks that the project's types do not declare (a variable of such a type
        // may be declared by hand while the program has no such block); the project's own text is not changed
        TypesRes.add(org.wia32ide.System.UnitTypes.merge(App.session().project.DataTypes, App.session().unitTypeTexts()));
        DataRes.add(os.variables == null ? "" : os.variables);   // the declaration of the data of the OS first,
        DataRes.add(os.objects);            // then what is set up in it (and the data of the target)
        DataRes.add(allVars.toString());
        CodeRes.add(os.code);

        TypeObjectCodeUnit tobyu = GetCode.laddergen(TypesRes, DataRes, CodeRes, fbdsLocal);

        String code = tobyu.getData() + tobyu.getCode();
        code = code.replace(":;", ":");

        for (PasteTo psto : tobyu.getPasteTo()) {
            code = code.replace(psto.to, psto.value+"\n"+psto.to);
        }
        for (PasteTo psto : tobyu.getPasteTo()) {
            code = code.replace(psto.to,"");
        }
        // A mark that no block filled (e.g. %ADDTASK% in a program without Task blocks) must not reach the compiler.
        code = code.replaceAll("(?m)^[ \\t]*%[A-Z][A-Z0-9_]*%[ \\t]*(?=\\r?$)", "");

        App.session().generatedCode = code;
        
        return code;
    }

    // ---------- ASM project: the source is the text of the program ----------

    /** LD and ASM projects can be built. */
    public static boolean isBuildable(Project project) {
        return project != null && ("LD".equals(project.Type) || "ASM".equals(project.Type));
    }

    /**
     * The task whose text is compiled in an ASM project: the only task, or (with several tasks) the one open in the
     * selected tab, because the compiler takes one source file.
     */
    public static Task asmTask() {
        Project project = App.session().project;
        if (project == null) {
            throw new IllegalStateException("\n The project is not open.");
        }
        if (!"ASM".equals(project.Type)) {
            throw new IllegalStateException("\n The ASM source is taken only from ASM projects.");
        }
        List<Task> tasks = project.Tasks == null ? new ArrayList<>() : project.Tasks;
        tasks.removeIf(t -> t == null);
        if (tasks.isEmpty()) {
            throw new IllegalStateException("\n The project has no tasks.");
        }
        if (tasks.size() == 1) return tasks.get(0);

        Task selected = null;
        try {
            org.wia32ide.Windows.CodeText editor = org.wia32ide.Windows.MainWindow.work.getCurrentText();
            if (editor != null) selected = editor.task;
        } catch (RuntimeException ignored) { }        // no editor tab is selected
        if (selected == null) selected = App.session().currentTask();
        return selected != null ? selected : tasks.get(0);
    }

    /** The text of an ASM project: what the editor shows (the editor keeps Task.Program equal to its text). */
    public static String asmSource() {
        Task task = asmTask();
        String text = task.Program;
        if (text == null || text.isBlank()) {
            throw new IllegalStateException("\n The program of the task \"" + task.Name + "\" is empty.");
        }
        App.session().generatedCode = text;
        return text;
    }

    /** What goes to the compiler: the translation of an LD project or the text of an ASM project. */
    public static String sourceCode() {
        Project project = App.session().project;
        if (project == null) {
            throw new IllegalStateException("\n The project is not open.");
        }
        if ("ASM".equals(project.Type)) return asmSource();
        if ("LD".equals(project.Type)) return translate();
        throw new IllegalStateException("\n Build is available for LD and ASM projects.");
    }

    // ---------- step 2: writing the file ----------

    /** Writes the code to a file (creating missing folders) and returns the absolute path. */
    public static Path writeAsm(String code, String asmPath) throws IOException {
        Path file = Paths.get(asmPath).toAbsolutePath().normalize();
        if (file.getParent() != null) {
            Files.createDirectories(file.getParent());
        }
        Files.write(file, code.getBytes(StandardCharsets.UTF_8));
        return file;
    }

    // ---------- step 3 + the common run ----------

    /**
     * Full cycle. Translation runs on the calling thread (it reads UI data),
     * so call it from the Swing thread; the compiler run can be moved to {@link #compileFile}.
     */
    public static Result run(BuildSettings settings, Consumer<String> log) {
        Result r = new Result();
        Consumer<String> sink = line -> { r.log.append(line).append('\n'); if (log != null) log.accept(line); };

        String err = settings.validate();
        if (err != null) { r.error = err; return r; }

        try {
            boolean asm = App.session().project != null && "ASM".equals(App.session().project.Type);
            sink.accept(asm ? "\n ASM program of the task \"" + asmTask().Name + "\"..." : "\n Translation LD -> ASM...");
            String code = sourceCode();
            return compileFile(code, settings, sink, r);
        } catch (RuntimeException | IOException e) {
            r.error = e.getMessage() != null ? e.getMessage() : e.toString();
            sink.accept("\n Error: " + r.error);
            return r;
        }
    }


    public static Result compileFile(String code, BuildSettings settings, Consumer<String> log, Result r)
            throws IOException
    {
        if (r == null) r = new Result();
        final Result res = r;

        // log may be null on a direct call; then write only to res.log
        final Consumer<String> emit = (log != null) ? log : line -> res.log.append(line).append('\n');

        Path asm = writeAsm(code, settings.asmPath);
        res.asmFile = asm;
        emit.accept("\n ASM Save: " + asm);

        Path outDir = Paths.get(settings.outputDir).toAbsolutePath().normalize();
        Files.createDirectories(outDir);

        // IMPORTANT: asmArg / outArg go straight to ProcessBuilder as command line arguments.
        // A "\n " prefix (needed only for the log) used to be glued to them, so
        // cmd.exe got a broken path starting with a line break, causing AccessDeniedException
        // in the compiler. Windows separators are replaced with '/', java.nio accepts both.
        String asmArg = asm.toString().replace('\\', '/');
        String outArg = outDir.toString().replace('\\', '/') + "/";

        int exit = new wia32compile(settings.compilerCommand).compile(asmArg, outArg, settings.binName, emit);

        res.binFile = outDir.resolve(settings.binName);
        if (exit != 0) {
            res.error = "\n Compiler exited with code " + exit;
        } else if (!Files.exists(res.binFile)) {
            res.error = "\n The compiler finished without errors, but the file was not found: " + res.binFile;
        } else {
            // Single WIA file: header (ro_end, ram_need, CRC) + image.
            // The bytecode size is computed from the image, without the 32-byte header.
            try {
                byte[] raw = Files.readAllBytes(res.binFile);
                if (WiaImage.isContainer(raw)) {
                    WiaImage.Parsed img = WiaImage.parse(raw);
                    res.binSize = img.image.length;
                    res.ok = true;
                    emit.accept("\n Ready: " + res.binFile);
                    emit.accept("\n Bytecode size: " + res.binSize + " bytes (ro_end=0x"
                            + Integer.toHexString(img.roEnd) + ", ram_need=0x"
                            + Integer.toHexString(img.ramNeed) + ", file " + raw.length + " bytes)");
                } else {
                    // Old compiler: raw .bin + .bin.meta
                    res.binSize = raw.length;
                    res.ok = true;
                    emit.accept("\n Ready: " + res.binFile);
                    Path imageMeta = outDir.resolve(settings.binName + ".meta");
                    if (!Files.isRegularFile(imageMeta)) {
                        emit.accept("\n WARNING: the file has no WIA header and no " + imageMeta
                                + " - update the wia32 compiler (it must write the single image file)");
                    }
                    emit.accept("\n Bytecode size: " + res.binSize + " bytes");
                }
            } catch (IOException | IllegalArgumentException e) {
                res.error = "\n Invalid image file " + res.binFile + ": " + e.getMessage();
            }
        }

        if (res.ok) {
            // Load the symbols first, so that fireBuilt listeners see a ready memory map.
            loadSymbols(res, outDir, settings.binName, emit);
            fireBuilt(res);
        }
        if (!res.ok) emit.accept("\n " + res.error);
        return res;
    }

    private static void loadSymbols(Result res, Path outDir, String binName, Consumer<String> log)
    {
        Path dump = outDir.resolve(binName + "_dump.txt");
        try {
            if (!Files.exists(dump)) {
                log.accept("\n Dump not found, symbols not loaded: " + dump);
                return;
            }
            String text = new String(Files.readAllBytes(dump), StandardCharsets.UTF_8);
            DebugBuild dbg = new DebugBuild(0, 0, 0, 0);
            dbg.loadSymbolsFromDump(text);

            res.symbols = dbg.symbols;
            if (dbg.symbols.isEmpty()) {
                log.accept("\n The dump has no symbols, the project's memory map was not changed");
                return;
            }

            DataMap previous = App.session().project == null ? null : App.session().project.DataMap;
            DataMap fresh = DataMap.of(dbg.symbols);
            App.session().setDataMap(fresh);
            // all vector graphics (ladder blocks and HMI) get their data now; on the UI thread,
            // because the tabs are painting the same figures
            final org.wia32ide.Project.Project built = App.session().project;
            javax.swing.SwingUtilities.invokeLater(() -> org.wia32ide.Project.DataBinding.bindProject(built));
            log.accept("\n Symbols loaded: " + dbg.symbols.size() + ", map hash " + fresh.hash);
            if (previous != null && !previous.isEmpty() && !previous.hash.equals(fresh.hash)) {
                log.accept("\n WARNING: memory layout changed since the previous build. "
                        + "Upload the new firmware before going Online.");
            }
            log.accept("\n Save the project (Ctrl+S) to keep the memory map in the file.");
        } catch (IOException e) {
            log.accept("\n Failed to read dump: " + e.getMessage());
        }
    }
}
