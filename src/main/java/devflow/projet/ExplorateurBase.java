package devflow.projet;

import devflow.base.Moteur;
import devflow.base.Schema;
import devflow.base.Schema.Colonne;
import devflow.base.Schema.Relation;
import devflow.base.Schema.Table;
import devflow.base.Schema.TypeColonne;
import devflow.base.Schema.TypeRelation;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

/** Lit les bases existantes, avec PHP, sans rien y modifier. */
public final class ExplorateurBase {

    public record Lecture(Schema schema, List<String> avertissements) {
    }

    private final String php;
    private final Moteur moteur;
    private final int port;
    private final String utilisateur;
    private final String motDePasse;

    public ExplorateurBase(String php, Moteur moteur, int port, String utilisateur, String motDePasse) {
        this.php = php;
        this.moteur = moteur;
        this.port = port;
        this.utilisateur = utilisateur;
        this.motDePasse = motDePasse;
    }

    public List<String> bases() throws IOException, InterruptedException {
        List<String> noms = new ArrayList<>();
        for (String ligne : executer(null)) {
            if (ligne.startsWith("D\t")) {
                noms.add(ligne.substring(2));
            }
        }
        return noms;
    }

    /** @param base nom de la base, ou chemin du fichier pour SQLite. */
    public Lecture lire(String base) throws IOException, InterruptedException {
        Schema s = new Schema();
        s.existante = true;
        if (moteur == Moteur.SQLITE) {
            String fichier = Path.of(base).getFileName().toString();
            int point = fichier.lastIndexOf('.');
            s.base = (point > 0 ? fichier.substring(0, point) : fichier).replaceAll("[^A-Za-z0-9_-]", "_");
        } else {
            s.base = base;
        }
        List<String> avertissements = new ArrayList<>();
        for (String ligne : executer(base)) {
            String[] x = ligne.split("\t", -1);
            switch (x[0]) {
                case "T" -> s.tables.add(new Table(x[1]));
                case "C" -> {
                    Colonne c = new Colonne();
                    c.nom = x[2];
                    c.type = TypeColonne.valueOf(x[3]);
                    c.taille = x[4];
                    c.obligatoire = x[5].equals("1");
                    c.unique = x[6].equals("1");
                    table(s, x[1]).colonnes.add(c);
                }
                case "F" -> {
                    Relation r = new Relation();
                    r.de = x[3];
                    r.vers = x[1];
                    r.colonne = x[2];
                    r.obligatoire = x[4].equals("1");
                    s.relations.add(r);
                }
                case "L" -> {
                    Relation r = new Relation();
                    r.type = TypeRelation.PLUSIEURS_A_PLUSIEURS;
                    r.pivot = x[1];
                    r.de = x[2];
                    r.colonneDe = x[3];
                    r.vers = x[4];
                    r.colonneVers = x[5];
                    s.relations.add(r);
                }
                case "W" -> avertissements.add(x[1]);
                default -> {
                }
            }
        }
        return new Lecture(s, avertissements);
    }

    private static Table table(Schema s, String nom) {
        return s.tables.stream().filter(t -> t.nom.equals(nom)).findFirst().orElseThrow();
    }

    private List<String> executer(String base) throws IOException, InterruptedException {
        if (php.isEmpty() || !Files.isRegularFile(Path.of(php))) {
            throw new IOException("PHP : indiquez son chemin dans les Réglages, puis Enregistrer.");
        }
        Path script = Files.createTempFile("devflow", ".php");
        Path sortie = Files.createTempFile("devflow", ".txt");
        try {
            Files.writeString(script, Fichiers.ressource("php/explorer.php"), StandardCharsets.UTF_8);
            List<String> commande = new ArrayList<>(List.of(php, script.toString(),
                    GenerateurFlight.moteur(moteur), String.valueOf(port), utilisateur));
            if (base != null) {
                commande.add(base);
            }
            ProcessBuilder pb = new ProcessBuilder(commande).redirectErrorStream(true).redirectOutput(sortie.toFile());
            pb.environment().put("DEVFLOW_MDP", motDePasse);
            Process p = pb.start();
            if (!p.waitFor(30, TimeUnit.SECONDS)) {
                p.destroyForcibly();
                throw new IOException("La base ne répond pas.");
            }
            List<String> lignes = new String(Files.readAllBytes(sortie), StandardCharsets.UTF_8).lines().toList();
            if (p.exitValue() != 0) {
                throw new IOException(lignes.isEmpty() ? "Lecture impossible." : String.join("\n", lignes));
            }
            return lignes;
        } finally {
            Files.deleteIfExists(script);
            Files.deleteIfExists(sortie);
        }
    }
}
