// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.LDscript;

/**
 * An error in the text of an LD program: text between instructions, a broken instruction
 * ({@code @Name(params);}) or an instruction that does not exist.
 *
 * <p>It is an {@link IllegalStateException}, like the other translation errors, so the build reports it
 * the same way. {@link #getIndex()} is the position of the error in the program text (-1 = unknown);
 * {@link #locate} gives the same error with the line and the column in the message.
 */
public class LDSyntaxException extends IllegalStateException {

    private final String reason;
    private final int index;

    public LDSyntaxException(String reason, int index) {
        super(reason);
        this.reason = reason;
        this.index = index;
    }

    private LDSyntaxException(String message, String reason, int index) {
        super(message);
        this.reason = reason;
        this.index = index;
    }

    /** Position of the error in the program text, -1 when unknown. */
    public int getIndex() { return index; }

    /** The error without the place ("Unknown instruction @FOO..."). */
    public String getReason() { return reason; }

    /**
     * The same error with its place: {@code where + ": line L, column C: " + reason}.
     *
     * @param text  the program text the index belongs to
     * @param where what the text is (e.g. "Task 'Main'"), may be null
     */
    public LDSyntaxException locate(String text, String where) {
        StringBuilder sb = new StringBuilder();
        if (where != null && !where.isEmpty()) sb.append(where).append(": ");
        if (text != null && index >= 0 && index <= text.length()) {
            int line = 1, col = 1;
            for (int i = 0; i < index; i++) {
                if (text.charAt(i) == '\n') { line++; col = 1; } else { col++; }
            }
            sb.append("line ").append(line).append(", column ").append(col).append(": ");
        }
        sb.append(reason);
        LDSyntaxException e = new LDSyntaxException(sb.toString(), reason, index);
        e.setStackTrace(getStackTrace());
        return e;
    }
}
