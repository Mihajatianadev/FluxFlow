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

/** Fichiers ajoutés à un projet CodeIgniter 4 neuf. */
final class GenerateurCi4 {

    private GenerateurCi4() {
    }

    static List<String> apercu(Schema s, Options o) {
        List<String> f = new ArrayList<>();
        for (Table t : s.tables) {
            f.add("app/Models/" + classe(t.nom) + "Model.php");
            f.add("app/Controllers/" + classe(t.nom) + "Controller.php");
        }
        f.addAll(List.of("app/Models/CrudModel.php", "app/Controllers/CrudController.php",
                "app/Views/layout.php", "app/Views/crud/liste.php", "app/Views/crud/formulaire.php"));
        if (o.connexion()) {
            f.addAll(List.of("app/Controllers/Connexion.php", "app/Views/connexion.php", "app/Filters/FiltreAcces.php"));
        }
        if (o.inscription()) {
            f.addAll(List.of("app/Controllers/Inscription.php", "app/Views/inscription.php"));
        }
        f.addAll(List.of("app/Config/Routes.php", ".env"));
        return f;
    }

    static void generer(Path projet, Schema s, Options o) throws IOException {
        for (Table t : s.tables) {
            ecrire(projet, "app/Models/" + classe(t.nom) + "Model.php", modele(s, t));
            ecrire(projet, "app/Controllers/" + classe(t.nom) + "Controller.php", Fichiers.controleur(s, t));
        }
        copier(projet, "ci4/CrudModel.php", "app/Models/CrudModel.php");
        copier(projet, "ci4/CrudController.php", "app/Controllers/CrudController.php");
        copier(projet, "ci4/Home.php", "app/Controllers/Home.php");
        copier(projet, "ci4/Api.php", "app/Libraries/Api.php");
        copier(projet, "ci4/layout.php", "app/Views/layout.php");
        copier(projet, "ci4/accueil.php", "app/Views/accueil.php");
        copier(projet, "ci4/liste.php", "app/Views/crud/liste.php");
        copier(projet, "ci4/formulaire.php", "app/Views/crud/formulaire.php");
        ecrire(projet, "app/Config/Menu.php", config("Menu", "    public array $tables = [" + Fichiers.menu(s) + "];\n"));
        ecrire(projet, "app/Config/Acces.php", config("Acces", "    public bool $inscription = " + o.inscription() + ";\n"));
        ecrire(projet, "app/Config/Routes.php", routes(s, o));
        if (o.connexion()) {
            copier(projet, "ci4/ControleurConnexion.php", "app/Controllers/Connexion.php");
            copier(projet, "ci4/vue_connexion.php", "app/Views/connexion.php");
            copier(projet, "ci4/FiltreAcces.php", "app/Filters/FiltreAcces.php");
            Fichiers.remplacer(projet, "app/Config/Filters.php", "public array $aliases = [",
                    "public array $aliases = [\n        'acces'         => \\App\\Filters\\FiltreAcces::class,");
        }
        if (o.inscription()) {
            copier(projet, "ci4/Inscription.php", "app/Controllers/Inscription.php");
            copier(projet, "ci4/vue_inscription.php", "app/Views/inscription.php");
        }
        ecrire(projet, ".env", env(s, o));
        if (o.moteur() == Moteur.SQLITE) {
            // .env ne peut régler que des clés déjà présentes : sans celle-ci, les relations seraient ignorées.
            Fichiers.remplacer(projet, "app/Config/Database.php", "\n    public array $default = [",
                    "\n    public array $default = [\n        'foreignKeys' => true,");
        }
        // L'adresse n'est pas dans .env : lancer.ps1 doit pouvoir la changer quand le port est occupé.
        Fichiers.remplacer(projet, "app/Config/App.php", "public string $baseURL = 'http://localhost:8080/';",
                "public string $baseURL = 'http://127.0.0.1:" + o.portWeb() + "/';");
    }

    private static String modele(Schema s, Table t) {
        return """
                <?php

                namespace App\\Models;

                class %sModel extends CrudModel
                {
                    protected $table         = '%s';
                    protected $allowedFields = [%s];
                    public string $libelle   = '%s';
                }
                """.formatted(classe(t.nom), t.nom, String.join(", ", Fichiers.colonnes(s, t)), Fichiers.libelle(t));
    }

    private static String config(String classe, String corps) {
        return """
                <?php

                namespace Config;

                use CodeIgniter\\Config\\BaseConfig;

                class %s extends BaseConfig
                {
                %s}
                """.formatted(classe, corps);
    }

    private static String routes(Schema s, Options o) {
        StringBuilder r = new StringBuilder("""
                <?php

                use CodeIgniter\\Router\\RouteCollection;

                /** @var RouteCollection $routes */
                """);
        String protege = o.connexion() ? "['csrf', 'acces']" : "'csrf'";
        r.append("$routes->get('/', 'Home::index', ['filter' => ").append(protege).append("]);\n");
        if (o.connexion()) {
            r.append("""
                    $routes->get('connexion', 'Connexion::index', ['filter' => 'csrf']);
                    $routes->post('connexion', 'Connexion::valider', ['filter' => 'csrf']);
                    $routes->post('deconnexion', 'Connexion::quitter', ['filter' => 'csrf']);
                    """);
        }
        if (o.inscription()) {
            r.append("""
                    $routes->get('inscription', 'Inscription::index', ['filter' => 'csrf']);
                    $routes->post('inscription', 'Inscription::valider', ['filter' => 'csrf']);
                    """);
        }
        String[][] routes = {
            {"get", "", "index"},
            {"get", "/nouveau", "nouveau"},
            {"post", "", "enregistrer"},
            {"get", "/(:num)/modifier", "modifier/$1"},
            {"post", "/(:num)", "enregistrer/$1"},
            {"post", "/(:num)/supprimer", "supprimer/$1"},
        };
        for (Table t : s.tables) {
            r.append('\n');
            for (String[] x : routes) {
                // Chaque route porte tous ses filtres : ceux d'un groupe seraient remplacés.
                r.append("$routes->%s('%s%s', '%sController::%s', ['filter' => %s]);\n"
                        .formatted(x[0], t.nom, x[1], classe(t.nom), x[2], protege));
            }
        }
        return r.toString();
    }

    /** Le fichier .env est ignoré par Git : c'est le seul endroit où va le mot de passe. */
    private static String env(Schema s, Options o) {
        String base = "CI_ENVIRONMENT = development\n\napp.indexPage = ''\n\n";
        if (o.moteur() == Moteur.SQLITE) {
            // Un nom sans dossier est placé par CodeIgniter dans writable/.
            return base + "database.default.database = " + s.base + ".db\n"
                    + "database.default.DBDriver = SQLite3\n";
        }
        boolean maria = o.moteur() == Moteur.MARIADB;
        return base + """
                database.default.hostname = 127.0.0.1
                database.default.port = %d
                database.default.database = %s
                database.default.username = %s
                database.default.password = %s
                database.default.DBDriver = %s
                database.default.charset = %s
                """.formatted(o.portBase(), s.base, texte(o.utilisateur()), texte(o.motDePasse()),
                maria ? "MySQLi" : "Postgre", maria ? "utf8mb4" : "utf8");
    }

    private static String texte(String valeur) {
        return "\"" + valeur.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }
}
