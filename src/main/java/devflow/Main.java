package devflow;

import devflow.web.Serveur;
import java.awt.Desktop;
import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.swing.JOptionPane;

/** FluxFlow : un petit serveur local, et une fenêtre Edge sans barre d'adresse. */
public final class Main {
    public static void main(String[] args) {
        try {
            Reglages.reprendreAncienDossier();
            Serveur serveur = new Serveur(Reglages.charger(Reglages.fichierParDefaut()));
            if ("1".equals(System.getenv("FLUXFLOW_SANS_FENETRE"))) {
                System.out.println(serveur.adresse());
            } else {
                ouvrir(serveur.adresse());
            }
            serveur.attendreFermeture();
            System.exit(0);
        } catch (IOException | InterruptedException e) {
            JOptionPane.showMessageDialog(null, "FluxFlow ne démarre pas : " + e.getMessage(), "FluxFlow",
                    JOptionPane.ERROR_MESSAGE);
            System.exit(1);
        }
    }

    private static void ouvrir(String adresse) throws IOException {
        for (String racine : new String[] {"ProgramFiles(x86)", "ProgramFiles", "LOCALAPPDATA"}) {
            String dossier = System.getenv(racine);
            Path edge = dossier == null ? null : Path.of(dossier, "Microsoft", "Edge", "Application", "msedge.exe");
            if (edge != null && Files.isRegularFile(edge)) {
                // Profil à part : la fenêtre ne se mélange pas avec la navigation habituelle.
                new ProcessBuilder(edge.toString(), "--app=" + adresse,
                        "--user-data-dir=" + Reglages.fichierParDefaut().resolveSibling("fenetre"),
                        "--no-first-run", "--no-default-browser-check", "--disable-background-mode",
                        "--window-size=1320,860").start();
                return;
            }
        }
        Desktop.getDesktop().browse(URI.create(adresse));
    }
}
