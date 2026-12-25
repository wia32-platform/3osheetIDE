// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.Project;

import java.util.ArrayList;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
// Jackson XML annotations
import com.fasterxml.jackson.dataformat.xml.annotation.JacksonXmlElementWrapper;
import com.fasterxml.jackson.dataformat.xml.annotation.JacksonXmlProperty;

@JsonIgnoreProperties(ignoreUnknown = true) 
public class Project {

    @JsonProperty("Type")
    public String Type;
    
    @JsonProperty("Name")
    public String Name;
    
    @JsonProperty("Description")
    public String Description;
    
    @JsonProperty("DataTypes")
    public String DataTypes;

    @JsonProperty("Variables")
    public String Variables;

    /** Path to the user function block library (XML in the GUnits.xml format); null when not set. */
    @JsonProperty("LibraryPath")
    public String LibraryPath;

    @JsonProperty("CompilerPath")
    public String CompilerPath;


    /**
     * Target device: {@code builtin:<Name>} (shipped with the IDE) or the path of a target XML
     * (relative to the project file). Null = the default built-in target, which is what
     * projects made before targets existed were built for.
     */
    @JsonProperty("TargetRef")
    public String TargetRef;

    /**
     * The operating system the project is built with: the unique {@code Id} of an OS file (see
     * {@code OsCatalog}). It is chosen in the Project Settings and is saved in the project file, so the OS opens
     * with the project; it is not chosen at the build. Null = not stored yet (an old file): the project gets the
     * default OS when it is opened.
     */
    @JsonProperty("OsId")
    public String OsId;

    /** The name of that OS as it was when the project was saved; only for the messages when the OS is not found. */
    @JsonProperty("OsName")
    public String OsName;

    /**
     * The values of the parameters of the OS (parameter Name -> text), set in the Project Settings and saved in the
     * project file. A parameter that is not here takes the default of the OS file.
     */
    @JsonProperty("OsParams")
    public java.util.Map<String, String> OsParams = new java.util.LinkedHashMap<>();

    /** Memory map of the last build (hash + symbol addresses); stored in the XML, not in legacy JSON. */
    @JsonIgnore
    public DataMap DataMap = new DataMap();
    
    // JSON keeps the standard name
    @JsonProperty("Tasks")
    // 1. Creates ONE common parent tag for the whole list
    @JacksonXmlElementWrapper(localName = "Tasks")
    // 2. Sets the name of each element nested in this list
    @JacksonXmlProperty(localName = "Task")
    public List<Task> Tasks;

    public Project() {
        Tasks = new ArrayList<>();
    }

    /** Task by its stable ID, or null. */
    @JsonIgnore
    public Task taskById(int id) {
        if (Tasks == null || id <= 0) return null;
        for (Task t : Tasks) {
            if (t != null && t.Id == id) return t;
        }
        return null;
    }

    /** Next free task ID (greater than every ID in use). */
    @JsonIgnore
    public int nextTaskId() {
        int max = 0;
        if (Tasks != null) {
            for (Task t : Tasks) {
                if (t != null && t.Id > max) max = t.Id;
            }
        }
        return max + 1;
    }

    /** Adds a task and gives it a fresh ID. */
    @JsonIgnore
    public Task addTask(Task task) {
        task.Id = nextTaskId();
        Tasks.add(task);
        return task;
    }

    /**
     * Gives an ID to every task that has none (files saved before IDs existed) or that
     * repeats an ID already used by an earlier task. Existing valid IDs are kept.
     */
    @JsonIgnore
    public void ensureTaskIds() {
        if (Tasks == null) return;
        java.util.Set<Integer> used = new java.util.HashSet<>();
        List<Task> pending = new ArrayList<>();
        for (Task t : Tasks) {
            if (t == null) continue;
            if (t.Id > 0 && used.add(t.Id)) continue;
            pending.add(t);
        }
        int next = used.isEmpty() ? 1 : java.util.Collections.max(used) + 1;
        for (Task t : pending) {
            t.Id = next++;
        }
    }

    @JsonIgnore 
    public String[] getTasksName() {
        List<String> list = new ArrayList<>();
        list.add("Global");
        if (Tasks != null) {
            for (Task task : Tasks) {
                if (task != null && task.Name != null) {
                    list.add(task.Name);
                }
            }
        }
        return list.toArray(new String[0]);
    }
}
