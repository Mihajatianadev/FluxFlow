package devflow.web;

import devflow.Detecteur;
import devflow.Outil;
import devflow.Reglages;
import devflow.Verificateur;
import devflow.base.Moteur;
import devflow.base.Schema;
import devflow.base.Schema.Colonne;
import devflow.base.Schema.Relation;
import devflow.base.Schema.Table;
import devflow.base.Schema.TypeColonne;
import devflow.base.Schema.TypeRelation;
import devflow.base.ServeurMariaDb;
import devflow.base.SqlMariaDb;
import devflow.projet.CreationProjet;
import devflow.projet.ExplorateurBase;
import devflow.projet.Options;
import devflow.projet.Options.Affichage;
import devflow.projet.Options.Technologie;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Les actions de l'interface. Les messages des exceptions sont affichés tels quels. */
final class Api {
    private static final String[] PORTS = {Reglages.PORT_WEB, Reglages.PORT_MARIADB, Reglages.PORT_POSTGRESQL};

    private final Reglages reglages;
    private final Path brouillon;
    private String avertissementSchema;

    /** Dernière base existante lue ; elle reste côté Java avec ses noms de colonnes d'origine. */
    private ExplorateurBase.Lecture lecture;
    private String lectureCle = "";

    private final List<String> journal = new ArrayList<>();
    private volatile boolean enCours;
    private String erreur;
    private boolean fini;

    Api(Reglages reglages) {
        this.reglages = reglages;
        this.brouillon = reglages.fichier().resolveSibling("schema.properties");
    }

    boolean enCours() {
        return enCours;
    }

    Object appeler(String action, Map<?, ?> d) throws Exception {
        return switch (action) {
            case "etat" -> etat();
            case "reglages" -> enregistrerReglages(d);
            case "detecter" -> detecter(d);
            case "verifier" -> verifier(d);
            case "choisir" -> Map.of("chemin", texte(Dialogues.choisir(vrai(d, "dossier"), chaine(d, "depart"), "")));
            case "schema" -> enregistrerSchema(d);
            case "sql" -> Map.of("sql", SqlMariaDb.generer(schemaValide(d)));
            case "exporter" -> exporter(d);
            case "creer-base" -> creerBase(d);
            case "bases" -> Map.of("bases", explorateur(d).bases());
            case "lire" -> lire(d);
            case "apercu" -> Map.of("fichiers", CreationProjet.apercu(schemaProjet(d), apercuOptions(d)));
            case "generer" -> generer(d);
            case "journal" -> journal(d);
            default -> throw new IOException("Action inconnue.");
        };
    }

    // --- Réglages ---

    private Map<String, Object> etat() {
        List<Object> outils = new ArrayList<>();
        for (Outil o : Outil.values()) {
            outils.add(Map.of("id", o.name(), "groupe", o.groupe, "libelle", o.libelle, "dossier", o.dossier,
                    "valeur", reglages.lire(o)));
        }
        Map<String, String> ports = new LinkedHashMap<>();
        for (String p : PORTS) {
            ports.put(p, reglages.lire(p));
        }
        Schema s = chargerSchema();
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("outils", outils);
        m.put("ports", ports);
        m.put("premier", !reglages.existe());
        m.put("schema", json(s));
        m.put("avertissement", avertissementSchema != null ? avertissementSchema : reglages.avertissement());
        return m;
    }

    private Object enregistrerReglages(Map<?, ?> d) throws IOException {
        Map<?, ?> ports = objet(d, "ports");
        for (String cle : PORTS) {
            if (lirePort(chaine(ports, cle)) == 0) {
                throw new IOException("Port invalide : « " + chaine(ports, cle) + " » (1 à 65535).");
            }
        }
        chemins(d).forEach(reglages::ecrire);
        for (String cle : PORTS) {
            reglages.ecrire(cle, chaine(ports, cle));
        }
        reglages.enregistrer();
        return Map.of("message", "Enregistré dans " + reglages.fichier());
    }

    /** Complète les champs vides ou invalides ; les chemins valides saisis à la main sont gardés. */
    private Object detecter(Map<?, ?> d) {
        Map<Outil, String> actuels = chemins(d);
        Detecteur detecteur = new Detecteur();
        Verificateur verificateur = new Verificateur(actuels);
        Map<String, String> trouves = new LinkedHashMap<>();
        for (Outil o : Outil.values()) {
            if (actuels.get(o).isBlank() || !verificateur.verifier(o).ok()) {
                detecteur.detecter(o).ifPresent(v -> trouves.put(o.name(), v));
            }
        }
        return Map.of("trouves", trouves);
    }

