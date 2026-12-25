// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.Windows;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import org.wia32ide.App;
import org.wia32ide.AppSession;
import org.wia32ide.Compile.BuildSettings;
import org.wia32ide.LinkUtil.DebugBuild;
import org.wia32ide.LinkUtil.DeviceController;
import org.wia32ide.Project.Project;
import org.wia32ide.Project.Task;
import org.wia32ide.System.IoVariables;
import org.wia32ide.System.StartOpenSystem.OS;
import org.wia32ide.System.StartOpenSystem.OsCatalog;
import org.wia32ide.System.StartOpenSystem.OsParameter;
import org.wia32ide.System.StartOpenSystem.Target;
import org.wia32ide.System.StartOpenSystem.Targets;
import org.wia32ide.System.VarCatalog;
import org.wia32ide.System.VarSources;

/**
 * What the project tree shows in the branches "Global Variables" and "System Info": the inputs, the outputs and the
 * system variables of the project, and the facts about the project, its target, its OS, the build and the device.
 * It only reads; the tree builds its nodes from the {@link Item}s.
 */
final class ProjectInfo {

    private ProjectInfo() {}

    /** One line of the tree. A line with {@link #copy} is a variable: its name can be copied. */
    static final class Item {
        final String text;
        /** The name of the variable, or null for a plain line. */
        final String copy;
        final List<Item> children = new ArrayList<>();

        Item(String text) {
            this(text, null);
        }

        Item(String text, String copy) {
            this.text = text;
            this.copy = copy;
        }

        Item add(Item child) {
            children.add(child);
            return this;
        }

        /** What stays the same when the text changes ("OS: Hybrid" -> "OS"); used to keep a branch open. */
        String key() {
            int i = text.indexOf(':');
            return i > 0 ? text.substring(0, i) : text;
        }

        @Override
        public String toString() {
            return text;
        }
    }

    // ================================================================== Global Variables

    /** Inputs, Outputs and System: what the target and the OS of the project offer. */
    static List<Item> globalVariables() {
        Item in = new Item("Inputs");
        Item out = new Item("Outputs");
        Item sys = new Item("System");
        List<Item> all = List.of(in, out, sys);
        try {
            AppSession s = App.session();
            Project p = s.project;
            Target target = Targets.resolve(p == null ? null : p.TargetRef, s.projectPath);
            OS os = Targets.link(OsCatalog.forProject(p, s.model), target);

            List<VarSources.Group> groups = VarSources.groups(s.model, s.userUnits(), os, null,
                    p == null ? "" : p.DataTypes, "");
            List<VarCatalog.Node> osVars = new ArrayList<>();
            for (VarSources.Group g : groups) {
                if (g.title.startsWith(VarSources.SYSTEM)) osVars.addAll(g.nodes);
            }
            IoVariables.Result r = IoVariables.classify(target.slots.get("SCAN_IN"), target.slots.get("SCAN_OUT"), osVars);
            fill(in, r.inputs, "(the target has no inputs: nothing in its SCAN_IN)");
            fill(out, r.outputs, "(the target has no outputs: nothing in its SCAN_OUT)");
            fill(sys, r.system, "(the OS has no system variables)");
            // Some targets declare PLC I/O arrays directly as XML elements instead of
            // mentioning them in SCAN_IN/SCAN_OUT. Show those declarations as well.
            for (Target.IoDeclaration d : target.ioDeclarations) {
                Item branch = ("Q_V".equals(d.category) || "QA_V".equals(d.category)) ? out : in;
                branch.children.removeIf(x -> x.text.startsWith("(the target has no "));
                branch.add(new Item(d.declaration, d.declaration.replaceAll("\\[.*$", "")));
            }
        } catch (IOException | RuntimeException e) {
            String why = reason(e);
            for (Item i : all) i.add(new Item(why));
        }
        return all;
    }

    private static void fill(Item branch, List<IoVariables.Var> vars, String none) {
        if (vars.isEmpty()) {
            branch.add(new Item(none));
            return;
        }
        for (IoVariables.Var v : vars) branch.add(new Item(v.toString(), v.path));
    }

    private static String reason(Exception e) {
        String m = e.getMessage();
        if (Targets.NOT_SELECTED.equals(m)) return "(choose the target device: right-click System Info)";
        return "(" + (m == null ? e.toString() : m.strip()) + ")";
    }

    // ================================================================== System Info

    /** The project, the target, the OS, the build and the device. */
    static List<Item> systemInfo() {
        List<Item> list = new ArrayList<>();
        list.add(guard("Project", ProjectInfo::project));
        list.add(guard("Target", ProjectInfo::target));
        list.add(guard("OS", ProjectInfo::os));
        list.add(guard("Build", ProjectInfo::build));
        list.add(guard("Device", ProjectInfo::device));
        return list;
    }

    private interface Section {
        Item get() throws IOException;
    }

    /** A section that fails shows the reason instead of breaking the whole branch. */
    private static Item guard(String name, Section section) {
        try {
            return section.get();
        } catch (IOException | RuntimeException e) {
            return new Item(name + ": (error: " + (e.getMessage() == null ? e.toString() : e.getMessage().strip()) + ")");
        }
    }

