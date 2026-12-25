// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.Compile;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class TypeObjectCodeUnit {

    private String types;
    private String data;
    private String code;
    private String defines;
    private List<PasteTo> pasteto;
    public TypeObjectCodeUnit(String types, String data, String code, String defines, List<PasteTo> pasteto)
    {
         this.types   =   types;
         this.data    =    data;
         this.code    =    code;
         this.defines = defines;
         this.pasteto = pasteto;
    }

    public String getTypes()
    {      if(types==null){return "";}
           return types;
    }
    public String getData()
    {      if(data==null){return "";}
           return data;
    }
    public String getCode()
    {      
           if(code==null){return "";}
           return code;
    } 
    public String getDefines()
    {      
           if(defines==null){return "";}
           return defines;
    } 
    public List<PasteTo> getPasteTo()
    {      
           return pasteto;
    } 
}
