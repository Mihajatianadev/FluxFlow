package devflow.base;

import devflow.base.Schema.Colonne;
import devflow.base.Schema.Relation;
import devflow.base.Schema.Table;
import devflow.base.Schema.TypeColonne;
import devflow.base.Schema.TypeRelation;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Vérifie un schéma et le traduit en SQL MariaDB. Les noms sont limités à
 * [a-z0-9_] par la vérification, ce qui permet de les placer dans le SQL.
 */
public final class SqlMariaDb {
    private static final Pattern NOM = Pattern.compile("[a-z][a-z0-9_]{0,29}");
    private static final Pattern DECIMAL = Pattern.compile("(\\d{1,2})\\s*[,.]\\s*(\\d{1,2})");

    private SqlMariaDb() {
    }

    /** Liste des problèmes, vide si le schéma peut être généré. */
    public static List<String> verifier(Schema s) {
        List<String> erreurs = new ArrayList<>();
        if (!s.existante) {
            nom(erreurs, "Nom de la base", s.base);
        } else if (!s.base.matches("[A-Za-z0-9_$-]{1,60}")) {
            erreurs.add("La base « " + s.base + " » a un nom non pris en charge.");
        }
        if (s.tables.isEmpty()) {
            erreurs.add("Ajoutez au moins une table.");
        }
        // Colonnes de chaque table, « id » compris : sert à repérer les doublons.
        Map<String, List<String>> colonnes = new LinkedHashMap<>();
        for (Table t : s.tables) {
            nom(erreurs, "Table", t.nom);
            if (colonnes.containsKey(t.nom)) {
                erreurs.add("La table « " + t.nom + " » existe deux fois.");
            }
            List<String> noms = new ArrayList<>(List.of("id"));
            colonnes.put(t.nom, noms);
            for (Colonne c : t.colonnes) {
                String ou = t.nom + "." + c.nom;
                nom(erreurs, "Colonne de « " + t.nom + " »", c.nom);
                if (noms.contains(c.nom)) {
                    erreurs.add(c.nom.equals("id")
                            ? ou + " : la colonne « id » est ajoutée automatiquement, retirez-la."
                            : ou + " : colonne en double.");
                }
                noms.add(c.nom);
                if (type(c) == null) {
                    erreurs.add(ou + " : taille « " + c.taille + " » invalide ("
                            + (c.type == TypeColonne.DECIMAL ? "exemple : 10,2" : "de 1 à 16000") + ").");
                }
                if (c.unique && c.type == TypeColonne.TEXTE_LONG) {
                    erreurs.add(ou + " : un texte long ne peut pas être unique.");
                }
            }
        }
        List<String> liaisons = new ArrayList<>();
        for (Relation r : s.relations) {
            String ou = "Relation " + r.de + " " + r.type + " " + r.vers;
            if (!colonnes.containsKey(r.de) || !colonnes.containsKey(r.vers)) {
                erreurs.add(ou + " : choisissez deux tables existantes.");
            } else if (r.type == TypeRelation.UN_A_PLUSIEURS) {
                String cle = r.cle();
                if (colonnes.get(r.vers).contains(cle)) {
                    erreurs.add(ou + " : la colonne « " + r.vers + "." + cle + " » existe déjà.");
                }
                colonnes.get(r.vers).add(cle);
                if (r.de.equals(r.vers) && r.obligatoire) {
                    erreurs.add(ou + " : une table liée à elle-même ne peut pas être « obligatoire ».");
                }
            } else if (r.de.equals(r.vers)) {
                erreurs.add(ou + " : choisissez deux tables différentes.");
            } else {
                String liaison = r.pivot();
                String inverse = r.vers + "_" + r.de;
                if (colonnes.containsKey(liaison) || liaisons.contains(liaison) || liaisons.contains(inverse)) {
                    erreurs.add(ou + " : liaison en double, ou une table porte déjà ce nom.");
                }
                liaisons.add(liaison);
            }
        }
        return erreurs;
    }

    /** Le SQL complet, tel qu'il est affiché et exporté. */
    public static String generer(Schema s) {
        return creationBase(s) + "\n\n" + creationTables(s);
    }

    /** Sans « IF NOT EXISTS » : la commande échoue si la base existe, rien n'est écrasé. */
    public static String creationBase(Schema s) {
        exigerValide(s);
        return "CREATE DATABASE `" + s.base + "` CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;";
    }

    public static String creationTables(Schema s) {
        return "USE `" + s.base + "`;\n" + tables(s, Moteur.MARIADB);
    }

