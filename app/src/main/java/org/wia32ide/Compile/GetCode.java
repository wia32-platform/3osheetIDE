// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.Compile;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.wia32ide.FBD.FBD;

public class GetCode {


    private static class FunctionSignature {
        final String name;
        final String[] inParams;
        final String[] outParams;
        final String[] localVars;
        final String[] allSymbols;

        FunctionSignature(String name, String[] inParams, String[] outParams, String[] localVars) {
            this.name = name;
            this.inParams = inParams;
            this.outParams = outParams;
            this.localVars = localVars;

            Set<String> unique = new LinkedHashSet<>();
            for (String s : inParams) {
                if (!unique.add(s)) {
                    throw new IllegalStateException("FUNC " + name + ": duplicate parameter '" + s + "'");
                }
            }
            for (String s : outParams) {
                if (!unique.add(s)) {
                    throw new IllegalStateException("FUNC " + name + ": duplicate parameter '" + s + "'");
                }
            }
            for (String s : localVars) {
                if (!unique.add(s)) {
                    throw new IllegalStateException("FUNC " + name + ": local variable conflicts with parameter '" + s + "'");
                }
            }
            if (inParams.length + outParams.length > MAX_FUNC_PARAMETERS) {
                throw new IllegalStateException("FUNC " + name + ": too many parameters (max " + MAX_FUNC_PARAMETERS + ")");
            }
            this.allSymbols = unique.toArray(new String[0]);
        }

        static FunctionSignature empty() {
            return new FunctionSignature(null, new String[0], new String[0], new String[0]);
        }
    }

 
    








    private static final int MAX_USER_TASKS = 7; // MAX_TASKS (8) minus 1 system task IO_Scan_
    private static final Set<String> NON_EXECUTABLE_UNITS = Set.of(
            "START", "END", "SHEET", "SRG", "RNG", "ENRG", "ERG", "BRANCH", "PARALLEL", "NOP", "COMMENT", "INF"
    );


