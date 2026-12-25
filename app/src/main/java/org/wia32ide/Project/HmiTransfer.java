// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.Project;

import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.wia32ide.FBD.FBD;
import org.wia32ide.GraphicsLib.Figures;
import org.wia32ide.GraphicsLib.OnlineTransform;
import org.wia32ide.System.StartOpenSystem.LD_Unit;

/**
 * Moves the drawing of a ladder block onto an HMI (SCH) task, and moves such blocks around the
 * HMI canvas. Works on the model only (Task / Figures), it does not depend on any tab.
 *
 * <p>Each copy keeps a reference to the same {@link Figures#sm} symbol as the original, so it
 * receives the PLC data too. The symbol is not saved in the project file.
 *
 * <p>Every figure copied from one ladder block gets the same {@link Figures#Block} id, so the
 * whole block can be dragged as one object. {@link Figures#Group} of the figures is left as it is.
 */
public final class HmiTransfer {

    private HmiTransfer() {}

    /** Separator of the variables in {@link Figures#BlockArgs}. */
    private static final String ARG_SEP = ";";

    private static boolean isName(String s) {
        return s != null && !s.isBlank() && !s.equals("null");
    }

    /** True when the element has graphics and its first variable is filled in. */
    public static boolean canMove(FBD fbd) {
        return fbd != null
                && fbd.lists != null && !fbd.lists.isEmpty()
                && fbd.instruction != null
                && fbd.instruction.operands != null && !fbd.instruction.operands.isEmpty()
                && isName(fbd.instruction.operands.get(0));
    }

    /**
     * Copies the block's figures into {@code target}: placeholders ({@code this}, {@code argumentN})
     * are replaced by the block's real variables, and all copies get one new Block id.
     * The ladder block itself is not changed.
     *
     * @return the Block id given to the copies
     * @throws IllegalArgumentException when the block cannot be moved (message is meant for the user)
     */
    public static String move(FBD fbd, Task target) {
        if (target == null || !"SCH".equals(target.Type)) {
            throw new IllegalArgumentException("The target is not an HMI (SCH) task.");
        }
        if (fbd == null || fbd.lists == null || fbd.lists.isEmpty()) {
            throw new IllegalArgumentException("This element has no graphics to move.");
        }
        if (!canMove(fbd)) {
            throw new IllegalArgumentException("Fill in the block's variables first.");
        }
        List<String> operands = fbd.instruction.operands;
        if (target.lists == null) {
            target.lists = new ArrayList<>();
        }

        Set<String> used = blockIds(target);
        String base = fbd.instruction.name == null || fbd.instruction.name.isBlank() ? "Block" : fbd.instruction.name;
        int n = 1;
        while (used.contains(base + "_" + n)) { n++; }
        String id = base + "_" + n;

        // cascade the new blocks so they do not land exactly on top of each other
        int offset = 30 + 30 * (used.size() % 10);

        List<Figures> copies = new ArrayList<>();
        for (Figures fg : fbd.lists) {
            if (fg == null) { continue; }
            Figures c = fg.toClone();
            c.Block = id;
            c.ldunit = fbd.ld_unit;
            c.BlockArgs = String.join(ARG_SEP, operands);
            c.Tag = OnlineTransform.resolve(fg.Tag, operands, true);
            c.Value = OnlineTransform.resolve(fg.Value, operands, false);
            c.translate(offset, offset);
            // Bind to the live Symbol (not a copy): its Value is replaced in place by the PLC polling,
            // so the HMI figure shows the same data as the ladder block. When the original is not
            // bound yet, look the symbol up by the resolved variable name.
            c.sm = DataBinding.symbolFor(c.Value);
            if (c.sm == null) { c.sm = fg.sm; }
            copies.add(c);
        }
        target.lists.addAll(copies);
        return id;
    }

    /** Block ids already present on the HMI task. */
    public static Set<String> blockIds(Task hmi) {
        Set<String> ids = new HashSet<>();
        if (hmi != null && hmi.lists != null) {
            for (Figures f : hmi.lists) {
                if (f != null && f.Block != null && !f.Block.isEmpty()) { ids.add(f.Block); }
            }
        }
        return ids;
    }

    /** Bounding box of all figures of the block (empty rectangle if there are none). */
    public static Rectangle blockBounds(Task hmi, String blockId) {
        Rectangle union = null;
        if (hmi == null || hmi.lists == null || blockId == null) { return new Rectangle(); }
        for (Figures f : hmi.lists) {
            if (f == null || !blockId.equals(f.Block)) { continue; }
            Rectangle r = f.bounds();
            if (r.width == 0 && r.height == 0) { continue; }
            union = union == null ? new Rectangle(r) : union.union(r);
        }
        return union == null ? new Rectangle() : union;
    }