    /** Les CREATE TABLE du schéma, dans le dialecte du moteur, chacun terminé par « ;\n ». */
    public static String tables(Schema s, Moteur m) {
        exigerValide(s);
        boolean sqlite = m == Moteur.SQLITE;
        String entier = m == Moteur.MARIADB ? "INT UNSIGNED" : "INTEGER";
        String id = switch (m) {
            case MARIADB -> "INT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY";
            case POSTGRESQL -> "SERIAL PRIMARY KEY";
            case SQLITE -> "INTEGER PRIMARY KEY AUTOINCREMENT";
        };
        StringBuilder sql = new StringBuilder();
        for (Table t : s.tables) {
            List<String> lignes = new ArrayList<>();
            lignes.add(q(m, "id") + " " + id);
            for (Colonne c : t.colonnes) {
                lignes.add(q(m, c.nom) + " " + type(c, m) + (c.obligatoire ? " NOT NULL" : " NULL")
                        + (c.unique ? " UNIQUE" : ""));
            }
            List<String> cles = new ArrayList<>();
            for (Relation r : s.relations) {
                if (r.type == TypeRelation.UN_A_PLUSIEURS && r.vers.equals(t.nom)) {
                    lignes.add(q(m, r.de + "_id") + " " + entier + (r.obligatoire ? " NOT NULL" : " NULL"));
                    cles.add("FOREIGN KEY (" + q(m, r.de + "_id") + ") REFERENCES " + q(m, r.de) + " ("
                            + q(m, "id") + ")" + (r.obligatoire ? "" : " ON DELETE SET NULL"));
                }
            }
            // SQLite ne sait pas ajouter une clé étrangère après coup, mais accepte une table pas encore créée.
            if (sqlite) {
                lignes.addAll(cles);
            }
            creer(sql, m, t.nom, lignes);
        }
        for (Relation r : s.relations) {
            if (r.type == TypeRelation.UN_A_PLUSIEURS) {
                if (!sqlite) {
                    sql.append("\nALTER TABLE ").append(q(m, r.vers)).append("\n    ADD FOREIGN KEY (")
                            .append(q(m, r.de + "_id")).append(") REFERENCES ").append(q(m, r.de)).append(" (")
                            .append(q(m, "id")).append(")").append(r.obligatoire ? "" : " ON DELETE SET NULL")
                            .append(";\n");
                }
            } else {
                String a = q(m, r.de + "_id");
                String b = q(m, r.vers + "_id");
                creer(sql, m, liaison(r), List.of(
                        a + " " + entier + " NOT NULL",
                        b + " " + entier + " NOT NULL",
                        "PRIMARY KEY (" + a + ", " + b + ")",
                        "FOREIGN KEY (" + a + ") REFERENCES " + q(m, r.de) + " (" + q(m, "id") + ") ON DELETE CASCADE",
                        "FOREIGN KEY (" + b + ") REFERENCES " + q(m, r.vers) + " (" + q(m, "id")
                                + ") ON DELETE CASCADE"));
            }
        }
        return sql.toString();
    }

    private static String q(Moteur m, String nom) {
        return m == Moteur.MARIADB ? "`" + nom + "`" : "\"" + nom + "\"";
    }

    private static void creer(StringBuilder sql, Moteur m, String table, List<String> lignes) {
        sql.append("\nCREATE TABLE ").append(q(m, table)).append(" (\n    ")
                .append(String.join(",\n    ", lignes)).append("\n)")
                .append(m == Moteur.MARIADB ? " ENGINE=InnoDB" : "").append(";\n");
    }

    private static String type(Colonne c, Moteur m) {
        String mariadb = type(c);
        if (m == Moteur.MARIADB) {
            return mariadb;
        }
        return switch (c.type) {
            case BOOLEEN -> "SMALLINT";
            case DATE_HEURE -> m == Moteur.POSTGRESQL ? "TIMESTAMP" : "DATETIME";
            case ENTIER -> "INTEGER";
            default -> mariadb;
        };
    }

    private static String liaison(Relation r) {
        return r.de + "_" + r.vers;
    }

    private static void exigerValide(Schema s) {
        List<String> erreurs = verifier(s);
        if (!erreurs.isEmpty()) {
            throw new IllegalStateException(erreurs.get(0));
        }
    }

    private static void nom(List<String> erreurs, String quoi, String nom) {
        if (!NOM.matcher(nom).matches()) {
            erreurs.add(quoi + " « " + nom + " » : minuscules sans accent, chiffres et _ seulement, "
                    + "commencer par une lettre, 30 caractères au plus.");
        }
    }

    /** Type SQL de la colonne, ou null si la taille saisie ne convient pas. */
    private static String type(Colonne c) {
        String taille = c.taille.trim();
        return switch (c.type) {
            case TEXTE -> {
                if (taille.isEmpty()) {
                    yield "VARCHAR(255)";
                }
                yield taille.matches("\\d{1,5}") && Integer.parseInt(taille) >= 1
                        && Integer.parseInt(taille) <= 16000 ? "VARCHAR(" + Integer.parseInt(taille) + ")" : null;
            }
            case DECIMAL -> {
                if (taille.isEmpty()) {
                    yield "DECIMAL(10,2)";
                }
                Matcher m = DECIMAL.matcher(taille);
                if (!m.matches()) {
                    yield null;
                }
                int precision = Integer.parseInt(m.group(1));
                int echelle = Integer.parseInt(m.group(2));
                yield precision >= 1 && precision <= 65 && echelle <= 30 && echelle <= precision
                        ? "DECIMAL(" + precision + "," + echelle + ")" : null;
            }
            case TEXTE_LONG -> "TEXT";
            case ENTIER -> "INT";
            case BOOLEEN -> "TINYINT(1)";
            case DATE -> "DATE";
            case DATE_HEURE -> "DATETIME";
        };
    }
}
