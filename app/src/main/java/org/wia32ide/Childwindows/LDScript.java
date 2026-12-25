// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.Childwindows;

import javax.swing.*;
import java.awt.*;

import org.wia32ide.App;
import org.wia32ide.LDscript.LDInstruction;
import org.wia32ide.LDscript.LDParser;
import org.wia32ide.System.GetCompile;
import org.wia32ide.Project.Task;
import java.util.List;


public class LDScript extends JDialog {
    
    private JTextArea textArea;
    private JTextArea rightTextArea; // Text area of the right pane
    private JButton saveButton;
    private JButton findButton;
    private JButton replaceButton;
    private JTextField findField;
    private JTextField replaceField;
    private Task task;
    private int currentFindIndex = -1;
    
    public LDScript() {
        super(App.frame, "LD Script", true);
        initializeWindow();
        addComponents();

        task = App.session().currentTask();
        if (task == null || task.Program == null) {
            throw new IllegalStateException("No open LD task.");
        }

        String st = task.Program.replaceAll("[\\r\\n]+", " ");

        st = st.replaceAll(" {2,}", " ").trim();

        st = st.replace(";","; \n");

        textArea.setText(st);


    }
    
    private void initializeWindow() {
        // Width raised from 350 to 700 because there are two panes now
        setSize(700, 650); 
        setLocationRelativeTo(getParent());
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
    }
    
    protected void addComponents() {
        // Compact search panel
        JPanel searchPanel = createSearchPanel();
        
        // --- LEFT PANE ---
        textArea = new JTextArea();
        setupTextArea(textArea);
        JScrollPane leftScrollPane = new JScrollPane(textArea);
        setupScrollPane(leftScrollPane);
        
        // --- RIGHT PANE ---
        rightTextArea = new JTextArea();
        setupTextArea(rightTextArea);
        
        
        String asmcode = java.util.Objects.toString(App.session().generatedCode, "");   // null until the first build
        asmcode = asmcode.replace("\r\n", "\n").replace("\r", "\n");
        asmcode = asmcode.replaceAll("(?m)^[ \\t]+$", "");
        asmcode = asmcode.replaceAll("\\n{2,}", "\n").trim() + "\n";
        rightTextArea.setText(asmcode); 
        JScrollPane rightScrollPane = new JScrollPane(rightTextArea);
        setupScrollPane(rightScrollPane);
        
        // --- SPLIT PANE ---
        JSplitPane splitPane = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, leftScrollPane, rightScrollPane);
        splitPane.setResizeWeight(0.5); // Split exactly 50/50
        splitPane.setContinuousLayout(true);
        
        // Panel with the save button
        JPanel buttonPanel = createButtonPanel();
        
        // Add the components to the dialog
        getContentPane().setLayout(new BorderLayout());
        getContentPane().add(searchPanel, BorderLayout.NORTH);
        getContentPane().add(splitPane, BorderLayout.CENTER); // splitPane instead of scrollPane
        getContentPane().add(buttonPanel, BorderLayout.SOUTH);

