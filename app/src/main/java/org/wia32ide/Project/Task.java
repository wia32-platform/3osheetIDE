// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.Project;

import java.util.List;
import org.wia32ide.FBD.FBD;
import org.wia32ide.GraphicsLib.Figures;
import org.wia32ide.LDscript.LDInstruction;
import org.wia32ide.LDscript.LDSyntaxException;
import org.wia32ide.LDscript.LDParser;
import org.wia32ide.System.GetCompile;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
// XML annotations
import com.fasterxml.jackson.dataformat.xml.annotation.JacksonXmlElementWrapper;
import com.fasterxml.jackson.dataformat.xml.annotation.JacksonXmlProperty;
import com.fasterxml.jackson.dataformat.xml.annotation.JacksonXmlCData;

public class Task {

    // Name must be an attribute: Name="..."
    @JsonProperty("Name")
    @JacksonXmlProperty(localName = "Name", isAttribute = true)
    public String Name;

    // Type must be an attribute: Type="..."
    @JsonProperty("Type")
    @JacksonXmlProperty(localName = "Type", isAttribute = true)
    public String Type;

    /**
     * Stable ID of the task inside the project (1, 2, 3...; 0 = not assigned yet).
     * Never reused after a task is removed; saved as the {@code Id} attribute.
     */
    @JsonProperty("Id")
    @JacksonXmlProperty(localName = "Id", isAttribute = true)
    public int Id;

    /**
     * HMI (SCH): size of the whole scheme = maximum minus minimum coordinate of all its figures,
     * measured when the scheme is saved from the editor (0 = not measured yet). Saved as attributes.
     */
    @JsonProperty("Width")
    @JacksonXmlProperty(localName = "Width", isAttribute = true)
    public int Width;

    @JsonProperty("Height")
    @JacksonXmlProperty(localName = "Height", isAttribute = true)
    public int Height;

    // Variables stay a regular nested tag, protected with CDATA
    @JsonProperty("Variables")
    @JacksonXmlProperty(localName = "Variables")
    @JacksonXmlCData
    public String Variables;
    
    // The program is also a nested tag protected with CDATA (preserves ST/LD logic)
    @JsonProperty("Program")
    @JacksonXmlProperty(localName = "Program")
    @JacksonXmlCData
    @JsonSerialize(using = Base64Serializer.class)
    @JsonDeserialize(using = Base64Deserializer.class)
    public String Program;

    // Nested graphics lists: one <lists> tag with <Item> elements inside
    @JsonProperty("lists")
    @JacksonXmlElementWrapper(localName = "lists")
    @JacksonXmlProperty(localName = "Item")
    public List<Figures> lists;

    /** Parsed blocks of the program (cache; not saved). Use {@link #fbds()} to read it. */
    @JsonIgnore
    public transient List<FBD> fbds;

    /** Blocks of the program; built on first use. Does not depend on any tab. */
    @JsonIgnore
    public List<FBD> fbds() {
        if (fbds == null) { refreshFbd(); }
        return fbds;
    }

    /** Listeners notified after the block list was rebuilt (not saved). */
    @JsonIgnore
    private final transient java.util.List<Runnable> fbdListeners = new java.util.concurrent.CopyOnWriteArrayList<>();

    /** Subscribe to block list changes (blocks added, removed, operands changed). */
    public void addFbdListener(Runnable r) { if (r != null) fbdListeners.add(r); }

    public void removeFbdListener(Runnable r) { fbdListeners.remove(r); }

    private void fireFbdChanged() {
        if (fbdListeners.isEmpty()) return;
        Runnable notify = () -> { for (Runnable r : fbdListeners) r.run(); };
        if (javax.swing.SwingUtilities.isEventDispatchThread()) notify.run();
        else javax.swing.SwingUtilities.invokeLater(notify);
    }

