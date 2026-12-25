// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.System.StartOpenSystem;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * One parameter of an OS. It works like an {@code InParameter} of an {@link LD_Unit}: the OS file declares
 * the list, the user fills the values in the Project Settings (they are saved in the project file), and the values are put into the OS text with
 * replace in place of {@code argument0}, {@code argument1}, ... (the index is the position in the list).
 *
 * <pre>
 * &lt;InParameter&gt;
 *   &lt;p Name="IO_PERIOD_MS" Type="int" Default="5" Min="1" Max="1000" Unit="ms" Hint="..."&gt;I/O scan period:&lt;/p&gt;
 *   &lt;p Name="START_MODE" Type="choice" Default="0" Options="0=Turbo scan|1=RTOS"&gt;Start mode:&lt;/p&gt;
 * &lt;/InParameter&gt;
 * </pre>
 *
 * Attributes: {@code Name} (stable key, the value is remembered under it), {@code Type}
 * ({@code int}, {@code bool}, {@code choice}, {@code text}; default {@code int}), {@code Default},
 * {@code Min}/{@code Max} (int), {@code Unit} (shown after the field), {@code Hint} (tooltip),
 * {@code Options} (choice: {@code value=Label|value=Label}, or just {@code a|b|c}).
 * The text of {@code <p>} is the label of the field.
 * A bool is substituted as {@code 1} / {@code 0}, a choice as its value.
 */
public class OsParameter {

    public enum Kind {
        INT, BOOL, CHOICE, TEXT;

        public static Kind parse(String s) {
            if (s == null || s.isBlank()) return INT;
            switch (s.strip().toLowerCase()) {
                case "int": case "integer": case "number": return INT;
                case "bool": case "boolean": case "check": return BOOL;
                case "choice": case "list": case "enum": return CHOICE;
                case "text": case "string": return TEXT;
                default: throw new IllegalArgumentException("unknown parameter type \"" + s + "\"");
            }
        }

        public String xmlName() {
            return name().toLowerCase();
        }
    }

    /** One entry of a choice: {@code value} goes into the text, {@code label} is what the user sees. */
    public static final class Option {
        public final String value;
        public final String label;

        public Option(String value, String label) {
            this.value = value;
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    private static final Pattern NAME = Pattern.compile("[A-Za-z_][A-Za-z0-9_]*");

    public String Name;
    public String Label;
    public Kind Type = Kind.INT;
    public String Default;
    public Long Min;
    public Long Max;
    public String Unit;
    public String Hint;
    public final List<Option> Options = new ArrayList<>();

    /** The raw {@code Options} attribute is kept to write the file back unchanged. */
    public String OptionsText;

    /** Checks the declaration itself (called by the reader). */
    public void check() {
        if (Name == null || !NAME.matcher(Name).matches()) {
            throw new IllegalArgumentException("a parameter has a bad Name \"" + Name
                    + "\" (letters, digits and _ only, not starting with a digit)");
        }
        if (Label == null || Label.isBlank()) Label = Name + ":";
        if (Type == Kind.CHOICE && Options.isEmpty()) {
            throw new IllegalArgumentException(Name + ": a choice needs the Options attribute");
        }
        if (Min != null && Max != null && Min > Max) {
            throw new IllegalArgumentException(Name + ": Min is greater than Max");
        }
        if (Default == null || Default.isBlank()) {
            Default = Type == Kind.CHOICE ? Options.get(0).value
                    : Type == Kind.BOOL ? "0"
                    : Type == Kind.TEXT ? ""
                    : Min != null ? String.valueOf(Min) : "0";
        }
        Default = normalize(Default);
    }

    /** Parses {@code value=Label|value=Label} (a part without '=' is both the value and the label). */
    public void parseOptions(String text) {
        Options.clear();
        OptionsText = text;
        if (text == null || text.isBlank()) return;
        for (String part : text.split("\\|")) {
            String p = part.strip();
            if (p.isEmpty()) continue;
            int eq = p.indexOf('=');
            if (eq > 0) Options.add(new Option(p.substring(0, eq).strip(), p.substring(eq + 1).strip()));
            else Options.add(new Option(p, p));
        }
    }

    /**
     * The text that goes into the OS for the entered value.
     *
     * @throws IllegalArgumentException the value does not fit the type or the range
     */
    public String normalize(String raw) {
        String v = raw == null ? "" : raw.strip();
        switch (Type) {
            case INT: {
                long n;
                try {
                    n = Long.parseLong(v.startsWith("+") ? v.substring(1) : v);
                } catch (NumberFormatException e) {
                    throw new IllegalArgumentException(Name + ": \"" + v + "\" is not an integer");
                }
                if (Min != null && n < Min) throw new IllegalArgumentException(Name + ": " + n + " is less than " + Min);
                if (Max != null && n > Max) throw new IllegalArgumentException(Name + ": " + n + " is greater than " + Max);
                return String.valueOf(n);
            }
            case BOOL: {
                String l = v.toLowerCase();
                if (l.equals("1") || l.equals("true") || l.equals("yes") || l.equals("on")) return "1";
                if (l.equals("0") || l.equals("false") || l.equals("no") || l.equals("off") || l.isEmpty()) return "0";
                throw new IllegalArgumentException(Name + ": \"" + v + "\" is not a yes/no value");
            }
            case CHOICE: {
                for (Option o : Options) {
                    if (o.value.equals(v)) return o.value;
                }
                throw new IllegalArgumentException(Name + ": \"" + v + "\" is not one of the listed values");
            }
            default:
                return v.replaceAll("[\\r\\n]+", " ");
        }
    }

    /** The value to use: the saved one if there is one, else the default; checked. */
    public String effective(Map<String, String> values) {
        String v = values == null ? null : values.get(Name);
        return normalize(v == null ? Default : v);
    }

    @Override
    public String toString() {
        return Name;
    }
}
