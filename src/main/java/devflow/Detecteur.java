package devflow;

import java.io.File;
import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/** Cherche les outils sur le poste. Ne lance et ne modifie rien. */
public final class Detecteur {

    public Optional<String> detecter(Outil outil) {
        return switch (outil) {
            case PROJETS -> premier(enDossier(disques("ITU/PROJETS", "Projets", "xampp/htdocs")));
            case VSCODE -> premier(dansPath("code.cmd"),
                    env("LOCALAPPDATA", "Programs/Microsoft VS Code/bin/code.cmd"),
                    env("ProgramFiles", "Microsoft VS Code/bin/code.cmd"));
            case GIT -> premier(dansPath("git.exe"), env("ProgramFiles", "Git/cmd/git.exe"));
            case PHP -> premier(dansPath("php.exe"), disques("xampp/php/php.exe"));
            case COMPOSER -> premier(dansPath("composer.bat"),
                    env("ProgramData", "ComposerSetup/bin/composer.bat"));
            case JDK_DEFAUT -> jdkParDefaut();
            case JDK_RECENT -> jdkRecent();
            case MAVEN -> premier(dansPath("mvn.cmd"), sousDossiers("apache-maven*", "bin/mvn.cmd",
                    env("ProgramFiles", "Apache"), disques("")));
            case TOMCAT -> premier(enDossier(envValeur("CATALINA_HOME")), enDossier(disques("xampp/tomcat")),
                    sousDossiers("apache-tomcat*", "",
                            disques("", "Server"), env("ProgramFiles", "Apache Software Foundation")));
            // Le dossier sans numéro de version passe avant wildfly-10, wildfly-26, etc.
            case WILDFLY -> premier(enDossier(envValeur("JBOSS_HOME")),
                    enDossier(disques("Server/wildfly", "wildfly")),
                    sousDossiers("wildfly*", "", disques("", "Server")));
            case MARIADB -> premier(dansPath("mysql.exe"), disques("xampp/mysql/bin/mysql.exe"));
            case PSQL -> premier(dansPath("psql.exe"),
                    sousDossiers("*", "bin/psql.exe", env("ProgramFiles", "PostgreSQL")));
            case SQLITE -> premier(dansPath("sqlite3.exe"), disques("sqlite/sqlite3.exe"));
            case NODE -> premier(dansPath("node.exe"), env("ProgramFiles", "nodejs/node.exe"));
            case PYTHON -> premier(dansPath("py.exe"), dansPath("python.exe"));
        };
    }

    /** Version majeure d'après le fichier « release » du JDK, 0 si inconnue. */
    public static int versionJdk(Path dossier) {
        try {
            for (String ligne : Files.readAllLines(dossier.resolve("release"))) {
                if (ligne.startsWith("JAVA_VERSION=")) {
                    String[] parties = ligne.substring(13).replace("\"", "").split("[._+-]");
                    int majeure = Integer.parseInt(parties[0]);
                    return majeure == 1 ? Integer.parseInt(parties[1]) : majeure;
                }
            }
        } catch (IOException | NumberFormatException | ArrayIndexOutOfBoundsException e) {
            return 0;
        }
        return 0;
    }

    private Optional<String> jdkParDefaut() {
        Optional<String> home = premier(enDossier(envValeur("JAVA_HOME")))
                .filter(d -> Files.exists(Path.of(d, "bin", "java.exe")));
        return home.isPresent() ? home
                : tousLesJdk().stream().findFirst().map(Path::toString);
    }

    private Optional<String> jdkRecent() {
        return tousLesJdk().stream()
                .filter(p -> versionJdk(p) >= 17)
                .max(Comparator.comparingInt(Detecteur::versionJdk))
                .map(Path::toString);
    }

    private List<Path> tousLesJdk() {
        List<Path> jdks = new ArrayList<>();
        for (String parent : new String[] {"Java", "Eclipse Adoptium", "Microsoft", "Amazon Corretto"}) {
            for (Path racine : env("ProgramFiles", parent)) {
                for (Path p : lister(racine, "*jdk*")) {
                    if (Files.exists(p.resolve("bin/javac.exe"))) {
                        jdks.add(p);
                    }
                }
            }
        }
        return jdks;
    }

    // --- Recherche de fichiers ---

    @SafeVarargs
    private static Optional<String> premier(List<Path>... listes) {
        for (List<Path> liste : listes) {
            for (Path p : liste) {
                if (Files.exists(p)) {
                    return Optional.of(p.toAbsolutePath().normalize().toString());
                }
            }
        }
        return Optional.empty();
    }

    private static List<Path> enDossier(List<Path> chemins) {
        return chemins.stream().filter(Files::isDirectory).toList();
    }

    private static List<Path> dansPath(String nom) {
        List<Path> trouves = new ArrayList<>();
        String path = System.getenv("PATH");
        if (path == null) {
            return trouves;
        }
        for (String dossier : path.split(File.pathSeparator)) {
            // WindowsApps contient des raccourcis vers le Microsoft Store (faux python.exe).
            if (dossier.isBlank() || (nom.equals("python.exe") && dossier.contains("WindowsApps"))) {
                continue;
            }
            try {
                Path candidat = Path.of(dossier.replace("\"", ""), nom);
                if (Files.isRegularFile(candidat)) {
                    trouves.add(candidat);
                }
            } catch (java.nio.file.InvalidPathException e) {
                // entrée du PATH mal formée : on passe à la suivante
            }
        }
        return trouves;
    }

    private static List<Path> disques(String... relatifs) {
        List<Path> chemins = new ArrayList<>();
        for (String relatif : relatifs) {
            for (File disque : File.listRoots()) {
                chemins.add(disque.toPath().resolve(relatif));
            }
        }
        return chemins;
    }

    private static List<Path> env(String variable, String relatif) {
        String base = System.getenv(variable);
        return base == null || base.isBlank() ? List.of() : List.of(Path.of(base).resolve(relatif));
    }

    private static List<Path> envValeur(String variable) {
        return env(variable, "");
    }

    /** Sous-dossiers des parents qui correspondent au motif, les noms les plus récents d'abord. */
    @SafeVarargs
    private static List<Path> sousDossiers(String motif, String fichier, List<Path>... parents) {
        List<Path> trouves = new ArrayList<>();
        for (List<Path> liste : parents) {
            for (Path parent : liste) {
                for (Path p : lister(parent, motif)) {
                    trouves.add(fichier.isEmpty() ? p : p.resolve(fichier));
                }
            }
        }
        return trouves;
    }

    private static List<Path> lister(Path parent, String motif) {
        List<Path> trouves = new ArrayList<>();
        if (!Files.isDirectory(parent)) {
            return trouves;
        }
        try (DirectoryStream<Path> flux = Files.newDirectoryStream(parent, motif)) {
            flux.forEach(p -> {
                if (Files.isDirectory(p)) {
                    trouves.add(p);
                }
            });
        } catch (IOException e) {
            return trouves;
        }
        trouves.sort(Comparator.comparing(Path::toString).reversed());
        return trouves;
    }
}
