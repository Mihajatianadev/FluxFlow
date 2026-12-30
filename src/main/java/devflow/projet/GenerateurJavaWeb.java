package devflow.projet;

import static devflow.projet.Fichiers.classe;
import static devflow.projet.Fichiers.copier;
import static devflow.projet.Fichiers.ecrire;
import static devflow.projet.Fichiers.ressource;

import devflow.base.Moteur;
import devflow.base.Schema;
import devflow.base.Schema.Relation;
import devflow.base.Schema.Table;
import devflow.base.Schema.TypeRelation;
import devflow.projet.Options.Affichage;
import devflow.projet.Options.Technologie;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.jar.JarFile;

/** Projet Maven : Servlet sur le Tomcat des Réglages, ou Spring Boot ; vues JSP ou Thymeleaf. */
final class GenerateurJavaWeb {
    private static final String SOURCES = "src/main/java/app/";
    private static final String[] NOYAU = {"Db", "Champ", "Lien", "Table", "Crud", "Securite"};
    private static final String[] VUES = {"accueil", "liste", "formulaire", "connexion", "inscription"};

    private GenerateurJavaWeb() {
    }

    static List<String> apercu(Schema s, Options o) {
        boolean spring = o.technologie() == Technologie.SPRINGBOOT;
        boolean jsp = o.affichage() == Affichage.JSP;
        List<String> f = new ArrayList<>(List.of("pom.xml"));
        for (Table t : s.tables) {
            f.add(SOURCES + "modele/" + classe(t.nom) + ".java");
            f.add(SOURCES + "web/" + classe(t.nom) + (spring ? "Controller" : "Servlet") + ".java");
        }
        f.add(SOURCES + "noyau/Crud.java");
        if (o.connexion()) {
            f.add(SOURCES + "web/Connexion" + (spring ? "Controller" : "Servlet") + ".java");
        }
        if (o.inscription()) {
            f.add(SOURCES + "web/Inscription" + (spring ? "Controller" : "Servlet") + ".java");
        }
        String vues = jsp ? "src/main/webapp/WEB-INF/vues/" : spring ? "src/main/resources/templates/"
                : "src/main/webapp/WEB-INF/vues/";
        for (String v : VUES) {
            f.add(vues + v + (jsp ? ".jsp" : ".html"));
        }
        f.addAll(List.of("src/main/resources/db.properties", "database/schema.sql", "database/installer.php",
                "devflow.json", "lancer.bat", "arreter.bat"));
        return f;
    }

    /** Tomcat 10 et plus utilise « jakarta » au lieu de « javax ». */
    static boolean jakarta(String tomcat) throws IOException {
        Path api = Path.of(tomcat, "lib", "servlet-api.jar");
        if (!Files.isRegularFile(api)) {
            throw new IOException("Tomcat : lib\\servlet-api.jar introuvable (voir les Réglages).");
        }
        try (JarFile jar = new JarFile(api.toFile())) {
            return jar.getEntry("jakarta/servlet/Servlet.class") != null;
        }
    }

