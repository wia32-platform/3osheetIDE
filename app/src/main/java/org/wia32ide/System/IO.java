// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.System;

import java.io.DataOutputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;

import javax.swing.JFileChooser;

import org.wia32ide.App;
import org.wia32ide.System.StartOpenSystem.Model;
import org.wia32ide.System.StartOpenSystem.ModelXml;


public class IO {

    public static String get(String path) {
        try {
            return new String(Files.readAllBytes(Paths.get(path)), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("Unable to read file: " + path, e);
        }
    }

    public static boolean put(String defaultFileName, String content) {
    JFileChooser fileChooser = new JFileChooser();
    fileChooser.setDialogTitle("Choice Folder: ");
    fileChooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
    

    fileChooser.setSelectedFile(new java.io.File(defaultFileName));
    
    int userSelection = fileChooser.showSaveDialog(null);
    
    if (userSelection == JFileChooser.APPROVE_OPTION) {
        java.io.File selectedDir = fileChooser.getSelectedFile();
        Path filePath = Paths.get(selectedDir.getAbsolutePath(), defaultFileName);

        App.session().projectPath = filePath.toString();
        
        try {
            Files.write(filePath, content.getBytes(StandardCharsets.UTF_8));
            return true;
        } catch (IOException e) {
            System.err.println("Error writing to file: " + e.getMessage());
            return false;
        }
    }
    return false;
}





 public static void writeByteArray(byte[] byteArray, String filePath) {
        try (FileOutputStream fos = new FileOutputStream(filePath)) {
            fos.write(byteArray);
        } catch (IOException e) {
            System.err.println("Error writing byte array to file: " + e.getMessage());
        }
    }







    public static boolean append(String path, String content) {
        try {
            Files.write(Paths.get(path), content.getBytes(StandardCharsets.UTF_8),
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            return true;
        } catch (IOException e) {
            System.err.println("Error appending to file: " + e.getMessage());
            return false;
        }
    }



    /** Resource holding the built-in function block model. */
    public static final String GUNITS_RESOURCE = "GUnits.xml";

    /** Loads the built-in function block model without mutating application state. */
    public static Model loadGUnitModel() {
        try (InputStream inputStream = Thread.currentThread()
                .getContextClassLoader()
                .getResourceAsStream(GUNITS_RESOURCE)) {
            if (inputStream == null) {
                throw new IllegalStateException("Resource " + GUNITS_RESOURCE + " was not found");
            }
            String content = new String(inputStream.readAllBytes(), StandardCharsets.UTF_8);
            return ModelXml.read(content);
        } catch (IOException e) {
            throw new IllegalStateException("Unable to load function block model " + GUNITS_RESOURCE, e);
        }
    }

    /** Backwards-compatible initializer for existing callers. */
    public static void GUnitInit() {
        App.session().model = loadGUnitModel();
    }

    public static int safeParseInt(String str, int defaultValue) {
    if (str == null || str.trim().isEmpty()) {
        return defaultValue;
    }
    try {
        return Integer.parseInt(str.trim());
    } catch (NumberFormatException e) {
        return defaultValue; // Default value is returned on error
    }
}






    
}