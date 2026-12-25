// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.LDscript;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.wia32ide.LDscript.LDInstruction.LDTypes;

/**
 * Parser of the text of an LD program.
 *
 * <p>The program is a sequence of instructions {@code @Name(params);}. Only white space may stand
 * between them (and before the first / after the last one). Everything else - a stray symbol, text
 * that does not start with {@code @}, a missing {@code (}, {@code )} or {@code ;}, an unclosed string -
 * is an error: {@link LDSyntaxException} with the position in the text.
 * Parameters are separated by commas; a parameter in double quotes may hold any symbols (also {@code ) , ;}).
 *
 * <p>If the text holds an {@code @START();} ... {@code @END();} pair, only the instructions between
 * them (inclusive) are returned; without the pair all instructions are returned.
 *
 * <p>The parser does not know the instruction set. Whether the name of an instruction exists is checked
 * where the blocks are bound to the units ({@code GetCompile.responseCompile}); {@link #isServiceName}
 * tells which names are valid without a unit.
 */
public class LDParser {

    private List<LDInstruction> parsedInstructions;

    /** operand with an optional data type suffix: name:B, name:W, name:R */
    private static final Pattern TYPE_SUFFIX = Pattern.compile("(.+):([BWRbwr])");

    /** Instructions that are valid but have no unit (no block code): they mark the program. */
    private static final Set<String> SERVICE_NAMES = Set.of("START", "END", "ENRG", "ERG", "INF");

    /** True for the instructions that exist without a unit of the instruction set. */
    public static boolean isServiceName(String name) {
        return name != null && SERVICE_NAMES.contains(name);
    }

    /**
     * @param fullText the whole text of the program
     * @throws LDSyntaxException the text is not a sequence of {@code @Name(params);}
     */
    public LDParser(String fullText) {
        this.parsedInstructions = new ArrayList<>();

        if (fullText == null || fullText.isEmpty()) {
            return;
        }

        List<LDInstruction> all = scan(fullText);

        // the first @START() ... the first @END() after it; without such a pair: everything
        int first = -1, last = -1;
        for (int k = 0; k < all.size(); k++) {
            String name = all.get(k).name;
            if (first < 0 && "START".equals(name)) {
                first = k;
            } else if (first >= 0 && "END".equals(name)) {
                last = k;
                break;
            }
        }
        if (first >= 0 && last >= 0) {
            this.parsedInstructions.addAll(all.subList(first, last + 1));
        } else {
            this.parsedInstructions.addAll(all);
        }
    }

    public List<LDInstruction> getParsedInstructions() {
        return this.parsedInstructions;
    }

    // ------------------------------------------------------------------ scanner

    private static List<LDInstruction> scan(String text) {
        List<LDInstruction> result = new ArrayList<>();
        int n = text.length();
        int i = 0;

        while (true) {
            i = skipSpace(text, i);
            if (i >= n) {
                break;
            }
            int start = i;

            if (text.charAt(i) != '@') {
                throw new LDSyntaxException("Unexpected text \"" + excerpt(text, i)
                        + "\": only white space may stand between instructions, every instruction is @Name(params);", i);
            }
            i++;

            int nameStart = i;
            while (i < n && isNameChar(text.charAt(i))) {
                i++;
            }
            if (i == nameStart) {
                throw new LDSyntaxException("\"@\" must be followed by the name of an instruction: \""
                        + excerpt(text, start) + "\"", start);
            }
            String name = text.substring(nameStart, i);

            i = skipSpace(text, i);
            if (i >= n || text.charAt(i) != '(') {
                throw new LDSyntaxException("Instruction @" + name + " has no '(': the form is @" + name + "(params);", start);
            }
            int open = i;
            i++;

            // the parameters up to the closing ')': strings in quotes are skipped, inner brackets are counted
            int depth = 0;
            boolean closed = false;
            while (i < n) {
                char c = text.charAt(i);
                if (c == '"') {
                    int q = text.indexOf('"', i + 1);
                    if (q < 0) {
                        throw new LDSyntaxException("Unclosed string in @" + name + "(...)", i);
                    }
                    i = q + 1;
                    continue;
                }
                if (c == '(') {
                    depth++;
                } else if (c == ')') {
                    if (depth == 0) {
                        closed = true;
                        break;
                    }
                    depth--;
                }
                i++;
            }
            if (!closed) {
                throw new LDSyntaxException("Instruction @" + name + "(...) is not closed: ')' is missing", start);
            }
            int close = i;
            i++;

            int semi = skipSpace(text, i);
            if (semi >= n || text.charAt(semi) != ';') {
                throw new LDSyntaxException("Instruction @" + name + "(...) must end with ';'", start);
            }
            i = semi + 1;

            LDInstruction pi = parseInstructionDetails(name, text.substring(open + 1, close).trim());
            pi.StartIndex = start;
            pi.EndIndex = i;
            result.add(pi);
        }
        return result;
    }

    private static boolean isNameChar(char c) {
        return (c >= 'A' && c <= 'Z') || (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '_';
    }

    /** White space, also the no-break space and the byte order mark that arrive with pasted text. */
    private static boolean isSpace(char c) {
        return Character.isWhitespace(c) || c == '\u00A0' || c == '\uFEFF';
    }

    private static int skipSpace(String text, int i) {
        while (i < text.length() && isSpace(text.charAt(i))) {
            i++;
        }
        return i;
    }

    /** A short piece of the text from {@code from} for the messages. */
    private static String excerpt(String text, int from) {
        int end = Math.min(text.length(), from + 24);
        String s = text.substring(from, end).replaceAll("\\s+", " ");
        return end < text.length() ? s + "..." : s;
    }

    /**
     * Splits the parameters of one instruction.
     */
    private static LDInstruction parseInstructionDetails(String name, String paramsInside) {
        LDInstruction result = new LDInstruction();
        result.name = name;

        // INSTR = an instruction of the instruction set (a block); the others are the service names
        try {
            result.type = LDTypes.valueOf(name);
        } catch (IllegalArgumentException e) {
            result.type = LDTypes.INSTR;
        }

        if (paramsInside.isEmpty()) {
            return result;
        }

        // operands are separated by commas
        Pattern operandPattern = Pattern.compile("\"[^\"]*\"|[^,]+");
        Matcher operandMatcher = operandPattern.matcher(paramsInside);

        while (operandMatcher.find()) {
            String op = operandMatcher.group().trim();
            if (op.startsWith("\"") && op.endsWith("\"")) {
                result.operands.add(op);
                result.operandTypes.add("");
            } else {
                String cleanedOp = op.replaceAll("(?i)^const\\s+", "").replaceAll("\\s+", "");
                if (!cleanedOp.isEmpty()) {
                    // suffix ":B" / ":W" / ":R" = data type chosen for this operand
                    String type = "";
                    Matcher tm = TYPE_SUFFIX.matcher(cleanedOp);
                    if (tm.matches()) {
                        cleanedOp = tm.group(1);
                        type = tm.group(2).toUpperCase();
                    }
                    result.operands.add(cleanedOp);
                    result.operandTypes.add(type);
                }
            }
        }

        return result;
    }
}