    private static Item project() {
        AppSession s = App.session();
        Project p = s.project;
        Item it = new Item("Project: " + (p == null || p.Name == null ? "(none)" : p.Name));
        if (p == null) return it;
        if (p.Type != null && !p.Type.isBlank()) it.add(new Item("Type: " + p.Type));

        int tasks = p.Tasks == null ? 0 : p.Tasks.size();
        Item t = new Item("Tasks: " + tasks);
        if (p.Tasks != null) {
            for (Task task : p.Tasks) {
                if (task != null) t.add(new Item(task.Name + (task.Type == null ? "" : "  (" + task.Type + ")")));
            }
        }
        it.add(t);

        int builtIn = 0;
        if (s.model != null && s.model.LD != null) builtIn = s.model.LD.size();
        boolean lib = p.LibraryPath != null && !p.LibraryPath.isBlank();
        Item fb = new Item("Function blocks: " + builtIn + " built-in" + (lib ? ", " + s.userUnits().size() + " in the library" : ""));
        if (lib) {
            String err = s.userLibraryError();
            fb.add(new Item("Library: " + p.LibraryPath));
            if (err != null) fb.add(new Item("(library error: " + err.strip() + ")"));
        } else {
            fb.add(new Item("(no library set)"));
        }
        it.add(fb);

        if (p.Description != null && !p.Description.isBlank()) {
            String first = p.Description.strip().split("\\R", 2)[0];
            it.add(new Item("Description: " + first));
        }
        return it;
    }

    private static Item target() throws IOException {
        AppSession s = App.session();
        Project p = s.project;
        String ref = p == null ? null : p.TargetRef;
        if (Targets.isNone(ref)) return new Item("Target: (not selected)");
        Target t;
        try {
            t = Targets.resolve(ref, s.projectPath);
        } catch (IOException e) {
            if (Targets.NOT_SELECTED.equals(e.getMessage())) return new Item("Target: (not selected)");
            throw e;
        }
        Item it = new Item("Target: " + t.Name);
        if (t.Device != null && !t.Device.isBlank()) it.add(new Item("Device: " + t.Device));
        if (t.Core != null && !t.Core.isBlank()) it.add(new Item("Core: " + t.Core));
        if (t.Version > 0) it.add(new Item("Version: " + trimNumber(t.Version)));
        if (t.Description != null && !t.Description.isBlank()) it.add(new Item(t.Description.strip().split("\\R", 2)[0]));
        return it;
    }

    private static Item os() throws IOException {
        AppSession s = App.session();
        Project p = s.project;
        String id = p == null ? null : p.OsId;
        if (id == null || id.isBlank()) return new Item("OS: (not selected)");

        if (OsCatalog.EMBEDDED_REF.equals(id.strip())) {
            Item it = new Item("OS: (model file)");
            return it;
        }
        OsCatalog.Entry e = OsCatalog.find(id);
        if (e == null) return new Item("OS: (not found: " + id.strip() + ")");

        OS os = OsCatalog.describe(s.model, id);
        Item it = new Item("OS: " + e.name);
        it.add(new Item("Id: " + e.id));
        if (os.Version > 0) it.add(new Item("Version: " + trimNumber(os.Version) + (os.Date == null || os.Date.isBlank() ? "" : "  (" + os.Date.strip() + ")")));
        if (e.description != null && !e.description.isBlank()) it.add(new Item(e.description.strip()));

        if (os.hasParameters()) {
            Item prm = new Item("Settings");
            for (OsParameter prop : os.InParameter) {
                prm.add(new Item(parameterLine(prop, p.OsParams)));
            }
            it.add(prm);
        }
        return it;
    }

    private static String parameterLine(OsParameter prop, java.util.Map<String, String> values) {
        String label = prop.Label == null ? prop.Name : prop.Label.strip().replaceAll(":$", "");
        String value;
        try {
            String v = prop.effective(values);
            switch (prop.Type) {
                case BOOL:
                    value = "1".equals(v) ? "yes" : "no";
                    break;
                case CHOICE:
                    value = v;
                    for (OsParameter.Option o : prop.Options) if (o.value.equals(v)) value = o.label;
                    break;
                default:
                    value = v + (prop.Unit == null || prop.Unit.isBlank() ? "" : " " + prop.Unit);
            }
        } catch (IllegalArgumentException ex) {
            value = "(" + ex.getMessage() + ")";
        }
        return label + ": " + value;
    }

    private static Item build() {
        BuildSettings b = BuildSettings.load();
        boolean dme = b.dme;
        Item it = new Item("Build: " + (dme ? "DME" : "standard"));
        it.add(new Item("Compiler: " + (dme ? org.wia32ide.Childwindows.BuildDialogs.BuildOptions.DME_COMPILER : b.compilerCommand)));

        Project p = App.session().project;
        List<DebugBuild.Symbol> syms = p == null || p.DataMap == null ? null : p.DataMap.symbols;
        if (syms == null || syms.isEmpty()) {
            it.add(new Item("Last build: (not built yet)"));
            return it;
        }
        long lo = Long.MAX_VALUE, hi = Long.MIN_VALUE;
        for (DebugBuild.Symbol y : syms) {
            lo = Math.min(lo, y.Address & 0xFFFFFFFFL);
            hi = Math.max(hi, (y.Address & 0xFFFFFFFFL) + Math.max(1, y.size));
        }
        Item last = new Item("Last build");
        last.add(new Item("Variables in the memory map: " + syms.size()));
        last.add(new Item("Data memory used: " + (hi - lo) + " bytes"));
        String h = p.DataMap.hash == null ? "" : p.DataMap.hash.strip();
        if (!h.isEmpty()) last.add(new Item("Map hash: " + h.substring(0, Math.min(8, h.length()))));
        it.add(last);
        return it;
    }

    private static Item device() {
        DeviceController d = App.device();
        String state;
        switch (d.mode()) {
            case ONLINE:    state = "online (live values)"; break;
            case UPLOADING: state = "loading the program"; break;
            case STARTING:  state = "starting"; break;
            default:        state = d.isConnected() ? "connected" : "not connected";
        }
        return new Item("Device: " + state);
    }

    private static String trimNumber(double v) {
        return v == Math.rint(v) ? String.valueOf((long) v) : String.valueOf(v);
    }
}
