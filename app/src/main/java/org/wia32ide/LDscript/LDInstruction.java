// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.LDscript;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;



    public class LDInstruction {
        
        public String Id;
        public LDTypes type;
        public List<String> operands = new ArrayList<>();
        /**
         * Data type letter (B, W, R) of every operand, parallel to {@link #operands}.
         * Empty string = not chosen. Used to fill %LOAD_DATA_TYPE% / %STORE_DATA_TYPE% in the block code (-> LDWI / SDWI).
         */
        public List<String> operandTypes = new ArrayList<>();
        public String name;
        public int StartIndex;
        public int EndIndex; 

            public enum LDTypes {
        START, END, SRG, ENRG, INF, BST, BND, NXB, NOP, INSTR
    }

    /** Allowed data type letters for %LOAD_DATA_TYPE% / %STORE_DATA_TYPE%. */
    public static final String[] DATA_TYPES = {"B", "W", "R"};
    /** Type used when the user did not choose one. */
    public static final String DEFAULT_DATA_TYPE = "W";

    /** Type letter of operand {@code i}, or "" when not chosen. */
    public String getOperandType(int i)
    {
        if (operandTypes == null || i < 0 || i >= operandTypes.size() || operandTypes.get(i) == null) { return ""; }
        return operandTypes.get(i);
    }

    public void setOperandTypes(List<String> types)
    {
        this.operandTypes = new ArrayList<>();
        if (types != null) { this.operandTypes.addAll(types); }
    }

    public void setOperands(List<String> operands)
    {
            this.Id = UUID.randomUUID().toString();
            this.operands = new ArrayList<>();

            for (String string : operands) {
                this.operands.add(string);
            }
    }

        @Override
        public String toString() {
            
            
                                    String fbd = "@"+name+"({insertoperands});";
                                    String ops="";
                                    for(int i=0; i<operands.size();i++)
                                    {
                                        String t = getOperandType(i);
                                        ops+=operands.get(i)+(t.isEmpty() ? "" : ":"+t)+",";
                                    }

                                    fbd = fbd.replace("{insertoperands}", ops);
                                    fbd = fbd.replace(",)", ")");


                  return fbd;

        }
    


}
