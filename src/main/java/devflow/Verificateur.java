package devflow;

import java.io.File;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/** Vérifie qu'un chemin est valide et demande sa version à l'outil. */
public final class Verificateur {

    public record Resultat(boolean ok, String message) {
    }

    private final Map<Outil, String> chemins;

    /** @param chemins copie de tous les chemins saisis (un outil peut dépendre d'un autre). */
    public Verificateur(Map<Outil, String> chemins) {
        this.chemins = Map.copyOf(chemins);
    }

    public Resultat verifier(Outil outil) {
        String texte = chemin(outil);
        if (texte.isEmpty()) {
            return new Resultat(false, "Non renseigné");
        }
        Path p;
        try {
            p = Path.of(texte);
        } catch (InvalidPathException e) {
            return new Resultat(false, "Chemin mal écrit");
        }
        if (outil.dossier) {
            if (!Files.isDirectory(p)) {
                return new Resultat(false, "Dossier introuvable");
            }
            if (!outil.temoin.isEmpty() && !Files.exists(p.resolve(outil.temoin))) {
                return new Resultat(false, "Il manque " + outil.temoin.replace('/', '\\'));
            }
        } else if (!Files.isRegularFile(p)) {
            return new Resultat(false, "Fichier introuvable");
        }

        return switch (outil) {
            case PROJETS, WILDFLY -> new Resultat(true, "Trouvé");
            case JDK_DEFAUT, JDK_RECENT -> jdk(outil, p);
            case TOMCAT -> tomcat(p);
            case VSCODE -> version(List.of("cmd", "/c", "call", texte, "--version"));
            case COMPOSER -> version(List.of("cmd", "/c", "call", texte, "--version", "--no-ansi"));
            case MAVEN -> version(List.of("cmd", "/c", "call", texte, "-version"));
            default -> version(List.of(texte, "--version"));
        };
    }

    /** Vrai si un programme accepte déjà les connexions sur ce port. */
    public static boolean portOccupe(int port) {
        for (String hote : new String[] {"127.0.0.1", "::1"}) {
            try (Socket s = new Socket()) {
                s.connect(new InetSocketAddress(InetAddress.getByName(hote), port), 300);
                return true;
            } catch (IOException e) {
                // rien n'écoute à cette adresse
            }
        }
        return false;
    }

    private String chemin(Outil outil) {
        return chemins.getOrDefault(outil, "").trim();
    }

    private Resultat jdk(Outil outil, Path dossier) {
        int version = Detecteur.versionJdk(dossier);
        if (version == 0) {
            return new Resultat(true, "Trouvé, version inconnue");
        }
        if (outil == Outil.JDK_RECENT && version < 17) {
            return new Resultat(false, "Java " + version + " : il faut 17 ou plus");
        }
        return new Resultat(true, "Java " + version);
    }

    private Resultat tomcat(Path dossier) {
        String jdk = chemin(Outil.JDK_RECENT).isEmpty() ? chemin(Outil.JDK_DEFAUT) : chemin(Outil.JDK_RECENT);
        if (jdk.isEmpty()) {
            return new Resultat(true, "Trouvé (JDK requis pour la version)");
        }
        Resultat r = version(List.of(jdk + File.separator + "bin" + File.separator + "java.exe",
                "-cp", dossier.resolve("lib/catalina.jar").toString(), "org.apache.catalina.util.ServerInfo"));
        return r.ok() ? r : new Resultat(true, "Trouvé, version inconnue");
    }

    private Resultat version(List<String> commande) {
        Path sortie = null;
        try {
            sortie = Files.createTempFile("devflow", ".txt");
            ProcessBuilder pb = new ProcessBuilder(commande)
                    .redirectErrorStream(true)
                    .redirectOutput(sortie.toFile());
            preparerEnvironnement(pb.environment());
            Process processus = pb.start();
            if (!processus.waitFor(20, TimeUnit.SECONDS)) {
                processus.descendants().forEach(ProcessHandle::destroyForcibly);
                processus.destroyForcibly();
                return new Resultat(false, "Pas de réponse après 20 s");
            }
            String texte = new String(Files.readAllBytes(sortie), charset());
            if (processus.exitValue() != 0) {
                return new Resultat(false, "Échec : " + ligneUtile(texte));
            }
            return new Resultat(true, ligneUtile(texte));
        } catch (IOException e) {
            return new Resultat(false, "Lancement impossible : " + e.getMessage());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return new Resultat(false, "Interrompu");
        } finally {
            if (sortie != null) {
                sortie.toFile().delete();
            }
        }
    }

    private static Charset charset() {
        String nom = System.getProperty("native.encoding");
        return nom != null && Charset.isSupported(nom) ? Charset.forName(nom) : StandardCharsets.UTF_8;
    }

    /** Composer a besoin de PHP dans le PATH, Maven de JAVA_HOME. Seul le processus lancé est concerné. */
    private void preparerEnvironnement(Map<String, String> env) {
        String jdk = chemin(Outil.JDK_RECENT).isEmpty() ? chemin(Outil.JDK_DEFAUT) : chemin(Outil.JDK_RECENT);
        if (!jdk.isEmpty()) {
            env.put("JAVA_HOME", jdk);
        }
        String php = chemin(Outil.PHP);
        if (!php.isEmpty()) {
            File dossier = new File(php).getParentFile();
            if (dossier != null) {
                String cle = env.keySet().stream().filter("PATH"::equalsIgnoreCase).findFirst().orElse("Path");
                env.put(cle, dossier + File.pathSeparator + env.getOrDefault(cle, ""));
            }
        }
    }

    private static String ligneUtile(String texte) {
        List<String> lignes = new ArrayList<>(texte.lines().map(String::trim).filter(l -> !l.isEmpty()).toList());
        for (String l : lignes) {
            if (l.matches(".*\\d+\\.\\d+.*") && !l.startsWith("Picked up")) {
                return l;
            }
        }
        return lignes.isEmpty() ? "aucune sortie" : lignes.get(0);
    }
}
