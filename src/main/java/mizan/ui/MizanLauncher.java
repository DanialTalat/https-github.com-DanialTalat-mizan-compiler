package mizan.ui;

import javafx.application.Application;

/**
 * Plain launcher wrapper so MizanApp can start cleanly from either
 * the classpath or module-path on JDK 17/21/24.
 */
public class MizanLauncher {
    public static void main(String[] args) {
        Application.launch(MizanApp.class, args);
    }
}