    public static TypeObjectCodeUnit laddergen(List<String> addtypes, List<String> datalist, List<String> codelist, List<FBD> fbds) {
        callLabelCounter = 0; // numbering of call-site labels starts anew for every generation
        String types = "";
        String data = "";
        String code = "";
        String usercode = "";
        String subprograms = "";
        String userdefines = "";
        String funcdata = "";
        Map<String, String> initData = new LinkedHashMap<>();   // left side -> whole line
        List<PasteTo> pasteto = new ArrayList<>();

        for (String typesit : addtypes) {
            types += typesit + "\n";
        }
        for (String datait : datalist) {
            data += datait + "\n";
        }
        for (String codeit : codelist) {
            code += codeit + "\n";
        }

        boolean inSubprogram = false;
        FunctionSignature currentSig = FunctionSignature.empty();

        boolean inTask = false;
        String currentTaskName = null;
        Set<String> declaredTasks = new LinkedHashSet<>();
        String firstLooseInstruction = null;

        for (FBD ifbd : fbds) {
            if (ifbd == null || ifbd.instruction == null) {
                continue;
            }

            String instructionName = ifbd.instruction.name;


            if ("Task".equals(instructionName)) {
                if (inSubprogram) {
                    throw new IllegalStateException("Task inside FUNC is not allowed: " + currentSig.name);
                }
                if (inTask) {
                    throw new IllegalStateException("Task inside another Task without EndTask: " + currentTaskName);
                }
                if (firstLooseInstruction != null) {
                    throw new IllegalStateException("Executable LD block '" + firstLooseInstruction
                            + "' found outside Task...EndTask before task '" + getOperandSafe(ifbd, 0)
                            + "'. Wrap all code in Task...EndTask or remove Task blocks to use ImplicitMain.");
                }

                String taskName = validateAndRegisterTask(ifbd, declaredTasks);
                inTask = true;
                currentTaskName = taskName;
            }


            if ("EndTask".equals(instructionName)) {
                if (inSubprogram) {
                    throw new IllegalStateException("EndTask inside FUNC is not allowed: " + currentSig.name);
                }
                if (!inTask) {
                    throw new IllegalStateException("EndTask without matching Task");
                }
                String endTaskName = getOperandSafe(ifbd, 0);
                if (!isNullOrEmpty(endTaskName) && !endTaskName.equals(currentTaskName)) {
                    throw new IllegalStateException("EndTask '" + endTaskName + "' does not match open Task '" + currentTaskName + "'");
                }
            }


            if ("FUNC".equals(instructionName)) {
                if (inTask) {
                    throw new IllegalStateException("FUNC inside Task '" + currentTaskName + "' is not allowed. Close Task with EndTask first.");
                }
                if (inSubprogram) {
                    throw new IllegalStateException("FUNC inside another FUNC: " + currentSig.name);
                }
                if (ifbd.instruction.operands == null || ifbd.instruction.operands.isEmpty()) {
                    throw new IllegalStateException("FUNC: missing function name");
                }

                String funcName = ifbd.instruction.operands.get(0).trim();
                if (isNullOrEmpty(funcName)) {
                    throw new IllegalStateException("FUNC: empty function name");
                }

                String inRaw  = ifbd.instruction.operands.size() > 1 ? ifbd.instruction.operands.get(1) : "";
                String outRaw = ifbd.instruction.operands.size() > 2 ? ifbd.instruction.operands.get(2) : "";
                String locRaw = ifbd.instruction.operands.size() > 3 ? ifbd.instruction.operands.get(3) : "";

                currentSig = new FunctionSignature(
                        funcName,
                        parseParameterNames(funcName, inRaw),
                        parseParameterNames(funcName, outRaw),
                        parseParameterNames(funcName, locRaw)
                );
                inSubprogram = true;
            }


            if ("RET".equals(instructionName) && !inSubprogram) {
                throw new IllegalStateException("RET without FUNC");
            }

            // --- 4. Check for "dead" code outside Task and FUNC ---
            if (!inTask && !inSubprogram && !NON_EXECUTABLE_UNITS.contains(instructionName) && !isViewOnly(ifbd)) {
                if (!declaredTasks.isEmpty()) {
                    throw new IllegalStateException("Instruction '" + instructionName
                            + "' is placed outside Task...EndTask and will never execute.");
                }
                if (firstLooseInstruction == null) {
                    firstLooseInstruction = instructionName;
                }
            }


            String context = inSubprogram ? currentSig.name : "MAIN_PROGRAM";

            TypeObjectCodeUnit toc = code(ifbd, context, currentSig);
            addInitData(initData, ifbd, context, currentSig);

            if (toc != null) {
                types += toc.getTypes() + "\n";

                if (inSubprogram) {
                    subprograms += toc.getCode();
                } else {
                    usercode += toc.getCode();
                }

                userdefines += toc.getDefines();
                funcdata    += toc.getData();

                if (toc.getPasteTo() != null) {
                    pasteto.addAll(toc.getPasteTo());
                }
            }

            if ("EndTask".equals(instructionName)) {
                inTask = false;
                currentTaskName = null;
            }

            if ("RET".equals(instructionName)) {
                inSubprogram = false;
                currentSig = FunctionSignature.empty();
            }
        }


        if (inSubprogram) {
            throw new IllegalStateException("Function without RET: " + currentSig.name);
        }
        if (inTask) {
            throw new IllegalStateException("Task without EndTask: " + currentTaskName);
        }

        types = "\n.Types\n" + types + "\n.EndTypes\n";
        // The variable that is declared the last: the OS (if it asks for it) checks that the task stacks do not reach it.
        String dataEnd = code.contains("schedEnd") ? "schedEnd: dword;\n" : "";
        data  = "\n.DataSection\n" + types + "\n.Declaration\n" + data + funcdata + joinLines(initData) + dataEnd + "\n.EndDeclaration\n.EndDataSection\n";
        code  = code.replace("%DINAMIC_INSTRUCTION_SEQUENCE%", usercode);
        code  = code.replace("%DINAMIC_FUNCTION_SEQUENCE%", subprograms);
        code  = code.replace("%DINAMIC_DEFINES%", userdefines);

        return new TypeObjectCodeUnit(types, data, code, userdefines, pasteto);
    }

    private static final Pattern INIT_PLACEHOLDER = Pattern.compile("\\bthis\\b|\\bargument(\\d+)\\b");

