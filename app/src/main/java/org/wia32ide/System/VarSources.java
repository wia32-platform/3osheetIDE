// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.System;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import org.wia32ide.Project.Project;
import org.wia32ide.System.StartOpenSystem.LD_Unit;
import org.wia32ide.System.StartOpenSystem.Model;
import org.wia32ide.System.StartOpenSystem.OS;
import org.wia32ide.System.StartOpenSystem.OsCatalog;
import org.wia32ide.System.StartOpenSystem.Target;
import org.wia32ide.System.StartOpenSystem.Targets;

/**
 * What the "Vars" dialog offers as available variables.
 *
 * <p>It is the same set of declarations the build puts into the program:
 * <ul>
 *   <li>the data of the operating system of the project ({@code Project.OsId}): its {@code variables} and
 *       {@code objects}, linked with the project's target device (e.g. {@code system} with
 *       {@code system.emodule_.AI0}) - group {@link #SYSTEM}, titled with the name of the OS;</li>
 *   <li>the variables declared in the project - group {@link #PROJECT};</li>
 *   <li>data types: of the function blocks (built-in model and user library), of the OS
 *       and of the project. Types decide how a structure is expanded into its fields, so a
 *       variable like {@code valve: Valve} shows {@code Valve_Cmd}, {@code Valve_Pos}, ...
 *       even though the {@code Valve} type is declared by a library block and not in the project.</li>
 * </ul>
 */
public final class VarSources {

    public static final String PROJECT = "Project";
    public static final String SYSTEM  = "System";

    private VarSources() {}

    /** One branch of the variables tree. */
    public static final class Group {
        public final String title;
        public final List<VarCatalog.Node> nodes;
        /** Why the group could not be built (shown instead of variables), or null. */
        public final String warning;

        Group(String title, List<VarCatalog.Node> nodes, String warning) {
            this.title = title;
            this.nodes = nodes;
            this.warning = warning;
        }
    }

    /**
     * The OS of the project (its Id and settings are stored in the project file) put together with the project's
     * target - exactly what the build uses (the same {@link OsCatalog#forProject}, {@link Targets#resolve} and
     * {@link Targets#link}).
     *
     * @throws IOException           the target cannot be loaded or is not chosen, or the OS is not available
     * @throws IllegalStateException the OS asks for a slot that the target does not have
     */
    public static OS linkedOs(Model model, Project project, String projectPath) throws IOException {
        Target target = Targets.resolve(project == null ? null : project.TargetRef, projectPath);
        return Targets.link(OsCatalog.forProject(project, model), target);
    }

    /**
     * The OS of the project without the target: the places that depend on the device stay empty. Used to show
     * the OS data when the target is not chosen or cannot be read.
     */
    public static OS osWithoutTarget(Model model, Project project) throws IOException {
        return OsCatalog.forProject(project, model);
    }

    /** The declaration of the data of the OS as one text (its {@code variables}, then {@code objects}), "" when none. */
    public static String osDataText(OS os) {
        StringBuilder sb = new StringBuilder();
        if (os != null) {
            if (os.variables != null && !os.variables.isBlank()) { sb.append(os.variables.strip()).append('\n'); }
            if (os.objects != null && !os.objects.isBlank()) { sb.append(os.objects.strip()).append('\n'); }
        }
        return sb.toString();
    }

    /**
     * All data type declarations as one text. A later declaration of the same type wins,
     * so the order is: block types, OS types, project types.
     */
    public static String typesText(Model model, List<LD_Unit> userUnits, OS os, String projectTypes) {
        StringBuilder sb = new StringBuilder();
        appendUnitTypes(sb, model == null ? null : model.LD);
        appendUnitTypes(sb, userUnits);
        if (os != null) { append(sb, os.types); }
        append(sb, projectTypes);
        return sb.toString();
    }

    /**
     * The branches of the tree: the project's variables first, then the OS objects.
     * A branch without variables and without a warning is left out.
     *
     * @param os        the linked OS, or null when it is not available
     * @param osWarning why the OS is not available (shown in the System branch), or null
     */
    public static List<Group> groups(Model model, List<LD_Unit> userUnits, OS os, String osWarning,
                                     String projectTypes, String projectVars) {
        String types = typesText(model, userUnits, os, projectTypes);

        List<Group> groups = new ArrayList<>();

        List<VarCatalog.Node> project = VarCatalog.build(types, projectVars == null ? "" : projectVars);
        if (!project.isEmpty()) {
            groups.add(new Group(PROJECT, project, null));
        }

        StringBuilder osText = new StringBuilder();
        if (os != null) {
            append(osText, os.variables);      // the declaration of the data of the OS,
            append(osText, os.objects);        // then what is set up in it
        }
        List<VarCatalog.Node> system = VarCatalog.build(types, osText.toString());
        if (!system.isEmpty() || osWarning != null) {
            String title = (os == null || os.Name == null || os.Name.isBlank()) ? SYSTEM : SYSTEM + " (OS " + os.Name.strip() + ")";
            groups.add(new Group(title, system, osWarning));
        }
        return groups;
    }

    /**
     * The types of the function blocks as one text for reading (the Types list of the Vars window): the types of
     * each block under a comment with the name of the block. Blocks without types are left out; "" when none has.
     */
    public static String unitTypesText(List<LD_Unit> units) {
        StringBuilder sb = new StringBuilder();
        if (units != null) {
            for (LD_Unit u : units) {
                if (u == null || u.types == null || u.types.isBlank()) { continue; }
                if (sb.length() > 0) { sb.append('\n'); }
                sb.append("/* ").append(u.Name).append(" */\n").append(u.types.strip()).append('\n');
            }
        }
        return sb.toString();
    }

    private static void appendUnitTypes(StringBuilder sb, List<LD_Unit> units) {
        if (units == null) { return; }
        for (LD_Unit u : units) {
            if (u != null) { append(sb, u.types); }
        }
    }

    private static void append(StringBuilder sb, String text) {
        if (text != null && !text.isBlank()) { sb.append(text).append('\n'); }
    }
}
