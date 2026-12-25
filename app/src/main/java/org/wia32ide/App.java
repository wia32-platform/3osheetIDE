// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide;

import java.awt.Dimension;
import java.awt.Image;
import java.awt.Toolkit;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Objects;

import javax.swing.JFrame;
import javax.swing.SwingUtilities;
import org.wia32ide.Compile.BuildSettings;
import org.wia32ide.LinkUtil.DebugBuild.Symbol;
import org.wia32ide.LinkUtil.DeviceController;
import org.wia32ide.LinkUtil.DeviceListener;
import org.wia32ide.Windows.MainWindow;


public class App {

    private static final AppSession SESSION = new AppSession();

    /** Shared session for the currently open project/workspace. */
    public static AppSession session() {
        return SESSION;
    }

    private static final DeviceController DEVICE = createDevice();

    /** Device work (COM port, flashing, Online); does not depend on the UI panel. */
    public static DeviceController device() {
        return DEVICE;
    }

    private static DeviceController createDevice() {
        DeviceController device = new DeviceController(SESSION::symbols, App::firmwarePath);
        device.addListener(new DeviceListener() {
            @Override
            public void onStateChanged() {
                SESSION.IsOnline = device.isOnline();
            }

            @Override
            public void onVariablesUpdated() {
                SwingUtilities.invokeLater(() -> {
                    if (frame != null) {
                        frame.repaint();
                    }
                });
            }
        });
        return device;
    }

    private static Path firmwarePath() {
        BuildSettings s = BuildSettings.load();
        return Paths.get(s.outputDir).resolve(s.binName).toAbsolutePath().normalize();
    }

    // UI-level state remains here for now; it is not project/domain state.
    public static JFrame frame;
    public static int screenWidth, screenHeight;

    public static void main(String[] args) {
        SwingUtilities.invokeLater(App::initializeUi);
    }

    private static void initializeUi() {


        frame = new CustomFrame("3o|||sheet");
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setLayout(null);



        Image icon = Toolkit.getDefaultToolkit().getImage(
            Objects.requireNonNull(App.class.getResource("/logo.png"))
        );
        frame.setIconImage(icon);









        sizeinit();
        MainWindow.EmptyInit(frame);
        frame.setVisible(true);
    }

    public static void sizeinit() {
        Dimension screenSize = Toolkit.getDefaultToolkit().getScreenSize();
        screenWidth = screenSize.width;
        screenHeight = screenSize.height - 25;
    }

    public static Symbol GetSymbol(String name)
    {


      for(Symbol sm :SESSION.symbols())
      {
           if(name!=null && name.equals(sm.complexid))
           {
              return sm;
           }
      }


       return null;
    }
}