    /**
     * Adds the {@code <initdata>} lines of a block, with {@code this} and {@code argumentN} replaced by its
     * operands. A line that uses an empty operand is skipped.
     */
    private static void addInitData(Map<String, String> initData, FBD fbd, String context, FunctionSignature sig) {
        if (fbd.ld_unit == null || fbd.ld_unit.initdata == null || fbd.instruction.operands == null) {
            return;
        }
        List<String> operands = qualifyParameters(new ArrayList<>(fbd.instruction.operands), context, sig.allSymbols);
        for (String raw : fbd.ld_unit.initdata.split("\\R")) {
            Matcher m = INIT_PLACEHOLDER.matcher(raw.trim());
            StringBuilder line = new StringBuilder();
            boolean complete = true;
            while (m.find()) {
                // one pass, so that a text operand containing "this" or "argument1" stays as typed
                int index = m.group(1) == null ? 0 : Integer.parseInt(m.group(1));
                String value = index < operands.size() ? operands.get(index) : null;
                complete &= !isNullOrEmpty(value);
                m.appendReplacement(line, Matcher.quoteReplacement(value == null ? "" : value));
            }
            m.appendTail(line);
            if (!complete || line.length() == 0) {
                continue;
            }
            String text = line.toString();
            int equals = text.indexOf('=');
            String target = equals < 0 ? text : text.substring(0, equals).trim();
            String previous = initData.put(target, text);
            if (previous != null && !previous.equals(text)) {
                throw new IllegalStateException("\n Two different initial values for '" + target + "': "
                        + previous + " and " + text);
            }
        }
    }

    private static String joinLines(Map<String, String> initData) {
        return initData.isEmpty() ? "" : String.join("\n", initData.values()) + "\n";
    }

    /** A block without code (e.g. VIEW or LAMP) only shows values online and generates nothing. */
    private static boolean isViewOnly(FBD fbd) {
        return fbd.ld_unit != null && "View".equals(fbd.ld_unit.Group);
    }

    private static String getOperandSafe(FBD fbd, int index) {
        if (fbd == null || fbd.instruction == null || fbd.instruction.operands == null
                || index < 0 || index >= fbd.instruction.operands.size()) {
            return "";
        }
        String val = fbd.instruction.operands.get(index);
        return isNullOrEmpty(val) ? "" : val.trim();
    }

    private static String validateAndRegisterTask(FBD fbd, Set<String> declaredTasks) {
        String taskName = getOperandSafe(fbd, 0);
        if (taskName.isEmpty()) {
            throw new IllegalStateException("Task: missing task name");
        }
        if (!PARAM_NAME.matcher(taskName).matches()) {
            throw new IllegalStateException("Task '" + taskName + "': invalid task label name");
        }
        if (!declaredTasks.add(taskName)) {
            throw new IllegalStateException("Task '" + taskName + "': duplicate task name");
        }
        if (declaredTasks.size() > MAX_USER_TASKS) {
            throw new IllegalStateException("Task '" + taskName + "': exceeded maximum number of user tasks (" + MAX_USER_TASKS + ")");
        }

        String periodRaw = getOperandSafe(fbd, 1);
        int period;
        try {
            period = Integer.parseInt(periodRaw);
        } catch (NumberFormatException e) {
            throw new IllegalStateException("Task '" + taskName + "': invalid Period '" + periodRaw + "' (must be integer >= 0)");
        }
        if (period < 0) {
            throw new IllegalStateException("Task '" + taskName + "': Period cannot be negative (" + period + ")");
        }

        String prioRaw = getOperandSafe(fbd, 2);
        int prio;
        try {
            prio = Integer.parseInt(prioRaw);
        } catch (NumberFormatException e) {
            throw new IllegalStateException("Task '" + taskName + "': invalid Priority '" + prioRaw + "' (must be integer 1..7)");
        }
        if (prio < 1 || prio > 7) {
            throw new IllegalStateException("Task '" + taskName + "': Priority must be in range 1..7 (got " + prio + "; priority 0 is reserved for system IO_Scan_)");
        }

        return taskName;
    }


































    /** Number of the call-site labels issued in the current generation (see makeCallLabelsUnique). */
    private static int callLabelCounter = 0;
    private static final Pattern CALL_LABEL = Pattern.compile("\\b(\\w+_Continue)\\b");

    private static String makeCallLabelsUnique(String text) {
        if (!text.contains("_Continue")) {
            return text;
        }
        final int id = ++callLabelCounter;
        return CALL_LABEL.matcher(text).replaceAll(r -> r.group(1) + id);
    }

