// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import org.wia32ide.FBD.FBD;
import org.wia32ide.LinkUtil.DebugBuild;
import org.wia32ide.Project.DataMap;
import org.wia32ide.Project.Project;
import org.wia32ide.Project.Task;
import org.wia32ide.Project.UserLibrary;
import org.wia32ide.System.StartOpenSystem.LD_Unit;
import org.wia32ide.System.StartOpenSystem.Model;

/**
 * Mutable state belonging to the currently open 3osheet workspace.
 *
 * This is an initial extraction of App's shared state. Fields intentionally
 * remain mutable while existing UI workflows are migrated incrementally.
 */
public final class AppSession {
    public Project project;
    public Model model;
    public String instructionViews;
    public FBD selectedFbdStart;
    public FBD selectedFbdEnd;
    public int state;
    public short viewState = 2;
    public String projectPath;
    public String generatedCode;

    /**
     * ID ({@link Task#Id}) of the task being worked on, -1 = none. The UI keeps it up to date
     * (selected tab), but everything that needs "the current task" reads it from here and
     * does not depend on the tabs.
     */
    public int currentTaskId = -1;

    /** Task by its stable ID, or null. */
    public Task taskById(int id) {
        return project == null ? null : project.taskById(id);
    }

    /** The task selected by {@link #currentTaskId}, or null. */
    public Task currentTask() {
        return taskById(currentTaskId);
    }

    public void setCurrentTask(Task task) {
        currentTaskId = task == null ? -1 : task.Id;
    }

    /** ID of the first task of the given type ("LD", "ASM", ...), or -1. */
    public int firstTaskIdOfType(String type) {
        if (project == null || project.Tasks == null) return -1;
        for (Task t : project.Tasks) {
            if (t != null && type.equals(t.Type)) return t.Id;
        }
        return -1;
    }

    /** Symbols (name -> address) of the open project: always the project's own DataMap. */
    public List<DebugBuild.Symbol> symbols() {
        if (project == null || project.DataMap == null) {
            return new ArrayList<>();
        }
        return project.DataMap.symbols;
    }

    /** Stores a new memory map in the open project (after a build). */
    public void setDataMap(DataMap map) {
        if (project != null) {
            project.DataMap = map == null ? new DataMap() : map;
        }
    }
    // ---- user function block library (path is stored in Project.LibraryPath) ----
    private List<LD_Unit> userUnits = new ArrayList<>();
    private String userLibraryError;
    private Project userUnitsProject;
    private String userUnitsKey;

    /**
     * Function blocks of the project's user library. Loaded lazily and again whenever the project,
     * its library path or its file location changes; {@link #reloadUserUnits()} forces a re-read.
     */
    public synchronized List<LD_Unit> userUnits() {
        String key = (project == null ? null : project.LibraryPath) + "|" + projectPath;
        if (userUnitsProject != project || !Objects.equals(userUnitsKey, key)) {
            reloadUserUnits();
        }
        return userUnits;
    }

    /** Re-reads the library file; on failure the list is empty and {@link #userLibraryError()} says why. */
    public synchronized void reloadUserUnits() {
        userUnitsProject = project;
        userUnitsKey = (project == null ? null : project.LibraryPath) + "|" + projectPath;
        userLibraryError = null;
        userUnits = new ArrayList<>();
        if (project == null || project.LibraryPath == null || project.LibraryPath.isBlank()) return;
        try {
            userUnits = UserLibrary.load(project.LibraryPath, projectPath);
        } catch (java.io.IOException | RuntimeException e) {
            userLibraryError = e.getMessage();
        }
    }

    /** Why the library could not be read (null when it was read, or when there is none). */
    public synchronized String userLibraryError() {
        userUnits();
        return userLibraryError;
    }

    /** The {@code types} texts of all function blocks: the built-in model first, then the user library. */
    public List<String> unitTypeTexts() {
        List<String> texts = new ArrayList<>();
        if (model != null && model.LD != null) {
            for (LD_Unit u : model.LD) {
                if (u != null && u.types != null && !u.types.isBlank()) texts.add(u.types);
            }
        }
        for (LD_Unit u : userUnits()) {
            if (u != null && u.types != null && !u.types.isBlank()) texts.add(u.types);
        }
        return texts;
    }

    /** Function block by name: the built-in model first, then the user library. */
    public LD_Unit findUnit(String name) {
        if (name == null) return null;
        if (model != null && model.LD != null) {
            for (LD_Unit u : model.LD) {
                if (u != null && name.equals(u.Name)) return u;
            }
        }
        for (LD_Unit u : userUnits()) {
            if (u != null && name.equals(u.Name)) return u;
        }
        return null;
    }

    /** Written by the device thread, read by the painting thread. */
    public volatile boolean IsOnline;
}