    /** The topmost block under the point, or null (figures without a Block, e.g. the background, are ignored). */
    public static String blockAt(Task hmi, int x, int y) {
        if (hmi == null || hmi.lists == null) { return null; }
        Set<String> checked = new HashSet<>();
        for (int i = hmi.lists.size() - 1; i >= 0; i--) {   // later figures are drawn on top
            Figures f = hmi.lists.get(i);
            if (f == null || f.Block == null || f.Block.isEmpty() || !checked.add(f.Block)) { continue; }
            if (blockBounds(hmi, f.Block).contains(x, y)) { return f.Block; }
        }
        return null;
    }

    /**
     * Removes all figures of the block from the HMI task. The ladder block it was copied from is
     * not touched.
     *
     * @return number of removed figures (0 when there is no such block)
     */
    public static int deleteBlock(Task hmi, String blockId) {
        if (hmi == null || hmi.lists == null || blockId == null || blockId.isEmpty()) { return 0; }
        int before = hmi.lists.size();
        hmi.lists.removeIf(f -> f != null && blockId.equals(f.Block));
        return before - hmi.lists.size();
    }

    /** Moves every figure of the block by (dx, dy). */
    public static void moveBlock(Task hmi, String blockId, int dx, int dy) {
        if (hmi == null || hmi.lists == null || blockId == null || (dx == 0 && dy == 0)) { return; }
        for (Figures f : hmi.lists) {
            if (f != null && blockId.equals(f.Block)) { f.translate(dx, dy); }
        }
    }

    /** Variables of a transferred block, or null when the block is unknown or was moved by an older version. */
    public static List<String> blockOperands(Task hmi, String blockId) {
        if (hmi == null || hmi.lists == null || blockId == null) { return null; }
        for (Figures f : hmi.lists) {
            if (f != null && blockId.equals(f.Block) && f.BlockArgs != null) {
                return new ArrayList<>(List.of(f.BlockArgs.split(ARG_SEP, -1)));
            }
        }
        return null;
    }

    /**
     * "Replace view": draws the HMI block with the graphics of {@code unit} instead of its current
     * drawing. The block keeps its Block id and its variables (the unit's {@code this} /
     * {@code argumentN} placeholders are resolved with them) and is centred on the old drawing, and
     * the new figures are bound to the same PLC data. Figures of other blocks are not touched; the
     * new figures take the place of the old ones in the drawing order.
     *
     * @return number of the unit's variables that the block has no value for (0 = all copied)
     * @throws IllegalArgumentException when the view cannot be replaced (message is meant for the user)
     */
    public static int replaceView(Task hmi, String blockId, LD_Unit unit) {
        if (hmi == null || !"SCH".equals(hmi.Type)) {
            throw new IllegalArgumentException("The target is not an HMI (SCH) task.");
        }
        if (blockId == null || !blockIds(hmi).contains(blockId)) {
            throw new IllegalArgumentException("Select a block on the HMI first.");
        }
        if (unit == null || unit.lists == null || unit.lists.isEmpty()) {
            throw new IllegalArgumentException("This function block has no graphics to show.");
        }
        List<String> operands = blockOperands(hmi, blockId);
        if (operands == null || operands.isEmpty() || !isName(operands.get(0))) {
            throw new IllegalArgumentException("The variables of this block are not known "
                    + "(it was moved to the HMI by an older version).\nMove the ladder block to the HMI again.");
        }

        Rectangle old = blockBounds(hmi, blockId);

        List<Figures> views = new ArrayList<>();
        Rectangle union = null;
        for (Figures fg : unit.lists) {
            if (fg == null) { continue; }
            Figures c = fg.toClone();
            c.Block = blockId;
            c.ldunit = unit;
            c.BlockArgs = String.join(ARG_SEP, operands);
            c.Tag = OnlineTransform.resolve(fg.Tag, operands, true);
            c.Value = OnlineTransform.resolve(fg.Value, operands, false);
            c.sm = DataBinding.symbolFor(c.Value);
            views.add(c);
            Rectangle r = c.bounds();
            if (r.width != 0 || r.height != 0) { union = union == null ? new Rectangle(r) : union.union(r); }
        }
        if (views.isEmpty()) {
            throw new IllegalArgumentException("This function block has no graphics to show.");
        }
        if (union != null && !old.isEmpty()) {
            int dx = old.x + old.width / 2 - (union.x + union.width / 2);
            int dy = old.y + old.height / 2 - (union.y + union.height / 2);
            for (Figures c : views) { c.translate(dx, dy); }
        }

        // the new figures go where the first old figure was, so the drawing order is kept
        int at = -1;
        for (int i = 0; i < hmi.lists.size(); i++) {
            Figures f = hmi.lists.get(i);
            if (f != null && blockId.equals(f.Block)) { at = i; break; }
        }
        hmi.lists.removeIf(f -> f != null && blockId.equals(f.Block));
        hmi.lists.addAll(Math.min(Math.max(at, 0), hmi.lists.size()), views);

        int needed = unit.InParameter == null ? 0 : unit.InParameter.length;
        return Math.max(0, needed - operands.size());
    }
}
