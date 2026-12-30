package devflow;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Properties;

/** Réglages enregistrés dans %APPDATA%\FluxFlow\reglages.properties. */
public final class Reglages {
    public static final String PORT_WEB = "port.web";
    public static final String PORT_MARIADB = "port.mariadb";
    public static final String PORT_POSTGRESQL = "port.postgresql";

    private final Path fichier;
    private final Properties valeurs = new Properties();
    private String avertissement;

    private Reglages(Path fichier) {
        this.fichier = fichier;
        valeurs.setProperty(PORT_WEB, "8081");
        valeurs.setProperty(PORT_MARIADB, "3306");
        valeurs.setProperty(PORT_POSTGRESQL, "5432");
    }

    public static Path fichierParDefaut() {
        String appData = System.getenv("APPDATA");
        Path base = appData != null ? Path.of(appData) : Path.of(System.getProperty("user.home"));
        return base.resolve("FluxFlow").resolve("reglages.properties");
    }

    /** L'application s'appelait DevFlow : recopie ses réglages et son schéma au premier lancement. */
    public static void reprendreAncienDossier() {
        Path nouveau = fichierParDefaut().getParent();
        Path ancien = nouveau.resolveSibling("DevFlow");
        for (String nom : new String[] {"reglages.properties", "schema.properties"}) {
            try {
                if (Files.exists(ancien.resolve(nom)) && !Files.exists(nouveau.resolve(nom))) {
                    Files.createDirectories(nouveau);
                    Files.copy(ancien.resolve(nom), nouveau.resolve(nom));
                }
            } catch (IOException e) {
                // tant pis : les réglages seront détectés à nouveau
            }
        }
    }

    public static Reglages charger(Path fichier) {
        Reglages r = new Reglages(fichier);
        if (Files.exists(fichier)) {
            try (Reader in = Files.newBufferedReader(fichier, StandardCharsets.UTF_8)) {
                r.valeurs.load(in);
            } catch (IOException | IllegalArgumentException e) {
                r.avertissement = "Réglages illisibles (" + fichier + ") : " + e.getMessage();
            }
        }
        return r;
    }

    public boolean existe() {
        return Files.exists(fichier);
    }

    public Path fichier() {
        return fichier;
    }

    public String avertissement() {
        return avertissement;
    }

    public String lire(String cle) {
        return valeurs.getProperty(cle, "");
    }

    public String lire(Outil outil) {
        return lire("chemin." + outil.name());
    }

    public void ecrire(String cle, String valeur) {
        valeurs.setProperty(cle, valeur.trim());
    }

    public void ecrire(Outil outil, String chemin) {
        ecrire("chemin." + outil.name(), chemin);
    }

    /** Écrit dans un fichier temporaire puis le renomme, pour ne pas laisser un fichier à moitié écrit. */
    public void enregistrer() throws IOException {
        Files.createDirectories(fichier.getParent());
        Path temporaire = fichier.resolveSibling(fichier.getFileName() + ".tmp");
        try (Writer out = Files.newBufferedWriter(temporaire, StandardCharsets.UTF_8)) {
            valeurs.store(out, "Reglages FluxFlow");
        }
        Files.move(temporaire, fichier, StandardCopyOption.REPLACE_EXISTING);
    }
}