    /** Distance from FP to the last pushed argument: CALL stores saved FP (4 bytes) and the return address (4 bytes). */
    private static final int FRAME_ARGS_OFFSET = 8;
    private static final int MAX_FUNC_PARAMETERS = 32;
    private static final Pattern PARAM_NAME = Pattern.compile("[A-Za-z_][A-Za-z0-9_]*");

    private static boolean isNullOrEmpty(String s) {
        if (s == null) return true;
        String trimmed = s.trim();
        return trimmed.isEmpty() || "null".equalsIgnoreCase(trimmed);
    }

    /**
     * Parses a parameter list such as "A;B;C". The string "null" or an empty string gives an empty array.
     */
    private static String[] parseParameterNames(String function, String list) {
        if (isNullOrEmpty(list)) {
            return new String[0];
        }

        List<String> names = new ArrayList<>();
        for (String raw : list.split(";")) {
            String name = raw.trim();
            if (isNullOrEmpty(name)) {
                continue;
            }
            if (!PARAM_NAME.matcher(name).matches()) {
                throw new IllegalStateException("FUNC " + function + ": bad parameter name '" + name + "'");
            }
            names.add(name);
        }
        return names.toArray(new String[0]);
    }

    /** Returns the operands extended with empty strings up to the highest argumentN used by the template. */
    private static List<String> padOperands(List<String> operands, String template) {
        int max = -1;
        Matcher m = Pattern.compile("argument(\\d+)").matcher(template);
        while (m.find()) {
            max = Math.max(max, Integer.parseInt(m.group(1)));
        }

        List<String> result = new ArrayList<>(operands);
        while (result.size() <= max) {
            result.add("");
        }
        return result;
    }


    private static List<String> qualifyParameters(List<String> operands, String function, String[] symbols) {
        if (symbols == null || symbols.length == 0) {
            return operands;
        }

        List<String> result = new ArrayList<>();
        for (String operand : operands) {
            if (isNullOrEmpty(operand)) {
                result.add("");
                continue;
            }
            String text = operand;
            for (String name : symbols) {
                text = text.replaceAll(
                        "(?<![A-Za-z0-9_.])" + Pattern.quote(name) + "(?![A-Za-z0-9_])",
                        Matcher.quoteReplacement(function + name)
                );
            }
            result.add(text);
        }
        return result;
    }

