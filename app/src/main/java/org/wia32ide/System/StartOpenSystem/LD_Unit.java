// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.System.StartOpenSystem;

import java.util.ArrayList;
import java.util.List;

import org.wia32ide.GraphicsLib.Figures;

/** One function block: its geometry, variables, graphics and assembler code. See {@link ModelXml}. */
public class LD_Unit
{
    public String Name;
    public String Group;
    public int Width;
    public int Height;

    public String[] InParameter;
    public String[] DataType;
    public String[] code;
    public String[] define;
    /**
     * Text with the data types this block works with (free-form source text). Only filled for complex blocks;
     * null when the block does not declare any (absent in the XML).
     */
    public String types;
    /**
     * Lines added to the data section for every block of this kind ({@code <initdata>}), e.g.
     * {@code this.message = argument1;}. Null when the block initializes nothing.
     */
    public String initdata;

    public List<Figures> lists;
    public List<Figures> icon;
    public String Call;



    public LD_Unit() {
        this.lists = new ArrayList<>();
        this.icon = new ArrayList<>();
    }

    public List<Figures> Icon(double size)
    {
        return icon;
    }

    /**
     * Placeholder in the block code that is replaced by the whole LOAD instruction for the
     * data type chosen by the user: {@code LDBI} (B), {@code LDWI} (W) or {@code LDRI} (R).
     * Example: {@code %LOAD_DATA_TYPE%  R1 argument0;}
     */
    public static final String LOAD_DATA_TYPE_PLACEHOLDER = "%LOAD_DATA_TYPE%";

    /**
     * Placeholder replaced by the whole STORE instruction for the chosen data type:
     * {@code SDBI} (B), {@code SDWI} (W) or {@code SDRI} (R).
     * Example: {@code %STORE_DATA_TYPE%  R1 argument0;}
     */
    public static final String STORE_DATA_TYPE_PLACEHOLDER = "%STORE_DATA_TYPE%";

    /**
     * Legacy placeholder: only the type letter (B, W, R) is substituted, so the instruction name
     * had to be split around it ({@code LD%DATA_TYPE%I}). Still supported so that blocks written
     * before {@link #LOAD_DATA_TYPE_PLACEHOLDER} / {@link #STORE_DATA_TYPE_PLACEHOLDER} keep working;
     * use the new placeholders in new blocks.
     */
    public static final String DATA_TYPE_PLACEHOLDER = "%DATA_TYPE%";

    /**
     * A parameter label that ends with this marker takes any number of operands, for example
     * {@code Parameters: ...}. Only the last parameter of a block can be variadic.
     */
    public static final String VARIADIC_MARK = "...";

    /** true if the last parameter is variadic (its label ends with {@link #VARIADIC_MARK}). */
    public boolean isVariadic()
    {
        if (InParameter == null || InParameter.length == 0) { return false; }
        String last = InParameter[InParameter.length - 1];
        return last != null && last.trim().endsWith(VARIADIC_MARK);
    }

    /**
     * The operands as the block's parameters see them: one text per parameter.
     *
     * <p>Operands are separated by commas in the ladder script ({@code @CALL(f, a, b, c);}), so a
     * variadic last parameter that was given {@code a, b, c} comes back from the parser as three
     * operands. They are joined here with ", " into the last parameter again, so that
     * {@code argument1} of the block code is the whole list. If no operand was given for the variadic
     * parameter (the parser drops empty operands), it is an empty list: an empty text is added.
     * Blocks without a variadic parameter are returned unchanged.
     */
    /*
    public List<String> foldOperands(List<String> operands)
    {
        if (operands == null || !isVariadic()) { return operands; }
        if (operands.size() == InParameter.length - 1)
        {
            List<String> padded = new ArrayList<>(operands);
            padded.add("");
            return padded;
        }
        if (operands.size() <= InParameter.length) { return operands; }
        List<String> folded = new ArrayList<>(operands.subList(0, InParameter.length - 1));
        folded.add(String.join(", ", operands.subList(InParameter.length - 1, operands.size())));
        return folded;
    }
        */

    /** true if the text contains any of the data type placeholders. */
    public static boolean containsDataTypePlaceholder(String text)
    {
        return text != null
            && (text.contains(LOAD_DATA_TYPE_PLACEHOLDER)
             || text.contains(STORE_DATA_TYPE_PLACEHOLDER)
             || text.contains(DATA_TYPE_PLACEHOLDER));
    }

    /** true if the block code uses a data type placeholder, i.e. the user must choose a type for its arguments. */
    public boolean usesDataType()
    {
        if (code == null) { return false; }
        for (String c : code) {
            if (containsDataTypePlaceholder(c)) { return true; }
        }
        return false;
    }

    public String[] getInputs()
    {
        return InParameter;
    }
}
