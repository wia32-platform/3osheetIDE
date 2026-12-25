// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.LinkUtil;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import org.wia32ide.Types.DataType;



public class DebugBuild {

    public int StartAddressCode;
    public int InitDataAddress;
    public int DataAddress;
    public int sizeprogram;

    public static final String XML_BEGIN_MARKER = "#####XML_SYMBOLS_BEGIN#####";
    public static final String XML_END_MARKER   = "#####XML_SYMBOLS_END#####";

    public List<Symbol> instructions;
    public List<Symbol> symbols;
    public String Text;

    public DebugBuild(int StartAddressCode, int InitDataAddress, int DataAddress, int sizeprogram) {
        this.symbols      = new ArrayList<>();
        this.instructions = new ArrayList<>();
        this.StartAddressCode = StartAddressCode;
        this.InitDataAddress  = InitDataAddress;
        this.DataAddress      = DataAddress;
        this.sizeprogram      = sizeprogram;
    }

public static class Symbol {
    public int Address;
    public String complexid;
    public String Type;
    public int size;
    /** Replaced as a whole (SymbolMemory.apply); read through a local copy. */
    public volatile byte[] Value = new byte[8];
    public org.wia32ide.Types.DataType DataType;

    public Symbol(int Address, String complexid, String Type, int size) {
        this.Address   = Address;
        this.complexid = complexid;
        this.Type      = Type;
        this.size      = size;
        // Type is null for symbols the compiler marked NONE (arrays, structs, ...)
        switch (Type == null ? "" : Type) {
            case "byte":    DataType = org.wia32ide.Types.DataType.BYTE;    break;
            case "word":    DataType = org.wia32ide.Types.DataType.WORD;    break;
            case "dword":   DataType = org.wia32ide.Types.DataType.DWORD;   break;
            case "qword":   DataType = org.wia32ide.Types.DataType.QWORD;   break;
            case "pointer": DataType = org.wia32ide.Types.DataType.POINTER; break;
            default:
                DataType = null;
                break;
        }
    }

    public String getValueAsHex() {
        if (size <= 0) return "";
        final byte[] v = Value;
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < Math.min(size, v.length); i++) {
            sb.append(String.format("%02X ", v[i]));
        }
        return sb.toString().trim();
    }

    public long getValue() {
        if (this.DataType == null) return 0;
        final byte[] Value = this.Value;   // one snapshot: the polling thread may replace the array

        // The & 0xFF mask converts a signed byte to an unsigned int
        switch (this.DataType) {
            case BYTE:
                return Value[0] & 0xFF;
                
            case WORD:
                return ((Value[1] & 0xFF) << 8) | 
                       (Value[0] & 0xFF);
                
            case DWORD:
            case POINTER: // In 32-bit IDEs a pointer usually equals a DWORD
                return ((long)(Value[3] & 0xFF) << 24) |
                       ((Value[2] & 0xFF) << 16) |
                       ((Value[1] & 0xFF) << 8)  |
                       (Value[0] & 0xFF);
                
            case QWORD:
                // Assemble a 64-bit number from 8 bytes
                long qwordVal = 0;
                for (int i = 0; i < 8; i++) {
                    qwordVal |= ((long)(Value[i] & 0xFF) << (i * 8));
                }
                return qwordVal;

            default:
                return 0;
        }
    }
}


    /**
     * Takes the text of the compiler's *_dump.txt, cuts out the XML between the markers
     * and parses it into a symbol list (name, type, address, size).
     * If there are no markers or the XML is broken, returns an empty list.
     */
    public List<Symbol> deserializeSymbolsFromDump(String dumpText)
    {
        List<Symbol> result = new ArrayList<>();
        if (dumpText == null) return result;

        int b = dumpText.indexOf(XML_BEGIN_MARKER);
        int e = dumpText.indexOf(XML_END_MARKER);
        if (b < 0 || e < 0 || e <= b) return result;

        String xml = dumpText.substring(b + XML_BEGIN_MARKER.length(), e).trim();
        if (xml.isEmpty()) return result;

        try {
            DocumentBuilderFactory f = DocumentBuilderFactory.newInstance();
            f.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            f.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            DocumentBuilder db = f.newDocumentBuilder();
            Document doc = db.parse(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)));

            NodeList nodes = doc.getElementsByTagName("symbol");
            for (int i = 0; i < nodes.getLength(); i++) {
                Element el = (Element) nodes.item(i);

                String name = el.getAttribute("name");
                String type = el.getAttribute("type");
                int address = Integer.parseInt(el.getAttribute("address"));
                String sz   = el.getAttribute("size");
                int size    = sz.isEmpty() ? 0 : Integer.parseInt(sz);

                result.add(new Symbol(address,
                        name.equals("UNNAMED") ? null : name,
                        type.equals("NONE") ? null : type,
                        size));
            }
        } catch (Exception ex) {
            System.err.println("Symbols XML parse error: " + ex.getMessage());
            result.clear();
        }
        return result;
    }

    /** Parses the dump and puts the result into this.symbols. */
    public void loadSymbolsFromDump(String dumpText)
    {
        this.symbols = deserializeSymbolsFromDump(dumpText);
    }

public List<Symbol> deserializeSymbolsFromText(String text)
{
    List<Symbol> result = new ArrayList<>();
    if (text == null || text.trim().isEmpty()) return result;

    // Split the WHOLE text by any whitespace
    // (spaces, tabs, line breaks): the data may be on one line
    String[] tokens = text.trim().split("\\s+");

    // Walk the tokens in pairs: (address, name)
    for (int i = 0; i + 1 < tokens.length; i += 2) {
        String addrStr = tokens[i].trim();
        String name    = tokens[i + 1].trim();

        int address;
        try {
            String lower = addrStr.toLowerCase();
            if (lower.startsWith("0x")) {
                address = Integer.parseInt(addrStr.substring(2), 16);
            } else if (lower.endsWith("h")) {
                address = Integer.parseInt(
                        addrStr.substring(0, addrStr.length() - 1), 16);
            } else {
                address = Integer.parseInt(addrStr);
            }
        } catch (NumberFormatException ex) {
            // If the token is not an address, shift the window by one and retry
            i -= 1;
            continue;
        }

        String complexid = name.equals("UNNAMED") ? null : name;

        // type and size are unknown in this format
        Symbol sym = new Symbol(address, complexid, null, 0);
        result.add(sym);
    }

    return result;
}



public boolean IsPrimetiv()
{



    return false;
}











}
