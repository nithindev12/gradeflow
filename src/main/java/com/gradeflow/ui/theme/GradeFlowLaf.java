package com.gradeflow.ui.theme;

import com.formdev.flatlaf.FlatLightLaf;

import javax.swing.UIManager;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * GradeFlow's Swing look and feel: FlatLaf Light with the GradeFlow palette.
 *
 * <p>This is a genuine "is-a" relationship: GradeFlowLaf <em>is a</em> FlatLaf
 * light theme. FlatLaf automatically loads {@code GradeFlowLaf.properties} from
 * this package because the file has the same name as the class; that file holds
 * the theme overrides (accent colour, corner radii, table row height, ...).</p>
 */
public class GradeFlowLaf extends FlatLightLaf {

    private static final Logger LOG = Logger.getLogger(GradeFlowLaf.class.getName());

    public static final String NAME = "GradeFlow Light";

    /** Installs the theme; falls back to the platform look and feel if FlatLaf fails. */
    public static boolean install() {
        try {
            boolean installed = setup(new GradeFlowLaf());
            // Lets Swing find FlatLaf's UI classes when launched from "mvn exec:java".
            UIManager.put("ClassLoader", GradeFlowLaf.class.getClassLoader());
            return installed;
        } catch (RuntimeException | LinkageError e) {
            LOG.log(Level.WARNING, "FlatLaf could not be installed; using the system look and feel", e);
            try {
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            } catch (Exception ignored) {
                // keep Swing's default look and feel
            }
            return false;
        }
    }

    @Override
    public String getName() {
        return NAME;
    }
}
