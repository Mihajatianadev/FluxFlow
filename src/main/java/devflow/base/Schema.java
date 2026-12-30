package devflow.base;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

/** La base décrite par l'utilisateur, indépendante du moteur. */
public final class Schema {

    public enum TypeColonne {
        TEXTE("Texte"),
        TEXTE_LONG("Texte long"),
        ENTIER("Entier"),
        DECIMAL("Décimal"),
        BOOLEEN("Oui / non"),
        DATE("Date"),
        DATE_HEURE("Date et heure");

        private final String libelle;

        TypeColonne(String libelle) {
            this.libelle = libelle;
        }

        @Override
        public String toString() {
            return libelle;
        }
    }

    public enum TypeRelation {
        UN_A_PLUSIEURS("1 → plusieurs"),
        PLUSIEURS_A_PLUSIEURS("plusieurs ↔ plusieurs");

        private final String libelle;

        TypeRelation(String libelle) {
            this.libelle = libelle;
        }

        @Override
        public String toString() {
            return libelle;
        }
    }

    public static final class Colonne {
        public String nom = "";
        public TypeColonne type = TypeColonne.TEXTE;
        /** Longueur d'un texte (« 150 ») ou précision d'un décimal (« 10,2 »). Vide : valeur par défaut. */
        public String taille = "";
        public boolean obligatoire = true;
        public boolean unique;
    }

    public static final class Table {
        public String nom;
        /** La colonne « id » est ajoutée par le générateur, elle n'apparaît pas ici. */
        public final List<Colonne> colonnes = new ArrayList<>();

        public Table(String nom) {
            this.nom = nom;
        }

        @Override
        public String toString() {
            return nom;
        }
    }

    /** Un « de » a plusieurs « vers » ; ou les deux sont liés par une table de liaison. */
    public static final class Relation {
        public String de = "";
        public TypeRelation type = TypeRelation.UN_A_PLUSIEURS;
        public String vers = "";
        public boolean obligatoire = true;
        /** Noms lus dans une base existante ; vides, la convention s'applique. */
        public String colonne = "";
        public String pivot = "";
        public String colonneDe = "";
        public String colonneVers = "";

        /** Clé étrangère d'une relation « 1 → plusieurs ». */
        public String cle() {
            return colonne.isEmpty() ? de + "_id" : colonne;
        }

        public String pivot() {
            return pivot.isEmpty() ? de + "_" + vers : pivot;
        }

        public String cleDe() {
            return colonneDe.isEmpty() ? de + "_id" : colonneDe;
        }

        public String cleVers() {
            return colonneVers.isEmpty() ? vers + "_id" : colonneVers;
        }
    }

    public String base = "";
    /** Vrai si le schéma a été lu dans une base qui existe déjà. */
    public boolean existante;
    public final List<Table> tables = new ArrayList<>();
    public final List<Relation> relations = new ArrayList<>();

    public void enregistrer(Path fichier) throws IOException {
        Properties p = new Properties();
        p.setProperty("base", base);
        for (int i = 0; i < tables.size(); i++) {
            Table t = tables.get(i);
            p.setProperty("table." + i, t.nom);
            for (int j = 0; j < t.colonnes.size(); j++) {
                Colonne c = t.colonnes.get(j);
                String cle = "table." + i + ".colonne." + j + ".";
                p.setProperty(cle + "nom", c.nom);
                p.setProperty(cle + "type", c.type.name());
                p.setProperty(cle + "taille", c.taille);
                p.setProperty(cle + "obligatoire", String.valueOf(c.obligatoire));
                p.setProperty(cle + "unique", String.valueOf(c.unique));
            }
        }
        for (int i = 0; i < relations.size(); i++) {
            Relation r = relations.get(i);
            String cle = "relation." + i + ".";
            p.setProperty(cle + "de", r.de);
            p.setProperty(cle + "type", r.type.name());
            p.setProperty(cle + "vers", r.vers);
            p.setProperty(cle + "obligatoire", String.valueOf(r.obligatoire));
        }
        Files.createDirectories(fichier.toAbsolutePath().getParent());
        Path temporaire = fichier.resolveSibling(fichier.getFileName() + ".tmp");
        try (Writer out = Files.newBufferedWriter(temporaire, StandardCharsets.UTF_8)) {
            p.store(out, "Schema FluxFlow");
        }
        Files.move(temporaire, fichier, StandardCopyOption.REPLACE_EXISTING);
    }

    /** @throws IllegalArgumentException si le contenu du fichier est abîmé. */
    public static Schema charger(Path fichier) throws IOException {
        Properties p = new Properties();
        try (Reader in = Files.newBufferedReader(fichier, StandardCharsets.UTF_8)) {
            p.load(in);
        }
        Schema s = new Schema();
        s.base = p.getProperty("base", "");
        for (int i = 0; p.containsKey("table." + i); i++) {
            Table t = new Table(p.getProperty("table." + i));
            for (int j = 0; p.containsKey("table." + i + ".colonne." + j + ".nom"); j++) {
                String cle = "table." + i + ".colonne." + j + ".";
                Colonne c = new Colonne();
                c.nom = p.getProperty(cle + "nom");
                c.type = TypeColonne.valueOf(p.getProperty(cle + "type", "TEXTE"));
                c.taille = p.getProperty(cle + "taille", "");
                c.obligatoire = Boolean.parseBoolean(p.getProperty(cle + "obligatoire"));
                c.unique = Boolean.parseBoolean(p.getProperty(cle + "unique"));
                t.colonnes.add(c);
            }
            s.tables.add(t);
        }
        for (int i = 0; p.containsKey("relation." + i + ".de"); i++) {
            String cle = "relation." + i + ".";
            Relation r = new Relation();
            r.de = p.getProperty(cle + "de");
            r.type = TypeRelation.valueOf(p.getProperty(cle + "type", "UN_A_PLUSIEURS"));
            r.vers = p.getProperty(cle + "vers", "");
            r.obligatoire = Boolean.parseBoolean(p.getProperty(cle + "obligatoire"));
            s.relations.add(r);
        }
        return s;
    }
}
