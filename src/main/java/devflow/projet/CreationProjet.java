package devflow.projet;

import devflow.base.Moteur;
import devflow.base.Schema;
import devflow.base.SqlMariaDb;
import devflow.projet.Options.Technologie;
import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/** Contrôle les réponses de l'assistant puis enchaîne la création du projet. */
public final class CreationProjet {
    private static final Pattern NOM = Pattern.compile("[a-z0-9][a-z0-9_-]{0,40}");
    private static final Pattern UTILISATEUR = Pattern.compile("[A-Za-z0-9_.-]{1,32}");
    private static final Pattern COMPTE = Pattern.compile("[A-Za-z0-9_.-]{3,50}");

    private CreationProjet() {
    }

    /** Les fichiers que FluxFlow écrit, pour l'aperçu de l'arborescence. */
    public static List<String> apercu(Schema s, Options o) {
        if (o.technologie() == Technologie.JAVA) {
            return GenerateurJava.apercu(s);
        }
        if (o.javaWeb()) {
            return GenerateurJavaWeb.apercu(s, o);
        }
        List<String> f = new ArrayList<>(o.technologie() == Technologie.FLIGHT
                ? GenerateurFlight.apercu(s, o) : GenerateurCi4.apercu(s, o));
        f.addAll(List.of("database/schema.sql", "database/installer.php", "devflow.json", "devflow/lancer.ps1",
                "devflow/arreter.ps1", "lancer.bat", "lancer.local.bat", "arreter.bat"));
        if (o.front()) {
            f.addAll(List.of("frontend/package.json", "frontend/vite.config.js", "frontend/src/api.js",
                    "frontend/src/" + (o.affichage() == Options.Affichage.VUE ? "App.vue" : "App.jsx")));
        }
        return f;
    }