    static void generer(Path projet, Schema s, Options o) throws IOException {
        boolean spring = o.technologie() == Technologie.SPRINGBOOT;
        boolean jsp = o.affichage() == Affichage.JSP;
        boolean jakarta = spring || jakarta(o.tomcat());

        for (String n : NOYAU) {
            copier(projet, "java/noyau/" + n + ".java", SOURCES + "noyau/" + n + ".java");
        }
        for (Table t : s.tables) {
            ecrire(projet, SOURCES + "modele/" + classe(t.nom) + ".java",
                    "package app.modele;\n\n" + GenerateurJava.code(s, t));
            ecrire(projet, SOURCES + "web/" + classe(t.nom) + (spring ? "Controller" : "Servlet") + ".java",
                    adresse(s, t, spring, jakarta));
        }
        ecrire(projet, SOURCES + "web/Menu.java", menu(s, o));

        List<String> classes = new ArrayList<>(spring
                ? List.of("Securisation", "Communs", "CrudController", "AccueilController")
                : List.of("Filtre", "CrudServlet", "AccueilServlet"));
        if (o.connexion()) {
            classes.add(spring ? "ConnexionController" : "ConnexionServlet");
        }
        if (o.inscription()) {
            classes.add(spring ? "InscriptionController" : "InscriptionServlet");
        }
        String dossier = spring ? "java/spring/" : "java/servlet/";
        for (String n : classes) {
            ecrire(projet, SOURCES + "web/" + n + ".java", paquets(ressource(dossier + n + ".java"), jakarta));
        }
        if (spring) {
            copier(projet, "java/spring/Application.java", SOURCES + "Application.java");
            ecrire(projet, "src/main/resources/application.properties",
                    "server.address=127.0.0.1\nserver.servlet.session.cookie.same-site=lax\n"
                    + (jsp ? "spring.mvc.view.prefix=/WEB-INF/vues/\nspring.mvc.view.suffix=.jsp\n" : ""));
        } else {
            ecrire(projet, SOURCES + "web/Web.java",
                    paquets(ressource("java/servlet/Web.java"), jakarta).replace("        /*AFFICHAGE*/\n",
                            affichageServlet(jsp, jakarta)));
            copier(projet, "java/servlet/server.xml", "devflow/server.xml.modele");
        }
        vues(projet, spring, jsp, jakarta);
        ecrire(projet, "src/main/resources/db.properties", connexion(projet, s, o));
        ecrire(projet, "pom.xml", pom(projet.getFileName().toString(), o, spring, jsp, jakarta));
        ecrire(projet, ".gitignore", "/target/\n/src/main/resources/db.properties\n/data/\n/devflow/tomcat/\n");
    }

    private static String paquets(String code, boolean jakarta) {
        return jakarta ? code.replace("javax.servlet", "jakarta.servlet") : code;
    }

    private static String adresse(Schema s, Table t, boolean spring, boolean jakarta) {
        StringBuilder table = new StringBuilder("new Table(\"" + t.nom + "\")");
        for (var c : t.colonnes) {
            String type = switch (c.type) {
                case TEXTE -> "texte";
                case TEXTE_LONG -> "long";
                case ENTIER -> "entier";
                case DECIMAL -> "decimal";
                case BOOLEEN -> "booleen";
                case DATE -> "date";
                case DATE_HEURE -> "dateheure";
            };
            String taille = c.type == Schema.TypeColonne.TEXTE ? (c.taille.isBlank() ? "255" : c.taille.trim()) : "0";
            table.append("\n                .champ(\"%s\", \"%s\", %s, %s, %s)"
                    .formatted(c.nom, type, c.obligatoire, c.unique, taille));
        }
        for (Relation r : s.relations) {
            if (r.type == TypeRelation.UN_A_PLUSIEURS && r.vers.equals(t.nom)) {
                table.append("\n                .choix(\"%s\", \"%s\", \"%s\", %s)"
                        .formatted(r.cle(), r.de, libelle(s, r.de), r.obligatoire));
            } else if (r.type == TypeRelation.PLUSIEURS_A_PLUSIEURS && (r.de.equals(t.nom) || r.vers.equals(t.nom))) {
                boolean premier = r.de.equals(t.nom);
                String autre = premier ? r.vers : r.de;
                table.append("\n                .lien(\"%s\", \"%s\", \"%s\", \"%s\", \"%s\")"
                        .formatted(autre, libelle(s, autre), r.pivot(), premier ? r.cleDe() : r.cleVers(),
                                premier ? r.cleVers() : r.cleDe()));
            }
        }
        String nom = classe(t.nom);
        if (spring) {
            return """
                    package app.web;

                    import app.noyau.Table;
                    import org.springframework.stereotype.Controller;
                    import org.springframework.web.bind.annotation.RequestMapping;

                    @Controller
                    @RequestMapping("/%s")
                    public class %sController extends CrudController {
                        public %sController() {
                            super(%s);
                        }
                    }
                    """.formatted(t.nom, nom, nom, table);
        }
        return paquets("""
                package app.web;

                import app.noyau.Table;
                import javax.servlet.annotation.WebServlet;

                @WebServlet("/%s/*")
                public class %sServlet extends CrudServlet {
                    public %sServlet() {
                        super(%s);
                    }
                }
                """.formatted(t.nom, nom, nom, table), jakarta);
    }