        loadProgramText();
    }
    
    private JPanel createSearchPanel() {
        JPanel searchPanel = new JPanel();
        searchPanel.setLayout(new BoxLayout(searchPanel, BoxLayout.Y_AXIS));
        
        // Search panel
        JPanel findPanel = new JPanel(new BorderLayout(2, 0));
        findField = new JTextField();
        findField.setPreferredSize(new Dimension(0, 22));
        findField.setMaximumSize(new Dimension(Integer.MAX_VALUE, 22));
        findPanel.add(findField, BorderLayout.CENTER);
        
        findButton = new JButton("search");
        findButton.setPreferredSize(new Dimension(70, 22));
        findButton.setMaximumSize(new Dimension(70, 22));
        findButton.setMargin(new Insets(0, 2, 0, 2));
        findButton.addActionListener(e -> findText());
        findPanel.add(findButton, BorderLayout.EAST);
        
        // Replace panel
        JPanel replacePanel = new JPanel(new BorderLayout(2, 0));
        replaceField = new JTextField();
        replaceField.setPreferredSize(new Dimension(0, 22));
        replaceField.setMaximumSize(new Dimension(Integer.MAX_VALUE, 22));
        replacePanel.add(replaceField, BorderLayout.CENTER);
        
        replaceButton = new JButton("replace");
        replaceButton.setPreferredSize(new Dimension(70, 22));
        replaceButton.setMaximumSize(new Dimension(70, 22));
        replaceButton.setMargin(new Insets(0, 2, 0, 2));
        replaceButton.addActionListener(e -> replaceText());
        replacePanel.add(replaceButton, BorderLayout.EAST);
        
        // Add the panels to the main search panel
        searchPanel.add(findPanel);
        searchPanel.add(Box.createVerticalStrut(2));
        searchPanel.add(replacePanel);
        
        // Fixed height for the whole search panel
        searchPanel.setPreferredSize(new Dimension(0, 50));
        searchPanel.setMaximumSize(new Dimension(Integer.MAX_VALUE, 50));
        
        return searchPanel;
    }
    
    // The JTextArea argument lets the method configure both panes
    private void setupTextArea(JTextArea area) {
        area.setLineWrap(false);
        area.setWrapStyleWord(false);
        area.setBackground(Color.DARK_GRAY);
        area.setForeground(Color.YELLOW);
        area.setCaretColor(Color.WHITE);
        area.setFont(new Font("Monospaced", Font.PLAIN, 12));
    }
    
    private void setupScrollPane(JScrollPane scrollPane) {
        scrollPane.setVerticalScrollBarPolicy(ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED);
        scrollPane.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_AS_NEEDED);
    }
    
    private JPanel createButtonPanel() {
        saveButton = new JButton("Save");
        saveButton.addActionListener(e -> saveVariables());
        
        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        buttonPanel.add(saveButton);
        
        return buttonPanel;
    }
    
    private void loadProgramText() {
        task = App.session().currentTask();
        Update();
    }
    
    
    private void findText() {
        String searchText = findField.getText().trim();
        if (searchText.isEmpty()) {
            return;
        }
        
        String text = textArea.getText();
        int index = text.indexOf(searchText, currentFindIndex + 1);
        
        if (index == -1) {
            // Start searching from the beginning
            index = text.indexOf(searchText);
            if (index == -1) {
                return; // Text not found
            }
        }
        
        // Select the found text
        textArea.setCaretPosition(index);
        textArea.select(index, index + searchText.length());
        textArea.grabFocus();
        
        currentFindIndex = index;
    }
    
    private void replaceText() {
        String searchText = findField.getText().trim();
        String replaceText = replaceField.getText();
        
        if (searchText.isEmpty()) {
            return;
        }
        
        String text = textArea.getText();
        String newText = text.replace(searchText, replaceText);
        textArea.setText(newText);
        
        // Reset the search index after replacing
        currentFindIndex = -1;
    }

private void saveVariables() {

    String text = textArea.getText();
    try {
        // check the text before it replaces the program: a wrong text is not applied
        org.wia32ide.System.GetCompile.responseCompile(
                new org.wia32ide.LDscript.LDParser(text).getParsedInstructions(), App.session().model);
    } catch (org.wia32ide.LDscript.LDSyntaxException e) {
        javax.swing.JOptionPane.showMessageDialog(this, e.locate(text, null).getMessage(),
                "LD Script: error in the program", javax.swing.JOptionPane.ERROR_MESSAGE);
        return;
    }
    task.updateProgram(text);
    dispose();
}

    
    public void Update() {
     //   StringBuilder str = new StringBuilder();
       // for (String line : arr) {
       //     str.append(line).append("\n\n");
       // }
      // textArea.setText(str.toString());
    }
    
    public String getText() {
        return textArea.getText();
    }
    
    public String getRightText() {
        return rightTextArea.getText();
    }


public static String extractStartEndBlock(String text) {
    if (text == null || text.isEmpty()) return "";

    // \\s* before brackets and semicolons guards against line breaks where markers join
    java.util.regex.Pattern pattern = java.util.regex.Pattern.compile(
        "@START(?:\\s*\\(\\s*\\))?\\s*;(?:\"[^\"]*\"|\\s|\\S)*?@END(?:\\s*\\(\\s*\\))?\\s*;", 
        java.util.regex.Pattern.DOTALL
    );
    java.util.regex.Matcher matcher = pattern.matcher(text);

    return matcher.find() ? matcher.group().trim() : "";
}

public static String[] extractInstructions(String blockText) {
    if (blockText == null || blockText.isEmpty()) return new String[0];
    java.util.regex.Pattern pattern = java.util.regex.Pattern.compile(
        "@[A-Za-z0-9_]+\\s*\\((?:\"[^\"]*\"|\\s|\\S)*?\\)\\s*;", 
        java.util.regex.Pattern.DOTALL
    );
    java.util.regex.Matcher matcher = pattern.matcher(blockText);

    java.util.List<String> instructions = new java.util.ArrayList<>();
    while (matcher.find()) {
        instructions.add(matcher.group().trim());
    }

    return instructions.toArray(new String[0]);
}





}
