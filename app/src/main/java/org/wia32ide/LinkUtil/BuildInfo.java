// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.LinkUtil;
import javax.swing.JTextArea;


public class BuildInfo {

public JTextArea consoleTextArea;
    public BuildInfo(JTextArea consoleTextArea)
    {
        this.consoleTextArea = consoleTextArea;
    }



    public void clearConsole(byte[] rawData) 
{
    consoleTextArea.setText("");
    
    StringBuilder result = new StringBuilder();

    int size=0;

    for (int i = rawData.length-1; i >=0; i --) 
    {
        if(rawData[i]>0)
        {
            size=i;
            break;
        }
    }

    for (int i = 0; i <=size-3; i += 4) 
    {
        /*
        int instruction = 0;
        

            instruction = (rawData[i]<<24)|(rawData[i+1]<<16)|(rawData[i+2]<<8)|(rawData[i+3]);
            instruction&=0xFFF;

            zoshytASM.CPU.DecodeInstruction di = new DecodeInstruction();
             String nameopcode ="";
         if(rawData.length<=i ){break;}
         int nminstr = rawData[i];
         
           if(nminstr<di.arrinstr.length && nminstr>=0)
           {
                nameopcode = di.arrinstr[nminstr];
        

                if(nameopcode.contains("MODE"))
                {
                    nameopcode ="\r \n"+nameopcode;
                }
                

             String binaryString = i+"] "+nameopcode+" "+String.format("%32s", 
            Integer.toBinaryString(instruction))
            .replace(' ', '0');
        
             result.append(binaryString).append("\n");
            }

            */
         
    }
    
    consoleTextArea.setText(result.toString());
}
/*
    private String Print(VariableBase vr)
    {
        String str = vr.Address+"] "+vr.Type+" "+vr.Name+"\n";

        if(vr.variables!=null)
        {
            for (VariableBase its : vr.variables) {
                str += Print(its)+"\n";
            }
            
        }

        return str;
    }
    */
}