    /** @throws IOException avec un message lisible si la création ne doit pas commencer. */
    public static Path controler(Path parent, String nom, Schema s, Options o, String composer) throws IOException {
        List<String> erreurs = SqlMariaDb.verifier(s);
        if (s.existante && o.moteur() == Moteur.SQLITE && !Files.isRegularFile(Path.of(o.fichierSqlite()))) {
            throw new IOException("Choisissez le fichier SQLite à utiliser.");
        }
        for (var t : s.tables) {
            // « base » et « crud » heurtent des classes existantes, « errors » le dossier des pages d'erreur.
            if (List.of("base", "connexion", "crud", "deconnexion", "errors", "inscription").contains(t.nom)
                    || t.nom.startsWith("devflow_")) {
                erreurs.add("La table « " + t.nom + " » porte un nom réservé.");
            }
            if (t.colonnes.isEmpty()) {
                erreurs.add("La table « " + t.nom + " » n'a aucune colonne.");
            }
        }
        if (!erreurs.isEmpty()) {
            throw new IOException("Corrigez d'abord les tables :\n" + erreurs.get(0));
        }
        if (s.tables.stream().map(t -> Fichiers.classe(t.nom).toLowerCase()).distinct().count() != s.tables.size()) {
            throw new IOException("Deux tables ont des noms trop proches (seuls les _ diffèrent).");
        }
        boolean java = o.technologie() == Technologie.JAVA;
        if (java || o.javaWeb()) {
            // Ces noms masqueraient des classes de Java ou du projet.
            for (var t : s.tables) {
                if (List.of("accueil", "application", "array_list", "big_decimal", "boolean", "communs", "integer",
                        "list", "local_date", "local_date_time", "main", "math", "menu", "object", "override",
                        "securisation", "string", "system", "web").contains(t.nom)) {
                    throw new IOException("La table « " + t.nom + " » porte un nom réservé en Java.");
                }
            }
        }
        if (!NOM.matcher(nom).matches()) {
            throw new IOException("Nom du projet : minuscules, chiffres, - et _ seulement.");
        }
        if (!java && o.moteur() != Moteur.SQLITE && !UTILISATEUR.matcher(o.utilisateur()).matches()) {
            throw new IOException("Nom d'utilisateur de la base invalide.");
        }
        if (!java && o.inscription() && !o.connexion()) {
            throw new IOException("L'inscription a besoin de la page de connexion.");
        }
        if (!java && o.connexion() && (!o.inscription() || !o.compte().isEmpty())) {
            if (!COMPTE.matcher(o.compte()).matches()) {
                throw new IOException("Premier compte : identifiant de 3 à 50 lettres, chiffres, point, - ou _.");
            }
            if (o.compteMotDePasse().length() < 6 || o.compteMotDePasse().length() > 72) {
                throw new IOException("Premier compte : mot de passe de 6 à 72 caractères.");
            }
        }
        List<String[]> outils = new ArrayList<>();
        if (java) {
            outils.add(new String[] {"JDK", o.jdk().isEmpty() ? "" : o.jdk() + "\\bin\\javac.exe"});
        } else if (o.javaWeb()) {
            outils.add(new String[] {"PHP (il prépare la base)", o.php()});
            outils.add(new String[] {"JDK 17 ou plus", o.jdk().isEmpty() ? "" : o.jdk() + "\\bin\\javac.exe"});
            outils.add(new String[] {"Maven", o.maven()});
            if (o.technologie() == Technologie.SERVLET) {
                outils.add(new String[] {"Tomcat", o.tomcat().isEmpty() ? "" : o.tomcat() + "\\bin\\bootstrap.jar"});
            }
        } else {
            outils.add(new String[] {"PHP", o.php()});
            outils.add(new String[] {"Composer", composer});
            if (o.front()) {
                outils.add(new String[] {"Node.js", o.node()});
                outils.add(new String[] {"npm (à côté de Node.js)", o.npm()});
            }
        }
        for (String[] outil : outils) {
            if (outil[1].isEmpty() || !new File(outil[1]).isFile()) {
                throw new IOException(outil[0] + " : indiquez son chemin dans les Réglages, puis Enregistrer.");
            }
        }
        if (!Files.isDirectory(parent)) {
            throw new IOException("Dossier introuvable : " + parent);
        }
        Path projet = parent.resolve(nom);
        if (Files.exists(projet)) {
            if (!Files.isDirectory(projet)) {
                throw new IOException(projet + " existe déjà.");
            }
            try (Stream<Path> contenu = Files.list(projet)) {
                if (contenu.findAny().isPresent()) {
                    throw new IOException("Le dossier " + projet + " n'est pas vide. Rien n'a été modifié.");
                }
            }
        }
        return projet;
    }

    public static void creer(Path projet, Schema s, Options o, String composer, Consumer<String> journal)
            throws IOException, InterruptedException {
        if (o.technologie() == Technologie.JAVA) {
            Files.createDirectories(projet);
            GenerateurJava.generer(projet, s, o);
            journal.accept("\nTerminé. Ouvrez " + projet + " et double-cliquez sur lancer.bat.");
            return;
        }
        if (o.javaWeb()) {
            creerJavaWeb(projet, s, o, journal);
            return;
        }
        boolean flight = o.technologie() == Technologie.FLIGHT;
        journal.accept("Téléchargement de " + o.technologie().libelle + " avec Composer (Internet requis)…");
        if (flight) {
            GenerateurFlight.preparer(projet);
            lancer(o, journal, List.of("cmd", "/c", "call", composer, "install", "--working-dir=" + projet,
                    "--no-interaction", "--no-ansi", "--no-progress"), Map.of(), "Composer", projet);
        } else {
            lancer(o, journal, List.of("cmd", "/c", "call", composer, "create-project", "codeigniter4/appstarter",
                    projet.toString(), "--no-dev", "--no-interaction", "--no-ansi", "--no-progress"),
                    Map.of(), "Composer", projet);
        }

        journal.accept("Écriture des fichiers…");
        if (flight) {
            GenerateurFlight.generer(projet, s, o);
        } else {
            GenerateurCi4.generer(projet, s, o);
        }
        communs(projet, s, o);
        if (s.existante && o.moteur() == Moteur.SQLITE) {
            // Une copie : le fichier choisi reste tel quel.
            Path copie = projet.resolve((flight ? "data/" : "writable/") + s.base + ".db");
            Files.createDirectories(copie.getParent());
            Files.copy(Path.of(o.fichierSqlite()), copie);
        }
        if (o.front()) {
            front(projet, o, journal);
        }

        preparerBase(projet, o, journal);
        journal.accept("\nTerminé. Ouvrez " + projet + " et double-cliquez sur lancer.bat.");
    }