    private Object verifier(Map<?, ?> d) {
        Verificateur verificateur = new Verificateur(chemins(d));
        Map<String, Object> outils = new LinkedHashMap<>();
        for (Outil o : Outil.values()) {
            var r = verificateur.verifier(o);
            outils.put(o.name(), Map.of("ok", r.ok(), "message", r.message()));
        }
        Map<String, Object> ports = new LinkedHashMap<>();
        for (String cle : PORTS) {
            int port = lirePort(chaine(objet(d, "ports"), cle));
            boolean occupe = port > 0 && Verificateur.portOccupe(port);
            boolean web = cle.equals(Reglages.PORT_WEB);
            ports.put(cle, Map.of("ok", port > 0 && !(web && occupe), "message",
                    port == 0 ? "Port invalide"
                            : web ? (occupe ? "Occupé : choisissez un autre port" : "Libre")
                            : (occupe ? "Un serveur répond sur ce port" : "Aucun serveur démarré")));
        }
        return Map.of("outils", outils, "ports", ports);
    }

    private Map<Outil, String> chemins(Map<?, ?> d) {
        Map<?, ?> recus = objet(d, "chemins");
        Map<Outil, String> m = new EnumMap<>(Outil.class);
        for (Outil o : Outil.values()) {
            m.put(o, chaine(recus, o.name()));
        }
        return m;
    }

    // --- Schéma ---

    private Schema chargerSchema() {
        if (!Files.exists(brouillon)) {
            return new Schema();
        }
        try {
            return Schema.charger(brouillon);
        } catch (IOException | IllegalArgumentException e) {
            // Mis de côté pour ne pas être écrasé.
            Path copie = brouillon.resolveSibling("schema.abime.properties");
            try {
                Files.move(brouillon, copie, StandardCopyOption.REPLACE_EXISTING);
                avertissementSchema = "Schéma illisible, mis de côté dans " + copie;
            } catch (IOException ignore) {
                avertissementSchema = "Schéma illisible : " + brouillon;
            }
            return new Schema();
        }
    }

    private synchronized Object enregistrerSchema(Map<?, ?> d) throws IOException {
        schema(objet(d, "schema")).enregistrer(brouillon);
        return Map.of();
    }

    private Schema schemaValide(Map<?, ?> d) throws IOException {
        Schema s = schema(objet(d, "schema"));
        List<String> erreurs = SqlMariaDb.verifier(s);
        if (!erreurs.isEmpty()) {
            throw new IOException(String.join("\n", erreurs.subList(0, Math.min(erreurs.size(), 10))));
        }
        synchronized (this) {
            s.enregistrer(brouillon);
        }
        return s;
    }

    private Object exporter(Map<?, ?> d) throws IOException {
        String sql = SqlMariaDb.generer(schemaValide(d));
        String fichier = Dialogues.choisir(false, reglages.lire(Outil.PROJETS), "schema.sql");
        if (fichier != null) {
            Files.writeString(Path.of(fichier), sql, StandardCharsets.UTF_8);
        }
        return Map.of("chemin", texte(fichier));
    }

    private Object creerBase(Map<?, ?> d) throws Exception {
        Schema s = schemaValide(d);
        String client = reglages.lire(Outil.MARIADB);
        if (client.isEmpty() || !new File(client).isFile()) {
            throw new IOException("Indiquez le chemin de mysql.exe dans les Réglages, puis enregistrez.");
        }
        int port = port(Reglages.PORT_MARIADB);
        if (!Verificateur.portOccupe(port)) {
            throw new IOException("Aucun serveur sur le port " + port + ". Démarrez MySQL (panneau XAMPP) puis recommencez.");
        }
        new ServeurMariaDb(client, port, chaine(d, "utilisateur"), brut(d, "motDePasse")).creer(s);
        return Map.of("message", "Base « " + s.base + " » créée.");
    }