    private static TypeObjectCodeUnit code(FBD fbd, String codeblock, FunctionSignature sig) {
        if (fbd == null || fbd.instruction == null) {
            return null;
        }

        String code = "";
        String defines = "";
        String prologue = "";
        String epilogue = "";
        String declarations = "";
        List<PasteTo> pasteto = new ArrayList<>();

   

        if (fbd.ld_unit == null && fbd.instruction != null
                && !org.wia32ide.LDscript.LDParser.isServiceName(fbd.instruction.name)
                && !NON_EXECUTABLE_UNITS.contains(fbd.instruction.name)) {
            throw new IllegalStateException("Unknown instruction @" + fbd.instruction.name + "(...)");
        }

        if (fbd.ld_unit == null || fbd.instruction.operands == null || fbd.ld_unit.code == null || fbd.ld_unit.code.length == 0) {
            return null;
        }


        if (fbd.ld_unit.define != null) 
        {
                for (String def : fbd.ld_unit.define) 
                {
                    if (def != null && def.contains("@PASTE_TO(")) 
                    {
                       List<PasteTo> mp = extractPasteParams(def);

                        for (PasteTo pasteTo2 : mp) 
                        {
                            for (int o=0; o<fbd.instruction.operands.size();o++)
                            {
                                String opds = fbd.instruction.operands.get(o);
                                pasteTo2.value = pasteTo2.value.replace("argument"+o, opds);
                                pasteTo2.value = pasteTo2.value.replace("this", opds);
    
                            }
                            
                        }

                        pasteto.addAll(mp);
                    }
                }
        }


        String instrName = fbd.instruction.name;
        String strCode = applyDataType(fbd.ld_unit.code[0], fbd.instruction);

        List<String> operands = new ArrayList<>(fbd.instruction.operands);

        for (int i = 0; i < operands.size(); i++) {
            if (isNullOrEmpty(operands.get(i))) {
                operands.set(i, "");
            }
        }

        if ("CALL".equals(instrName) || "FUNC".equals(instrName) || "RET".equals(instrName)) {
            operands = padOperands(operands, strCode);   // these have optional operands
        } else {
            requireOperands(fbd, strCode, operands);
        }


        if (!"FUNC".equals(instrName)) {
            operands = qualifyParameters(operands, codeblock, sig.allSymbols);
        }

        if (!operands.isEmpty()) {
            strCode = strCode.replace("this", operands.get(0));
        }


        if ("FUNC".equals(instrName)) {
            int totalStackArgs = sig.inParams.length + sig.outParams.length;

            for (int i = 0; i < sig.inParams.length; i++) {
                int offset = FRAME_ARGS_OFFSET + 4 * (totalStackArgs - 1 - i);
                String buffer = codeblock + sig.inParams[i];
                prologue += "LDR R1 FP " + offset + ";\n";
                prologue += "SDRI R1 " + buffer + ";\n";
                declarations += buffer + ":dword;\n";
            }


            for (int i = 0; i < sig.outParams.length; i++) {
                int offset = FRAME_ARGS_OFFSET + 4 * (sig.outParams.length - 1 - i);
                String buffer = codeblock + sig.outParams[i];
                prologue += "LDR R1 FP " + offset + ";\n";
                prologue += "LDR R2 R1 0;\n";
                prologue += "SDRI R2 " + buffer + ";\n";
                declarations += buffer + ":dword;\n";
            }


            for (String local : sig.localVars) {
                String buffer = codeblock + local;
                prologue += "MOVI R1 0;\n";
                prologue += "SDRI R1 " + buffer + ";\n";
                declarations += buffer + ":dword;\n";
            }

            strCode = strCode.replaceAll("%gendefineparameters%argument\\d+", "%FUNC_PROLOGUE%");
        }


        if ("RET".equals(instrName)) {
            for (int i = 0; i < sig.outParams.length; i++) {
                int offset = FRAME_ARGS_OFFSET + 4 * (sig.outParams.length - 1 - i);
                String buffer = codeblock + sig.outParams[i];
                epilogue += "LDR R1 FP " + offset + ";\n";
                epilogue += "LDRI R2 " + buffer + ";\n";
                epilogue += "SDR R1 R2 0;\n";
            }

            String retExpr = !operands.isEmpty() ? operands.get(0).trim().replaceAll(":[BWR]$", "") : "";
            if (!isNullOrEmpty(retExpr)) {
                epilogue += "LDRI R2 " + retExpr + ";\n";
            }

            strCode = "%FUNC_EPILOGUE%\nRET;";
        }

        if ("CALL".equals(instrName)) {
            if (operands.size() > 1 && isNullOrEmpty(operands.get(1))) {
                strCode = strCode.replace("PASSARGUMENTS(argument1)", "")
                                 .replace("POPARGUMENTS(argument1)", "");
            }
            if (operands.size() > 2 && isNullOrEmpty(operands.get(2))) {
                strCode = strCode.replace("PASSOUTADDRS(argument2)", "")
                                 .replace("POPOUTADDRS(argument2)", "");
            }
            String retTarget = operands.size() > 3 ? operands.get(3).trim().replaceAll(":[BWR]$", "") : "";
            if (!isNullOrEmpty(retTarget)) {
                strCode = strCode.replace("%STORE_RETVAL%argument3", "SDRI R2 " + retTarget + ";");
            } else {
                strCode = strCode.replace("%STORE_RETVAL%argument3", "");
            }
        }


        //------------------------------------------------------------------------------------------------------------
        for (int i = 0; i < operands.size(); i++) {
            String operand = operands.get(i).replace(";", ",");
            strCode = strCode.replace("argument" + i, operand);
        }
        //------------------------------------------------------------------------------------------------------------
        strCode = strCode.replace("%FUNC_PROLOGUE%", prologue);
        strCode = strCode.replace("%FUNC_EPILOGUE%", epilogue);
        strCode = makeCallLabelsUnique(strCode);
        code = strCode;

        return new TypeObjectCodeUnit(fbd.ld_unit.types, declarations, getFormat(code), defines, pasteto);

    }

