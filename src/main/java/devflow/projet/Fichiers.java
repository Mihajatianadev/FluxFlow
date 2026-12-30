package devflow.projet;

import devflow.base.Schema;
import devflow.base.Schema.Colonne;
import devflow.base.Schema.Relation;
import devflow.base.Schema.Table;
import devflow.base.Schema.TypeColonne;
import devflow.base.Schema.TypeRelation;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Ce que les générateurs CodeIgniter et Flight ont en commun. */
final class Fichiers {

    private Fichiers() {
    }

    static String classe(String table) {
        StringBuilder nom = new StringBuilder();
        for (String partie : table.split("_")) {
            if (!partie.isEmpty()) {
                nom.append(Character.toUpperCase(partie.charAt(0))).append(partie.substring(1));
            }
        }
        return nom.toString();
    }

    /** Première colonne de texte : elle désigne une ligne dans les listes de choix. */
    static String libelle(Table t) {
        return t.colonnes.stream().filter(c -> c.type == TypeColonne.TEXTE).map(c -> c.nom).findFirst().orElse("");
    }

    /** Les noms de colonnes écrits par le formulaire, clés étrangères comprises. */
    static List<String> colonnes(Schema s, Table t) {
        List<String> noms = new ArrayList<>(t.colonnes.stream().map(c -> "'" + c.nom + "'").toList());
        for (Relation r : s.relations) {
            if (r.type == TypeRelation.UN_A_PLUSIEURS && r.vers.equals(t.nom)) {
                noms.add("'" + r.cle() + "'");
            }
        }
        return noms;
    }

    /** Contrôleur d'une table : la description de ses champs et de ses liens. */
    static String controleur(Schema s, Table t) {
        StringBuilder champs = new StringBuilder();
        for (Colonne c : t.colonnes) {
            String type = switch (c.type) {
                case TEXTE -> "texte";
                case TEXTE_LONG -> "long";
                case ENTIER -> "entier";
                case DECIMAL -> "decimal";
                case BOOLEEN -> "booleen";
                case DATE -> "date";
                case DATE_HEURE -> "dateheure";
            };
            String taille = c.type == TypeColonne.TEXTE
                    ? ", 'taille' => " + (c.taille.isBlank() ? "255" : c.taille.trim()) : "";
            champs.append("        '%s' => ['type' => '%s', 'obligatoire' => %s, 'unique' => %s%s],\n"
                    .formatted(c.nom, type, c.obligatoire, c.unique, taille));
        }
        StringBuilder liens = new StringBuilder();
        for (Relation r : s.relations) {
            if (r.type == TypeRelation.UN_A_PLUSIEURS && r.vers.equals(t.nom)) {
                champs.append(("        '%s' => ['type' => 'choix', 'obligatoire' => %s, 'unique' => false, "
                        + "'modele' => \\App\\Models\\%sModel::class],\n")
                        .formatted(r.cle(), r.obligatoire, classe(r.de)));
            } else if (r.type == TypeRelation.PLUSIEURS_A_PLUSIEURS
                    && (r.de.equals(t.nom) || r.vers.equals(t.nom))) {
                String autre = r.de.equals(t.nom) ? r.vers : r.de;
                liens.append(("        'liens_%s' => ['modele' => \\App\\Models\\%sModel::class, "
                        + "'pivot' => '%s', 'moi' => '%s', 'autre' => '%s'],\n")
                        .formatted(autre, classe(autre), r.pivot(), r.de.equals(t.nom) ? r.cleDe() : r.cleVers(),
                                r.de.equals(t.nom) ? r.cleVers() : r.cleDe()));
            }
        }
        return """
                <?php

                namespace App\\Controllers;

                class %sController extends CrudController
                {
                    protected string $modele = \\App\\Models\\%sModel::class;
                    protected string $route  = '%s';

                    protected array $champs = [
                %s    ];

                    protected array $liens = [
                %s    ];
                }
                """.formatted(classe(t.nom), classe(t.nom), t.nom, champs, liens);
    }

    static String menu(Schema s) {
        return String.join(", ", s.tables.stream().map(t -> "'" + t.nom + "'").toList());
    }

    static String ressource(String chemin) throws IOException {
        try (InputStream in = Fichiers.class.getResourceAsStream("/modeles/" + chemin)) {
            if (in == null) {
                throw new IOException("Modèle manquant : " + chemin);
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8).replace("\r\n", "\n");
        }
    }

    static void copier(Path projet, String modele, String destination) throws IOException {
        String contenu = ressource(modele);
        if (destination.endsWith(".bat")) {
            contenu = contenu.replace("\n", "\r\n");
        } else if (destination.endsWith(".ps1")) {
            // La marque BOM permet à Windows PowerShell de lire les accents.
            contenu = "\uFEFF" + contenu;
        }
        ecrire(projet, destination, contenu);
    }

    static void ecrire(Path projet, String relatif, String contenu) throws IOException {
        Path p = projet.resolve(relatif);
        Files.createDirectories(p.getParent());
        Files.writeString(p, contenu, StandardCharsets.UTF_8);
    }

    /** Remplace un passage d'un fichier fourni par le framework, et échoue s'il a changé. */
    static void remplacer(Path projet, String relatif, String repere, String nouveau) throws IOException {
        Path p = projet.resolve(relatif);
        String contenu = Files.readString(p, StandardCharsets.UTF_8);
        if (!contenu.contains(repere)) {
            throw new IOException(relatif + " a changé de forme : projet incomplet.");
        }
        ecrire(projet, relatif, contenu.replace(repere, nouveau));
    }
}