    private static void creerJavaWeb(Path projet, Schema s, Options o, Consumer<String> journal)
            throws IOException, InterruptedException {
        Files.createDirectories(projet);
        journal.accept("Écriture des fichiers…");
        GenerateurJavaWeb.generer(projet, s, o);
        communs(projet, s, o);
        if (s.existante && o.moteur() == Moteur.SQLITE) {
            Path copie = projet.resolve("data/" + s.base + ".db");
            Files.createDirectories(copie.getParent());
            Files.copy(Path.of(o.fichierSqlite()), copie);
        }
        preparerBase(projet, o, journal);
        journal.accept("Compilation avec Maven (Internet requis la première fois)…");
        lancer(o, journal, List.of("cmd", "/c", "call", o.maven(), "-B", "-q", "-f",
                projet.resolve("pom.xml").toString(), "package"), Map.of("JAVA_HOME", o.jdk()), "Maven", projet);
        journal.accept("\nTerminé. Ouvrez " + projet + " et double-cliquez sur lancer.bat.");
    }

    private static void preparerBase(Path projet, Options o, Consumer<String> journal)
            throws IOException, InterruptedException {
        journal.accept("Préparation de la base " + o.moteur().libelle + "…");
        try {
            lancer(o, journal, List.of(o.php(), projet.resolve("database/installer.php").toString()),
                    Map.of("DEVFLOW_MDP", o.motDePasse(), "DEVFLOW_COMPTE", o.connexion() ? o.compte() : "",
                            "DEVFLOW_COMPTE_MDP", o.compteMotDePasse()), "La préparation de la base", projet);
        } catch (IOException e) {
            journal.accept("\nLes fichiers sont écrits, mais la base n'est pas prête. Après correction, lancez : "
                    + "php database\\installer.php");
            throw e;
        }
    }

    private static void front(Path projet, Options o, Consumer<String> journal)
            throws IOException, InterruptedException {
        boolean vue = o.affichage() == Options.Affichage.VUE;
        String type = vue ? "vue" : "react";
        Fichiers.ecrire(projet, "frontend/package.json", """
                {
                  "private": true,
                  "type": "module",
                  "scripts": { "dev": "vite", "build": "vite build" },
                  "dependencies": { %s },
                  "devDependencies": { %s }
                }
                """.formatted(vue ? "\"vue\": \"^3.5.0\"" : "\"react\": \"^19.0.0\", \"react-dom\": \"^19.0.0\"",
                vue ? "\"vite\": \"^7.0.0\", \"@vitejs/plugin-vue\": \"^6.0.0\""
                        : "\"vite\": \"^7.0.0\", \"@vitejs/plugin-react\": \"^5.0.0\""));
        Fichiers.ecrire(projet, "frontend/vite.config.js", Fichiers.ressource("front/vite.config.js")
                .replace("__IMPORT__", "import " + type + " from '@vitejs/plugin-" + type + "'")
                .replace("__PLUGIN__", type + "()"));
        Fichiers.copier(projet, "front/index.html", "frontend/index.html");
        Fichiers.copier(projet, "front/api.js", "frontend/src/api.js");
        Fichiers.copier(projet, "front/style.css", "frontend/src/style.css");
        Fichiers.copier(projet, "front/" + type + "/src/main.js", "frontend/src/main.js");
        String app = vue ? "App.vue" : "App.jsx";
        Fichiers.copier(projet, "front/" + type + "/src/" + app, "frontend/src/" + app);
        journal.accept("Installation de " + o.affichage().libelle + " avec npm (Internet requis)…");
        lancer(o, journal, List.of("cmd", "/c", "call", o.npm(), "install", "--prefix", projet.resolve("frontend").toString(),
                "--no-audit", "--no-fund"), Map.of(), "npm", projet);
    }