    /** Error text for a block with unfilled variables, or null when the block is complete. */
    static String checkOperands(FBD fbd) {
        if (fbd == null || fbd.instruction == null || fbd.instruction.operands == null || fbd.ld_unit == null
                || fbd.ld_unit.code == null || fbd.ld_unit.code.length == 0
                || Set.of("CALL", "FUNC", "RET").contains(fbd.instruction.name)) {
            return null;
        }
        List<String> operands = new ArrayList<>();
        for (String s : fbd.instruction.operands) {
            operands.add(isNullOrEmpty(s) ? "" : s);
        }
        try {
            requireOperands(fbd, fbd.ld_unit.code[0], operands);
            return null;
        } catch (IllegalStateException e) {
            return e.getMessage();
        }
    }

    /** Stops the build when the block's code uses a variable that is not filled in. */
    private static void requireOperands(FBD fbd, String template, List<String> operands) {
        Set<String> missing = new LinkedHashSet<>();
        Matcher m = INIT_PLACEHOLDER.matcher(template);
        while (m.find()) {
            int i = m.group(1) == null ? 0 : Integer.parseInt(m.group(1));
            if (i < operands.size() && !operands.get(i).isEmpty()) {
                continue;
            }
            String[] names = fbd.ld_unit.InParameter;
            missing.add(names != null && i < names.length ? names[i] : "argument" + i);
        }
        if (!missing.isEmpty()) {
            throw new IllegalStateException("Block " + fbd.instruction.name + ": fill in "
                    + String.join(", ", missing) + " (right click on the block -> Vars)");
        }
    }

    static String applyDataType(String code, org.wia32ide.LDscript.LDInstruction instr) {
        final String load   = org.wia32ide.System.StartOpenSystem.LD_Unit.LOAD_DATA_TYPE_PLACEHOLDER;
        final String store  = org.wia32ide.System.StartOpenSystem.LD_Unit.STORE_DATA_TYPE_PLACEHOLDER;
        final String legacy = org.wia32ide.System.StartOpenSystem.LD_Unit.DATA_TYPE_PLACEHOLDER;
        if (!org.wia32ide.System.StartOpenSystem.LD_Unit.containsDataTypePlaceholder(code)) {
            return code;
        }

        Pattern argPattern = Pattern.compile("argument(\\d+)");
        StringBuilder out = new StringBuilder();
        int pos = 0;
        while (pos < code.length()) {
            int semi = code.indexOf(';', pos);
            int end = semi < 0 ? code.length() : semi + 1;
            String stmt = code.substring(pos, end);

            if (org.wia32ide.System.StartOpenSystem.LD_Unit.containsDataTypePlaceholder(stmt)) {
                int argIndex = 0;
                Matcher m = argPattern.matcher(stmt);
                if (m.find()) {
                    argIndex = Integer.parseInt(m.group(1));
                }

                String type = instr == null ? "" : instr.getOperandType(argIndex);
                if (type.isEmpty() && instr != null) {
                    type = instr.getOperandType(0);
                }
                if (type.isEmpty()) {
                    type = org.wia32ide.LDscript.LDInstruction.DEFAULT_DATA_TYPE;
                }

                stmt = stmt.replace(load, "LD" + type + "I")
                           .replace(store, "SD" + type + "I")
                           .replace(legacy, type);
            }
            out.append(stmt);
            pos = end;
        }
        return out.toString();
    }

    private static String getFormat(String str) {
        if (str.isEmpty()) {
            return str;
        }

        StringBuilder formattedCode = new StringBuilder();
        String[] lines = str.split(";");

        for (String line : lines) {
            String trimmed = line.trim();
            if (!trimmed.isEmpty()) {
                formattedCode.append(trimmed).append(";\n");
            }
        }

        return formattedCode.toString();
    }


            private static final Pattern PASTE_PATTERN = Pattern.compile("@PASTE_TO\\(([^&]+)&(.+?)\\);");

            public static List<PasteTo>  extractPasteParams(String input) 
            {
                List<PasteTo> psto = new ArrayList<>();
                if (input == null) {
                    return null;
                }

                Matcher matcher = PASTE_PATTERN.matcher(input);
                while (matcher.find()) {

                   psto.add(new PasteTo(matcher.group(1), matcher.group(2)));
                }

                return psto;
            }

}