    private static String libelle(Schema s, String table) {
        return s.tables.stream().filter(t -> t.nom.equals(table)).map(Fichiers::libelle).findFirst().orElse("");
    }

    private static String menu(Schema s, Options o) {
        return """
                package app.web;

                import java.util.List;

                final class Menu {
                    static final List<String> TABLES = List.of(%s);
                    static final boolean CONNEXION = %s;
                    static final boolean INSCRIPTION = %s;

                    private Menu() {
                    }
                }
                """.formatted(String.join(", ", s.tables.stream().map(t -> "\"" + t.nom + "\"").toList()),
                o.connexion(), o.inscription());
    }

    private static String affichageServlet(boolean jsp, boolean jakarta) {
        if (jsp) {
            return "        req.getRequestDispatcher(\"/WEB-INF/vues/\" + vue + \".jsp\").forward(req, res);\n";
        }
        String api = jakarta ? "JakartaServletWebApplication" : "JavaxServletWebApplication";
        String paquet = jakarta ? "jakarta" : "javax";
        return """
                        var application = org.thymeleaf.web.servlet.%s.buildApplication(req.getServletContext());
                        var chargeur = new org.thymeleaf.templateresolver.WebApplicationTemplateResolver(application);
                        chargeur.setPrefix("/WEB-INF/vues/");
                        chargeur.setSuffix(".html");
                        chargeur.setCharacterEncoding("UTF-8");
                        var moteur = new org.thymeleaf.TemplateEngine();
                        moteur.setTemplateResolver(chargeur);
                        moteur.process(vue, new org.thymeleaf.context.WebContext(application.buildExchange(req, res),
                                req.getLocale()), res.getWriter());
                """.formatted(api).replace("javax.", paquet + ".");
    }

    private static void vues(Path projet, boolean spring, boolean jsp, boolean jakarta) throws IOException {
        String style = ressource("front/style.css") + "nav form { margin-left: auto; }\nform.ligne { display: inline; }\n";
        String dossier = jsp || !spring ? "src/main/webapp/WEB-INF/vues/" : "src/main/resources/templates/";
        String source = jsp ? "java/jsp/" : "java/thymeleaf/";
        String extension = jsp ? ".jsp" : ".html";
        String entete = jsp ? "entete.jspf" : "entete.html";
        ecrire(projet, dossier + entete, ressource(source + entete).replace("/*STYLE*/", style));
        for (String v : VUES) {
            String contenu = ressource(source + v + extension);
            if (jsp && jakarta) {
                contenu = contenu.replace("http://java.sun.com/jsp/jstl/core", "jakarta.tags.core");
            }
            ecrire(projet, dossier + v + extension, contenu);
        }
    }

    private static String connexion(Path projet, Schema s, Options o) {
        String url;
        String pilote;
        if (o.moteur() == Moteur.MARIADB) {
            url = "jdbc:mariadb://127.0.0.1:" + o.portBase() + "/" + s.base;
            pilote = "org.mariadb.jdbc.Driver";
        } else if (o.moteur() == Moteur.POSTGRESQL) {
            url = "jdbc:postgresql://127.0.0.1:" + o.portBase() + "/" + s.base;
            pilote = "org.postgresql.Driver";
        } else {
            url = "jdbc:sqlite:" + projet.resolve("data").resolve(s.base + ".db").toString().replace('\\', '/')
                    + "?foreign_keys=on";
            pilote = "org.sqlite.JDBC";
        }
        return "url=" + url + "\npilote=" + pilote + "\nutilisateur=" + propriete(o.utilisateur())
                + "\nmotdepasse=" + propriete(o.motDePasse()) + "\n";
    }

    private static String propriete(String v) {
        return v.replace("\\", "\\\\");
    }