    /** Number of "real" blocks: service blocks (INF, START, END, ENRG) are not counted. */
    @JsonIgnore
    public int countFbds() {
        int n = 0;
        List<FBD> list = fbds();
        if (list == null) return 0;
        for (FBD f : list) {
            String name = f.instruction == null ? null : f.instruction.name;
            if (name == null) continue;
            if (name.equals("INF")   || 
              name.equals("START")   ||
              name.equals("END")||
              name.equals("COMMENT") ||
              name.equals("BST")     ||
              name.equals("NXB")     ||
              name.equals("BND")     || 
              name.equals("ENRG")) continue;
            n++;
        }
        return n;
    }

    /** Error of the program text found by the last {@link #refreshFbd()}, null when the text is correct (not saved). */
    @JsonIgnore
    private transient String programError;

    @JsonIgnore
    public String getProgramError() { return programError; }

    /**
     * Rebuilds the block list from {@link #Program}. A program with an error gets an empty list and
     * {@link #getProgramError()} tells what is wrong; the text itself is never changed. The build
     * ({@link #getFBD}) throws {@link LDSyntaxException} instead.
     */
    @JsonIgnore
    public List<FBD> refreshFbd() {
        try {
            fbds = getFBD(org.wia32ide.App.session().model);
            programError = null;
        } catch (LDSyntaxException e) {
            fbds = new java.util.ArrayList<>();
            programError = e.getMessage();
        }
        fireFbdChanged();
        return fbds;
    }

    // ---- undo / redo of the program text (LD editing; not saved) ----
    private static final int HISTORY_LIMIT = 200;

    @JsonIgnore
    private final transient java.util.LinkedList<String> undoStack = new java.util.LinkedList<>();
    @JsonIgnore
    private final transient java.util.LinkedList<String> redoStack = new java.util.LinkedList<>();

    /** Replaces the program text and rebuilds the block list. The previous text goes to the undo history. */
    public void updateProgram(String program) {
        if (!java.util.Objects.equals(this.Program, program)) {
            undoStack.push(this.Program);
            if (undoStack.size() > HISTORY_LIMIT) { undoStack.removeLast(); }
            redoStack.clear();
        }
        this.Program = program;
        refreshFbd();
    }

    @JsonIgnore
    public boolean canUndo() { return !undoStack.isEmpty(); }

    @JsonIgnore
    public boolean canRedo() { return !redoStack.isEmpty(); }

    /** Returns the program to the previous text; false when there is nothing to undo. */
    public boolean undo() {
        if (undoStack.isEmpty()) { return false; }
        redoStack.push(this.Program);
        this.Program = undoStack.pop();
        refreshFbd();
        return true;
    }

    /** Repeats the change that was undone; false when there is nothing to redo. */
    public boolean redo() {
        if (redoStack.isEmpty()) { return false; }
        undoStack.push(this.Program);
        this.Program = redoStack.pop();
        refreshFbd();
        return true;
    }

    /** Forgets the history (e.g. when the program is replaced by something unrelated). */
    public void clearHistory() { undoStack.clear(); redoStack.clear(); }

    /** Program text regenerated from the current blocks (used after block operands change). */
    @JsonIgnore
    public String buildProgramText() {
       String str = "";
        for (FBD fbd : fbds()) {
            str += fbd.instruction.toString() + " ";
        }
       // str += " END;";
        return str;
    }

    @JsonIgnore
    public List<FBD> getFBD(org.wia32ide.System.StartOpenSystem.Model instructionModel) {


        try {
            LDParser ldps = new LDParser(Program);
            List<LDInstruction> prsd = ldps.getParsedInstructions();

            return GetCompile.responseCompile(prsd, org.wia32ide.App.session().model);
        } catch (LDSyntaxException e) {
            throw e.locate(Program, "Task '" + Name + "'");
        }
    }

    /** @deprecated Pass the instruction model explicitly to avoid hidden global state. */
    @Deprecated
    @JsonIgnore
    public List<FBD> getFBD() {
        return getFBD(org.wia32ide.App.session().model);
    }
}