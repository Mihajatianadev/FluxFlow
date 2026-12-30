package devflow.base;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

/** Exécute du SQL avec mysql.exe. Le mot de passe n'est ni enregistré ni mis sur la ligne de commande. */
public final class ServeurMariaDb {
    private final String client;
    private final int port;
    private final String utilisateur;
    private final String motDePasse;

    public ServeurMariaDb(String client, int port, String utilisateur, String motDePasse) {
        this.client = client;
        this.port = port;
        this.utilisateur = utilisateur;
        this.motDePasse = motDePasse;
    }

    /** La base porte un nom déjà pris : rien n'a été fait. */
    public static final class BaseExistante extends IOException {
        BaseExistante(String base) {
            super("La base « " + base + " » existe déjà. Rien n'a été modifié : choisissez un autre nom.");
        }
    }

    /**
     * Crée une nouvelle base. Si les tables échouent, la base créée à l'instant est
     * supprimée. Une base qui existait déjà n'est jamais touchée.
     *
     * @throws IOException avec un message lisible par l'utilisateur.
     */
    public void creer(Schema schema) throws IOException, InterruptedException {
        String base = SqlMariaDb.creationBase(schema);
        String tables = SqlMariaDb.creationTables(schema);
        try {
            executer(base);
        } catch (IOException e) {
            if (e.getMessage().contains("ERROR 1007")) {
                throw new BaseExistante(schema.base);
            }
            throw e;
        }
        try {
            executer(tables);
        } catch (IOException e) {
            try {
                executer("DROP DATABASE `" + schema.base + "`;");
            } catch (IOException nettoyage) {
                throw new IOException(e.getMessage() + "\nLa base incomplète « " + schema.base
                        + " » n'a pas pu être supprimée.");
            }
            throw new IOException(e.getMessage() + "\nLa base incomplète a été supprimée.");
        }
    }

    /** Exécute du SQL dans une base existante. */
    public void executerDans(String base, String sql) throws IOException, InterruptedException {
        executer("USE `" + base + "`;\n" + sql);
    }

    private void executer(String sql) throws IOException, InterruptedException {
        Path entree = null;
        Path sortie = null;
        try {
            entree = Files.createTempFile("devflow", ".sql");
            sortie = Files.createTempFile("devflow", ".txt");
            Files.writeString(entree, sql, StandardCharsets.UTF_8);
            List<String> commande = new ArrayList<>(List.of(client, "--protocol=TCP", "--host=127.0.0.1",
                    "--port=" + port, "--user=" + utilisateur, "--default-character-set=utf8mb4",
                    "--connect-timeout=10"));
            ProcessBuilder pb = new ProcessBuilder(commande)
                    .redirectInput(entree.toFile())
                    .redirectErrorStream(true)
                    .redirectOutput(sortie.toFile());
            if (motDePasse.isEmpty()) {
                pb.environment().remove("MYSQL_PWD");
            } else {
                pb.environment().put("MYSQL_PWD", motDePasse);
            }
            Process processus = pb.start();
            if (!processus.waitFor(60, TimeUnit.SECONDS)) {
                processus.destroyForcibly();
                throw new IOException("MariaDB n'a pas répondu après 60 s.");
            }
            if (processus.exitValue() != 0) {
                String texte = new String(Files.readAllBytes(sortie), StandardCharsets.UTF_8).trim();
                throw new IOException(texte.isEmpty() ? "mysql.exe a échoué sans message." : texte);
            }
        } finally {
            if (entree != null) {
                Files.deleteIfExists(entree);
            }
            if (sortie != null) {
                Files.deleteIfExists(sortie);
            }
        }
    }
}