    private static Schema schema(Map<?, ?> d) {
        Schema s = new Schema();
        s.base = chaine(d, "base");
        for (Object o : liste(d, "tables")) {
            Map<?, ?> m = (Map<?, ?>) o;
            Table t = new Table(chaine(m, "nom"));
            for (Object x : liste(m, "colonnes")) {
                Map<?, ?> cm = (Map<?, ?>) x;
                Colonne c = new Colonne();
                c.nom = chaine(cm, "nom");
                c.type = TypeColonne.valueOf(chaine(cm, "type"));
                c.taille = chaine(cm, "taille");
                c.obligatoire = vrai(cm, "obligatoire");
                c.unique = vrai(cm, "unique");
                t.colonnes.add(c);
            }
            s.tables.add(t);
        }
        for (Object o : liste(d, "relations")) {
            Map<?, ?> m = (Map<?, ?>) o;
            Relation r = new Relation();
            r.de = chaine(m, "de");
            r.type = TypeRelation.valueOf(chaine(m, "type"));
            r.vers = chaine(m, "vers");
            r.obligatoire = vrai(m, "obligatoire");
            s.relations.add(r);
        }
        return s;
    }

    private static Map<String, Object> json(Schema s) {
        return Map.of("base", s.base,
                "tables", s.tables.stream().map(t -> Map.of("nom", t.nom, "colonnes", t.colonnes.stream().map(c ->
                        Map.of("nom", c.nom, "type", c.type.name(), "taille", c.taille,
                                "obligatoire", c.obligatoire, "unique", c.unique)).toList())).toList(),
                "relations", s.relations.stream().map(r -> Map.of("de", r.de, "type", r.type.name(), "vers", r.vers,
                        "obligatoire", r.obligatoire)).toList());
    }

    // --- Base existante ---

    private ExplorateurBase explorateur(Map<?, ?> d) throws IOException {
        Moteur m = Moteur.valueOf(chaine(d, "moteur"));
        return new ExplorateurBase(reglages.lire(Outil.PHP), m, portBase(m), chaine(d, "utilisateur"),
                brut(d, "motDePasse"));
    }

    /** La base désignée par les choix : nom sur le serveur, ou fichier SQLite. */
    private static String baseChoisie(Map<?, ?> d) {
        return chaine(d, "moteur").equals(Moteur.SQLITE.name()) ? chaine(d, "fichierSqlite") : chaine(d, "baseExistante");
    }

    private Object lire(Map<?, ?> d) throws Exception {
        String base = baseChoisie(d);
        if (base.isEmpty()) {
            throw new IOException("Choisissez d'abord la base à utiliser.");
        }
        ExplorateurBase.Lecture l = explorateur(d).lire(base);
        if (l.schema().tables.isEmpty()) {
            throw new IOException("Aucune table utilisable dans cette base.\n" + String.join("\n", l.avertissements()));
        }
        synchronized (this) {
            lecture = l;
            lectureCle = chaine(d, "moteur") + " " + base;
        }
        return Map.of("schema", json(l.schema()), "avertissements", l.avertissements());
    }

    // --- Projet ---

    private static boolean existante(Map<?, ?> d) {
        return vrai(d, "existante") && !chaine(d, "technologie").equals(Technologie.JAVA.name());
    }

    private synchronized Schema schemaProjet(Map<?, ?> d) {
        if (existante(d)) {
            return lecture != null && lectureCle.equals(chaine(d, "moteur") + " " + baseChoisie(d))
                    ? lecture.schema() : new Schema();
        }
        Schema s = schema(objet(d, "schema"));
        if (!chaine(d, "technologie").equals(Technologie.JAVA.name()) && !chaine(d, "nouvelleBase").isEmpty()) {
            s.base = chaine(d, "nouvelleBase");
        }
        return s;
    }

    /** Seuls les choix qui changent la liste des fichiers comptent ici. */
    private static Options apercuOptions(Map<?, ?> d) {
        return new Options(Technologie.valueOf(chaine(d, "technologie")), Moteur.valueOf(chaine(d, "moteur")),
                vrai(d, "connexion"), vrai(d, "inscription"), "", "", "", 0, 0, "", "", "", "",
                Affichage.valueOf(chaine(d, "affichage")), "", "", "", "", "", "");
    }