    private static void communs(Path projet, Schema s, Options o) throws IOException {
        // Base existante : rien à créer.
        Fichiers.ecrire(projet, "database/schema.sql", s.existante ? "" : SqlMariaDb.tables(s, o.moteur()));
        Fichiers.copier(projet, "php/installer.php", "database/installer.php");
        Fichiers.copier(projet, "php/lancer.bat", "lancer.bat");
        Fichiers.copier(projet, "php/arreter.bat", "arreter.bat");
        Fichiers.copier(projet, "php/lancer.ps1", "devflow/lancer.ps1");
        Fichiers.copier(projet, "php/arreter.ps1", "devflow/arreter.ps1");
        Fichiers.copier(projet, "php/lancer.local.bat", "lancer.local.bat");
        Fichiers.ecrire(projet, "devflow.json", json(s, o));
    }

    private static String json(Schema s, Options o) {
        boolean flight = o.technologie() == Technologie.FLIGHT;
        return """
                {
                  "technologie": %s,
                  "moteur": %s,
                  "base": %s,
                  "fichierSqlite": %s,
                  "existante": %s,
                  "connexion": %s,
                  "front": %s,
                  "portFront": 5180,
                  "node": %s,
                  "php": %s,
                  "mysql": %s,
                  "vscode": %s,
                  "portWeb": %d,
                  "portBase": %d,
                  "utilisateur": %s,
                  "motDePasseRequis": %s,
                  "routeur": %s,
                  "etat": %s,
                  "journaux": %s,
                  "serveur": %s,
                  "jdk": %s,
                  "maven": %s,
                  "tomcat": %s,
                  "paquet": %s
                }
                """.formatted(texte(o.technologie().name().toLowerCase()), texte(GenerateurFlight.moteur(o.moteur())),
                texte(s.base), texte((flight || o.javaWeb() ? "data/" : "writable/") + s.base + ".db"), s.existante, o.connexion(), o.front(),
                texte(o.node()), texte(o.php()),
                texte(o.mysql()), texte(o.vscode()), o.portWeb(), o.portBase(), texte(o.utilisateur()),
                !o.motDePasse().isEmpty(),
                texte(flight ? "public/index.php" : "vendor/codeigniter4/framework/system/rewrite.php"),
                texte(flight || o.javaWeb() ? "data/devflow" : "writable/devflow"),
                texte(flight || o.javaWeb() ? "data/logs" : "writable/logs"),
                texte(o.javaWeb() ? o.technologie().name().toLowerCase() : "php"), texte(o.jdk()), texte(o.maven()),
                texte(o.tomcat()), texte(o.technologie() == Technologie.SPRINGBOOT
                        && o.affichage() == Options.Affichage.THYMELEAF ? "target/app.jar" : "target/app.war"));
    }

    private static String texte(String valeur) {
        return "\"" + valeur.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }

    private static void lancer(Options o, Consumer<String> journal, List<String> commande,
            Map<String, String> variables, String quoi, Path projet) throws IOException, InterruptedException {
        ProcessBuilder pb = new ProcessBuilder(commande).redirectErrorStream(true);
        // Composer trouve PHP (et npm trouve Node) par le PATH : on met en tête ceux des Réglages.
        var env = pb.environment();
        String cle = env.keySet().stream().filter("PATH"::equalsIgnoreCase).findFirst().orElse("Path");
        String dossiers = String.valueOf(new File(o.php()).getParent())
                + (o.node().isEmpty() ? "" : File.pathSeparator + new File(o.node()).getParent());
        env.put(cle, dossiers + File.pathSeparator + env.getOrDefault(cle, ""));
        env.putAll(variables);
        Process p = pb.start();
        p.getOutputStream().close();
        try (BufferedReader sortie = new BufferedReader(
                new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
            sortie.lines().forEach(journal);
        }
        if (p.waitFor() != 0) {
            throw new IOException(quoi + " a échoué (voir le journal). Projet : " + projet);
        }
    }
}
