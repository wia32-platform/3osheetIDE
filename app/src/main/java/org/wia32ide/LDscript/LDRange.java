// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.LDscript;

import java.util.List;

import org.wia32ide.LDscript.LDInstruction.LDTypes;

/**
 * The piece of the program text that belongs to an instruction:
 * SRG / ENRG - the whole rung, BST / BND - the whole branch block (nested blocks included),
 * any other instruction - only itself.
 */
public final class LDRange {

    private static final String EMPTY_RUNG = "@SRG(); @ENRG();";

    /** Positions in the program text: start inclusive, end exclusive. */
    public final int start, end;

    private LDRange(int start, int end) {
        this.start = start;
        this.end = end;
    }

    /**
     * @param program text of the program
     * @param at      StartIndex of the selected instruction
     * @return null if there is no instruction at {@code at} or it has no pair
     */
    public static LDRange of(String program, int at) {
        List<LDInstruction> list = new LDParser(program).getParsedInstructions();
        int i = indexAt(list, at);
        if (i < 0) { return null; }

        switch (list.get(i).type) {
            case SRG:  return pair(list, i, LDTypes.ENRG, 1);
            case ENRG: return pair(list, i, LDTypes.SRG, -1);
            case BST:  return pair(list, i, LDTypes.BND, 1);
            case BND:  return pair(list, i, LDTypes.BST, -1);
            default:   return new LDRange(list.get(i).StartIndex, list.get(i).EndIndex);
        }
    }

    /** The program without this range. The last rung is replaced by an empty one, so that the diagram can still be edited. */
    public String removeFrom(String program) {
        String removed = program.substring(start, end);
        String head = program.substring(0, start);
        String tail = program.substring(end);
        boolean lastRung = removed.startsWith("@SRG")
                && new LDParser(head + tail).getParsedInstructions().stream().noneMatch(x -> x.type == LDTypes.SRG);
        return head + (lastRung ? EMPTY_RUNG : "") + tail;
    }

    /**
     * The order of a rung: only SRG or another INF may stand before an INF.
     *
     * @return false if the change from {@code before} to {@code after} puts anything else before an INF
     */
    public static boolean keepsInfFirst(String before, String after) {
        try {
            return misplacedInf(after) <= misplacedInf(before);
        } catch (LDSyntaxException e) {
            return true;    // a wrong text is kept and reported by the task
        }
    }

    private static int misplacedInf(String program) {
        List<LDInstruction> list = new LDParser(program).getParsedInstructions();
        int count = 0;
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).type != LDTypes.INF) { continue; }
            LDTypes previous = i == 0 ? null : list.get(i - 1).type;
            if (previous != LDTypes.SRG && previous != LDTypes.INF) { count++; }
        }
        return count;
    }

    /**
     * Where to paste {@code text} when the instruction at {@code at} is selected: a rung goes after the
     * selected rung, anything else after the selected instruction, but never behind the end of its rung.
     *
     * @return -1 if there is no instruction at {@code at} or the text cannot be inserted there
     */
    public static int pasteIndex(String program, int at, String text) {
        List<LDInstruction> list = new LDParser(program).getParsedInstructions();
        int i = indexAt(list, at);
        if (i < 0) { return -1; }
        LDInstruction selected = list.get(i);

        if (!text.trim().startsWith("@SRG")) {
            // only a new rung may follow the end of a rung
            if (selected.type == LDTypes.ENRG) { return -1; }
            String result = new StringBuilder(program).insert(selected.EndIndex, text).toString();
            return keepsInfFirst(program, result) ? selected.EndIndex : -1;
        }
        if (selected.type == LDTypes.ENRG) { return selected.EndIndex; }
        for (int k = i; k >= 0; k--) {
            if (list.get(k).type == LDTypes.SRG) {
                LDRange rung = pair(list, k, LDTypes.ENRG, 1);
                return rung != null && rung.end >= selected.EndIndex ? rung.end : selected.EndIndex;
            }
        }
        return selected.EndIndex;
    }

    private static int indexAt(List<LDInstruction> list, int at) {
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).StartIndex == at) { return i; }
        }
        return -1;
    }

    /** Searches from {@code from} in direction {@code step} for the matching instruction, counting nesting. */
    private static LDRange pair(List<LDInstruction> list, int from, LDTypes closing, int step) {
        LDTypes opening = list.get(from).type;
        int depth = 0;
        for (int i = from; i >= 0 && i < list.size(); i += step) {
            LDTypes type = list.get(i).type;
            if (type == opening) {
                depth++;
            } else if (type == closing && --depth == 0) {
                LDInstruction a = list.get(Math.min(from, i));
                LDInstruction b = list.get(Math.max(from, i));
                return new LDRange(a.StartIndex, b.EndIndex);
            }
        }
        return null;
    }
}