    private Options options(Map<?, ?> d) throws IOException {
        Options a = apercuOptions(d);
        String node = reglages.lire(Outil.NODE);
        String npm = node.isEmpty() ? "" : new File(node).getParent() + File.separator + "npm.cmd";
        String jdk = reglages.lire(Outil.JDK_RECENT).isEmpty() ? reglages.lire(Outil.JDK_DEFAUT)
                : reglages.lire(Outil.JDK_RECENT);
        return new Options(a.technologie(), a.moteur(), a.connexion(), a.inscription(), reglages.lire(Outil.PHP),
                reglages.lire(Outil.MARIADB), reglages.lire(Outil.VSCODE), port(Reglages.PORT_WEB),
                portBase(a.moteur()), chaine(d, "utilisateur"), brut(d, "motDePasse"),
                a.connexion() ? chaine(d, "compte") : "", brut(d, "compteMotDePasse"), a.affichage(), node, npm, jdk,
                chaine(d, "fichierSqlite"), reglages.lire(Outil.MAVEN), reglages.lire(Outil.TOMCAT));
    }

    private synchronized Object generer(Map<?, ?> d) throws Exception {
        if (enCours) {
            throw new IOException("Un projet est déjà en cours de création.");
        }
        Schema schema = schemaProjet(d);
        if (existante(d) && schema.tables.isEmpty()) {
            lire(d);
            schema = schemaProjet(d);
        }
        Options options = options(d);
        String composer = reglages.lire(Outil.COMPOSER);
        if (chaine(d, "dossier").isEmpty()) {
            throw new IOException("Choisissez le dossier où créer le projet.");
        }
        Path projet = CreationProjet.controler(Path.of(chaine(d, "dossier")), chaine(d, "nom"), schema, options,
                composer);
        if (options.technologie() != Technologie.JAVA && options.moteur() != Moteur.SQLITE
                && !Verificateur.portOccupe(options.portBase())) {
            throw new IOException("Aucun serveur " + options.moteur().libelle + " sur le port " + options.portBase()
                    + ". Démarrez-le puis recommencez.");
        }
        journal.clear();
        journal.add("Projet : " + projet + File.separator);
        erreur = null;
        fini = false;
        enCours = true;
        Schema s = schema;
        new Thread(() -> {
            String echec = null;
            try {
                CreationProjet.creer(projet, s, options, composer, this::noter);
            } catch (Exception | Error e) {
                echec = e.getMessage() == null ? e.toString() : e.getMessage();
            }
            synchronized (this) {
                erreur = echec;
                fini = true;
                enCours = false;
            }
        }, "creation").start();
        return Map.of();
    }

    private synchronized void noter(String ligne) {
        journal.add(ligne);
    }

    private synchronized Object journal(Map<?, ?> d) {
        int depuis = d.get("depuis") instanceof Number n ? Math.max(0, n.intValue()) : 0;
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("lignes", List.copyOf(journal.subList(Math.min(depuis, journal.size()), journal.size())));
        m.put("fini", fini);
        m.put("erreur", erreur);
        return m;
    }

    // --- Lecture des valeurs reçues ---

    private int portBase(Moteur m) throws IOException {
        return switch (m) {
            case MARIADB -> port(Reglages.PORT_MARIADB);
            case POSTGRESQL -> port(Reglages.PORT_POSTGRESQL);
            case SQLITE -> 0;
        };
    }

    private int port(String cle) throws IOException {
        int port = lirePort(reglages.lire(cle));
        if (port == 0) {
            throw new IOException("Un port des Réglages est invalide.");
        }
        return port;
    }

    private static int lirePort(String texte) {
        try {
            int port = Integer.parseInt(texte.trim());
            return port >= 1 && port <= 65535 ? port : 0;
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private static String texte(String s) {
        return s == null ? "" : s;
    }

    private static String brut(Map<?, ?> d, String cle) {
        return d.get(cle) instanceof String s ? s : "";
    }

    private static String chaine(Map<?, ?> d, String cle) {
        return brut(d, cle).trim();
    }

    private static boolean vrai(Map<?, ?> d, String cle) {
        return Boolean.TRUE.equals(d.get(cle));
    }

    private static Map<?, ?> objet(Map<?, ?> d, String cle) {
        return d.get(cle) instanceof Map<?, ?> m ? m : Map.of();
    }

    private static List<?> liste(Map<?, ?> d, String cle) {
        return d.get(cle) instanceof List<?> l ? l : List.of();
    }
}
