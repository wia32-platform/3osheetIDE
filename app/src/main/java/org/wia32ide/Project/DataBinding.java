// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.Project;

import java.util.List;

import org.wia32ide.App;
import org.wia32ide.FBD.FBD;
import org.wia32ide.GraphicsLib.Figures;
import org.wia32ide.GraphicsLib.OnlineTransform;
import org.wia32ide.LinkUtil.DebugBuild.Symbol;

/**
 * Binds vector graphics ({@link Figures}) to PLC data ({@link Figures#sm}).
 *
 * <p>The symbol table is the project's {@code DataMap}: it is filled by a build and read back
 * from the project file. A symbol is never saved together with a figure, so after every build
 * and every project open all figures are bound again: the figures of ladder blocks (LD tasks)
 * and the figures moved to an HMI (SCH task).
 */
public final class DataBinding {

    private DataBinding() {}

    private static boolean isName(String s) {
        return s != null && !s.isBlank() && !s.equals("null");
    }

    /** The symbol for a variable name, or null (no such variable / project not built yet). */
    public static Symbol symbolFor(String name) {
        if (!isName(name)) { return null; }
        return App.GetSymbol(name);
    }

    /** Binds one figure by its {@link Figures#Value}. Returns true when a symbol was found. */
    public static boolean bind(Figures f) {
        if (f == null) { return false; }
        f.sm = symbolFor(f.Value);
        return f.sm != null;
    }

    /** Binds every figure of an HMI (SCH) task. */
    public static void bindHmi(Task hmi) {
        if (hmi == null || hmi.lists == null) { return; }
        for (Figures f : hmi.lists) { bind(f); }
    }

    /** Binds the figures of every block of a ladder (LD) task. */
    public static void bindLadder(Task ld) {
        if (ld == null) { return; }
        List<FBD> blocks = ld.fbds();
        if (blocks == null) { return; }
        // in program order, so that the parameters of a function are bound to their buffers
        OnlineTransform.onlineAll(blocks);
    }

    /** Binds the graphics of one task, whatever its type. */
    public static void bindTask(Task t) {
        if (t == null) { return; }
        if ("SCH".equals(t.Type)) { bindHmi(t); }
        else if ("LD".equals(t.Type)) { bindLadder(t); }
    }

    /** Binds the graphics of all tasks of the project (call after a build and after opening a project). */
    public static void bindProject(Project p) {
        if (p == null || p.Tasks == null) { return; }
        for (Task t : p.Tasks) {
            try {
                bindTask(t);
            } catch (RuntimeException ex) {
                // one broken block must not stop the binding of the others
                System.err.println("Data binding failed for task " + (t == null ? "?" : t.Name) + ": " + ex);
            }
        }
    }
}