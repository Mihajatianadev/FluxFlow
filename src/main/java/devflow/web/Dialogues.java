package devflow.web;

import java.io.File;
import java.lang.reflect.InvocationTargetException;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

/** Choisir un fichier ou un dossier : une page web ne peut pas donner de chemin complet. */
final class Dialogues {
    private Dialogues() {
    }

    /** @return le chemin choisi, ou null si l'utilisateur annule. */
    static synchronized String choisir(boolean dossier, String depart, String proposition) {
        String[] choisi = new String[1];
        try {
            SwingUtilities.invokeAndWait(() -> {
                try {
                    UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
                } catch (Exception e) {
                    // l'apparence par défaut convient
                }
                // Un parent « toujours au-dessus » évite que la boîte s'ouvre derrière la fenêtre.
                JFrame parent = new JFrame("FluxFlow");
                parent.setUndecorated(true);
                parent.setAlwaysOnTop(true);
                parent.setLocationRelativeTo(null);
                parent.setVisible(true);
                File actuel = depart.isBlank() ? null : new File(depart);
                JFileChooser choix = new JFileChooser();
                choix.setFileSelectionMode(dossier ? JFileChooser.DIRECTORIES_ONLY : JFileChooser.FILES_ONLY);
                if (actuel != null && actuel.exists()) {
                    choix.setCurrentDirectory(actuel.isDirectory() ? actuel : actuel.getParentFile());
                }
                boolean ok;
                if (proposition.isEmpty()) {
                    ok = choix.showOpenDialog(parent) == JFileChooser.APPROVE_OPTION;
                } else {
                    choix.setSelectedFile(new File(choix.getCurrentDirectory(), proposition));
                    ok = choix.showSaveDialog(parent) == JFileChooser.APPROVE_OPTION
                            && (!choix.getSelectedFile().exists() || JOptionPane.showConfirmDialog(parent,
                                    "Remplacer " + choix.getSelectedFile() + " ?", "FluxFlow",
                                    JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION);
                }
                if (ok) {
                    choisi[0] = choix.getSelectedFile().getAbsolutePath();
                }
                parent.dispose();
            });
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (InvocationTargetException e) {
            throw new IllegalStateException(e.getCause());
        }
        return choisi[0];
    }
}