    private static String dependance(String groupe, String artefact, String version, String portee) {
        return "        <dependency>\n            <groupId>" + groupe + "</groupId>\n            <artifactId>" + artefact
                + "</artifactId>\n" + (version.isEmpty() ? "" : "            <version>" + version + "</version>\n")
                + (portee.isEmpty() ? "" : "            <scope>" + portee + "</scope>\n") + "        </dependency>\n";
    }

    private static String pom(String nom, Options o, boolean spring, boolean jsp, boolean jakarta) {
        StringBuilder d = new StringBuilder();
        if (o.moteur() == Moteur.MARIADB) {
            d.append(dependance("org.mariadb.jdbc", "mariadb-java-client", spring ? "" : "3.5.11", ""));
        } else if (o.moteur() == Moteur.POSTGRESQL) {
            d.append(dependance("org.postgresql", "postgresql", spring ? "" : "42.7.15", ""));
        } else {
            d.append(dependance("org.xerial", "sqlite-jdbc", "3.53.4.0", ""));
        }
        d.append(dependance("org.springframework.security", "spring-security-crypto", spring ? "" : "7.1.4", ""));
        if (spring) {
            d.append(dependance("org.springframework.boot", "spring-boot-starter-webmvc", "", ""));
            if (jsp) {
                d.append(dependance("org.apache.tomcat.embed", "tomcat-embed-jasper", "", ""));
            } else {
                d.append(dependance("org.springframework.boot", "spring-boot-starter-thymeleaf", "", ""));
            }
        } else {
            d.append(jakarta ? dependance("jakarta.servlet", "jakarta.servlet-api", "6.0.0", "provided")
                    : dependance("javax.servlet", "javax.servlet-api", "4.0.1", "provided"));
            if (!jsp) {
                d.append(dependance("org.thymeleaf", "thymeleaf", "3.1.3.RELEASE", ""));
                d.append(dependance("org.slf4j", "slf4j-nop", "2.0.17", ""));
            }
        }
        if (jsp) {
            if (jakarta) {
                d.append(dependance("jakarta.servlet.jsp.jstl", "jakarta.servlet.jsp.jstl-api", "3.0.2", ""));
                d.append(dependance("org.glassfish.web", "jakarta.servlet.jsp.jstl", "3.0.1", ""));
            } else {
                d.append(dependance("javax.servlet", "jstl", "1.2", ""));
            }
        }
        String parent = spring ? """
                    <parent>
                        <groupId>org.springframework.boot</groupId>
                        <artifactId>spring-boot-starter-parent</artifactId>
                        <version>4.1.4</version>
                        <relativePath/>
                    </parent>
                """ : "";
        // Une JSP ne fonctionne pas dans un jar Spring Boot : il faut un war.
        String emballage = !spring || jsp ? "war" : "jar";
        String plugin = spring ? """
                            <plugin>
                                <groupId>org.springframework.boot</groupId>
                                <artifactId>spring-boot-maven-plugin</artifactId>
                            </plugin>
                """ : """
                            <plugin>
                                <groupId>org.apache.maven.plugins</groupId>
                                <artifactId>maven-war-plugin</artifactId>
                                <version>3.4.0</version>
                                <configuration><failOnMissingWebXml>false</failOnMissingWebXml></configuration>
                            </plugin>
                """;
        return """
                <?xml version="1.0" encoding="UTF-8"?>
                <project xmlns="http://maven.apache.org/POM/4.0.0">
                    <modelVersion>4.0.0</modelVersion>
                %s    <groupId>app</groupId>
                    <artifactId>%s</artifactId>
                    <version>1.0</version>
                    <packaging>%s</packaging>

                    <properties>
                        <java.version>17</java.version>
                        <maven.compiler.release>17</maven.compiler.release>
                        <project.build.sourceEncoding>UTF-8</project.build.sourceEncoding>
                    </properties>

                    <dependencies>
                %s    </dependencies>

                    <build>
                        <finalName>app</finalName>
                        <plugins>
                %s        </plugins>
                    </build>
                </project>
                """.formatted(parent, nom, emballage, d, plugin);
    }
}
