// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.System;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.wia32ide.FBD.FBD;
import org.wia32ide.GraphicsLib.Figures;
import org.wia32ide.GraphicsLib.OnlineTransform;
import org.wia32ide.LDscript.LD;
import org.wia32ide.LDscript.LDInstruction;
import org.wia32ide.LDscript.LDParser;
import org.wia32ide.LDscript.LDSyntaxException;
import org.wia32ide.System.StartOpenSystem.LD_Unit;



public class GetCompile {


    public static List<FBD> responseCompile(List<LDInstruction> ldlist , org.wia32ide.System.StartOpenSystem.Model model)
    {
        if (model == null || model.LD == null) {
            throw new IllegalStateException("Instruction model is not loaded; load the PLC instruction set before compiling.");
        }
                        

                        
                     List<FBD> fbdlist = new ArrayList<>();
                       
                                for (LDInstruction item : ldlist) 
                                {
                                

                                    Optional<LD_Unit> foundUnit = model.LD.stream().filter(unit -> unit != null && item.name != null && item.name.equals(unit.Name)).findFirst();
                                    if (foundUnit.isEmpty()) {
                                        // not a built-in block: look in the project's user library
                                        foundUnit = Optional.ofNullable(org.wia32ide.App.session().findUnit(item.name));
                                    }
                                    
                                    // a name that is neither a block of the instruction set / the project library
                                    // nor a service instruction (START, END, ...) is a mistake in the program
                                    if (foundUnit.isEmpty() && !LDParser.isServiceName(item.name)) {
                                        throw new LDSyntaxException("Unknown instruction @" + item.name
                                                + "(...): there is no such block in the instruction set or in the project library", item.StartIndex);
                                    }

                                    FBD fbd = new FBD(item);


                                    
                                                        
                                    if (foundUnit.isPresent()) 
                                    {
                                        LD_Unit ldu = foundUnit.get();
                                        fbd.listsCopy(ldu);
                                        fbd.setWidth(fbd.ld_unit.Width);
                                        fbd.setHeight(fbd.ld_unit.Height);

                                            if(fbd.lists!=null)
                                            {OnlineTransform.tagrename(fbd);}
                                    }

                                    fbdlist.add(fbd);


                                }
                   
                        return fbdlist;

    }
    


}
