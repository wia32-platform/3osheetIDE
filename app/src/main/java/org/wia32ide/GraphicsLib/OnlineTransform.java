// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.GraphicsLib;

import java.util.ArrayList;
import java.util.List;

import org.wia32ide.App;
import org.wia32ide.FBD.FBD;
import org.wia32ide.System.IO;


public class OnlineTransform {




    /**
     * Replaces the template placeholders {@code this} / {@code argumentN} with the block's real
     * operands (same rules as {@link #tagrename} for tags and {@link #online} for values), without
     * touching any figure. Text without placeholders is returned unchanged.
     */
    public static String resolve(String text, java.util.List<String> operands, boolean tag)
    {
        if (text == null || text.isEmpty() || operands == null || operands.isEmpty()) { return text; }
        if (tag)
        {
            if (text.equals("this")) { return operands.get(0); }
            if (text.contains("argument"))
            {
                int arg = IO.safeParseInt(text.replace("argument", ""), -1);
                return (arg >= 0 && arg < operands.size()) ? operands.get(arg) : "Error";
            }
            return text;
        }
        if (text.contains("this")) { return text.replace("this", operands.get(0)); }
        if (text.contains("argument"))
        {
            int arg = IO.safeParseInt(text.replace("argument", ""), -1);
            return (arg >= 0 && arg < operands.size()) ? operands.get(arg) : "";
        }
        return text;
    }

    public static void tagrename(FBD fbd)
    {    

         for(Figures fg: fbd.lists)
         {
                        if(fg.Tag!=null && !fg.Tag.isEmpty())
                        {

                                    if(fg.Tag.equals("this"))
                                    {fg.Tag = fbd.instruction.operands.get(0);}
                                    else if(fg.Tag.contains("argument")) 
                                    {
                                    
                                            int arg = IO.safeParseInt(fg.Tag.replace("argument",""),-1);
                                            if(arg>=0)
                                            {
                                            fg.Tag= arg < fbd.instruction.operands.size() ? fbd.instruction.operands.get(arg) : ""; 
                                            }
                                            else{
                                                fg.Tag="Error";
                                            }
                                            

                                    }
                                    

                                            for (Figures fi : fbd.lists)
                                            {
                                                if(fi.Style!=null && fi.Style.equals("box"))
                                                {
                                                    fi.dimension.width=fbd.getWidth();
                                                    
                                                }
                                            }

                            
                        }
                     
 
            }

               fbd.updateWidth();  
           
    }
    /** Parameter names of a FUNC block ("A;B;C"); blank entries are skipped. */
    public static String[] parameterNames(String list)
    {
        List<String> names = new ArrayList<>();
        if (list != null)
        {
            for (String raw : list.split(";"))
            {
                String name = raw.trim();
                if (!name.isEmpty()) { names.add(name); }
            }
        }
        return names.toArray(new String[0]);
    }

    /**
     * Inside a function its parameters are written by their short names (P1); the buffers are global variables
     * named <function>P1 (see GetCode). Replaces every whole-identifier use of a parameter name accordingly, so the
     * online view looks the value up under the name the compiler really uses.
     */
    public static String qualify(String text, String function, String[] params)
    {
        if (text == null || function == null || params == null) { return text; }
        for (String name : params)
        {
            text = text.replaceAll("(?<![A-Za-z0-9_.])" + java.util.regex.Pattern.quote(name) + "(?![A-Za-z0-9_])",
                                   java.util.regex.Matcher.quoteReplacement(function + name));
        }
        return text;
    }

    /**
     * Binds the blocks of one ladder task in program order and keeps track of the function being walked
     * (FUNC ... RET), so operands that are parameters of that function are bound to their buffers.
     */
    public static void onlineAll(List<FBD> blocks)
    {
        if (blocks == null) { return; }

        String function = null;
        String[] params = new String[0];

        for (FBD item : blocks)
        {
            if (item == null || item.instruction == null) { continue; }

            String name = item.instruction.name;
            List<String> ops = item.instruction.operands;
            boolean hasOperands = ops != null && !ops.isEmpty() && item.lists != null;

            if ("FUNC".equals(name))
            {
                if (hasOperands) { online(item, null, new String[0]); }   // the declaration itself stays as typed
                function = hasOperands ? ops.get(0) : null;
                params   = parameterNames(hasOperands && ops.size() > 1 ? ops.get(1) : "");
                continue;
            }

            if (hasOperands) { online(item, function, params); }

            if ("RET".equals(name)) { function = null; params = new String[0]; }
        }
    }

    public static void online(FBD fbd)
    {
        online(fbd, null, new String[0]);
    }

    public static void online(FBD fbd, String function, String[] params)
    {
            for (Figures fg : fbd.lists) 
            {         
                String name =  fbd.instruction.operands.get(0);
  
                 if(fg.Value!=null)
                 {  
                     if(fg.Value.contains("this"))
                     {
                        fg.Value = fg.Value.replace("this", name);
                     }
                     else if(fg.Value.contains("argument")) 
                     {
                        int arg = IO.safeParseInt(fg.Value.replace("argument",""),-1);
                        if(arg==-1)
                        {
                            fg.Value=""; 
                        }
                        else{
                             fg.Value = arg < fbd.instruction.operands.size() ? fbd.instruction.operands.get(arg) : "";
                        }

                      }   
                     fg.Value = qualify(fg.Value, function, params);
                     fg.sm = App.GetSymbol(fg.Value);
                                                                            
                                                                        
                }        
                                                                                                        
             }  
             
               //   fbd.updateWidth();  

    }

    
}