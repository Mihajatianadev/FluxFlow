package devflow.projet;

import static devflow.projet.Fichiers.classe;
import static devflow.projet.Fichiers.copier;
import static devflow.projet.Fichiers.ecrire;

import devflow.base.Moteur;
import devflow.base.Schema;
import devflow.base.Schema.Table;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Un projet Flight complet, à part vendor/ que Composer installe. */
final class GenerateurFlight {

    private GenerateurFlight() {
    }

    static List<String> apercu(Schema s, Options o) {
        List<String> f = new ArrayList<>(List.of("public/index.php", "app/routes.php", "app/securite.php",
                "app/config.php", "app/config.local.php", "app/Db.php", "app/menu.php"));
        for (Table t : s.tables) {
            f.add("app/Models/" + classe(t.nom) + "Model.php");
            f.add("app/Controllers/" + classe(t.nom) + "Controller.php");
        }
        f.addAll(List.of("app/Models/CrudModel.php", "app/Controllers/CrudController.php",
                "app/views/layout.php", "app/views/crud/liste.php", "app/views/crud/formulaire.php"));
        if (o.connexion()) {
            f.addAll(List.of("app/Controllers/Connexion.php", "app/views/connexion.php"));
        }
        if (o.inscription()) {
            f.addAll(List.of("app/Controllers/Inscription.php", "app/views/inscription.php"));
        }
        f.addAll(List.of("composer.json", ".gitignore"));
        return f;
    }

    /** Écrit avant Composer : il lit composer.json dans le dossier. */
    static void preparer(Path projet) throws IOException {
        copier(projet, "flight/composer.json", "composer.json");
    }

    static void generer(Path projet, Schema s, Options o) throws IOException {
        for (Table t : s.tables) {
            ecrire(projet, "app/Models/" + classe(t.nom) + "Model.php", modele(t));
            ecrire(projet, "app/Controllers/" + classe(t.nom) + "Controller.php", Fichiers.controleur(s, t));
        }
        copier(projet, "flight/index.php", "public/index.php");
        copier(projet, "flight/securite.php", "app/securite.php");
        copier(projet, "flight/Db.php", "app/Db.php");
        copier(projet, "flight/CrudModel.php", "app/Models/CrudModel.php");
        copier(projet, "flight/CrudController.php", "app/Controllers/CrudController.php");
        copier(projet, "flight/layout.php", "app/views/layout.php");
        copier(projet, "flight/accueil.php", "app/views/accueil.php");
        copier(projet, "flight/liste.php", "app/views/crud/liste.php");
        copier(projet, "flight/formulaire.php", "app/views/crud/formulaire.php");
        if (o.connexion()) {
            copier(projet, "flight/Connexion.php", "app/Controllers/Connexion.php");
            copier(projet, "flight/vue_connexion.php", "app/views/connexion.php");
        }
        if (o.inscription()) {
            copier(projet, "flight/Inscription.php", "app/Controllers/Inscription.php");
            copier(projet, "flight/vue_inscription.php", "app/views/inscription.php");
        }
        ecrire(projet, "app/menu.php", "<?php\n\nreturn [" + Fichiers.menu(s) + "];\n");
        ecrire(projet, "app/routes.php", routes(s, o));
        ecrire(projet, "app/config.php", config(s, o));
        ecrire(projet, "app/config.local.php",
                "<?php\n\n// Ignoré par Git.\nreturn ['motdepasse' => " + texte(o.motDePasse()) + "];\n");
        ecrire(projet, ".gitignore", "/vendor/\n/app/config.local.php\n/data/\n");
    }

    private static String modele(Table t) {
        return """
                <?php

                namespace App\\Models;

                class %sModel extends CrudModel
                {
                    public string $table   = '%s';
                    public string $libelle = '%s';
                }
                """.formatted(classe(t.nom), t.nom, Fichiers.libelle(t));
    }

    private static String config(Schema s, Options o) {
        String base = o.moteur() == Moteur.SQLITE ? "data/" + s.base + ".db" : s.base;
        return """
                <?php

                return [
                    'moteur'      => '%s',
                    'base'        => '%s',
                    'port'        => %d,
                    'utilisateur' => %s,
                    'connexion'   => %s,
                    'inscription' => %s,
                ];
                """.formatted(moteur(o.moteur()), base, o.portBase(), texte(o.utilisateur()), o.connexion(),
                o.inscription());
    }

    static String moteur(Moteur m) {
        return switch (m) {
            case MARIADB -> "mariadb";
            case POSTGRESQL -> "pgsql";
            case SQLITE -> "sqlite";
        };
    }

    private static String routes(Schema s, Options o) {
        StringBuilder r = new StringBuilder("""
                <?php

                Flight::route('GET /', function () {
                    if (api()) {
                        repondre(['tables' => require __DIR__ . '/menu.php', 'utilisateur' => $_SESSION['utilisateur'] ?? null]);

                        return;
                    }
                    Flight::render('accueil', [], 'contenu');
                    Flight::render('layout', ['titre' => 'Accueil']);
                });
                """);
        List<String[]> routes = new ArrayList<>();
        if (o.connexion()) {
            routes.add(new String[] {"GET /connexion", "Connexion", "index"});
            routes.add(new String[] {"POST /connexion", "Connexion", "valider"});
            routes.add(new String[] {"POST /deconnexion", "Connexion", "quitter"});
        }
        if (o.inscription()) {
            routes.add(new String[] {"GET /inscription", "Inscription", "index"});
            routes.add(new String[] {"POST /inscription", "Inscription", "valider"});
        }
        for (Table t : s.tables) {
            String c = classe(t.nom) + "Controller";
            routes.add(new String[] {"GET /" + t.nom, c, "index"});
            routes.add(new String[] {"GET /" + t.nom + "/nouveau", c, "nouveau"});
            routes.add(new String[] {"POST /" + t.nom, c, "enregistrer"});
            routes.add(new String[] {"GET /" + t.nom + "/@id:[0-9]+/modifier", c, "modifier"});
            routes.add(new String[] {"POST /" + t.nom + "/@id:[0-9]+", c, "enregistrer"});
            routes.add(new String[] {"POST /" + t.nom + "/@id:[0-9]+/supprimer", c, "supprimer"});
        }
        for (String[] x : routes) {
            boolean id = x[0].contains("@id");
            r.append("Flight::route('%s', fn (%s) => (new App\\Controllers\\%s())->%s(%s));\n"
                    .formatted(x[0], id ? "$id" : "", x[1], x[2], id ? "$id" : ""));
        }
        return r.toString();
    }

    /** Chaîne PHP entre apostrophes. */
    private static String texte(String valeur) {
        return "'" + valeur.replace("\\", "\\\\").replace("'", "\\'") + "'";
    }
}
