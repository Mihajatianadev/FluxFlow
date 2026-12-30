package devflow;

/**
 * Un réglage de type chemin. Pour un dossier, {@code temoin} est le fichier
 * qui doit s'y trouver pour que le dossier soit accepté.
 */
public enum Outil {
    PROJETS("Général", "Dossier des projets", true, ""),
    VSCODE("Général", "VS Code (code.cmd)", false, ""),
    GIT("Général", "Git", false, ""),

    PHP("PHP", "PHP (php.exe)", false, ""),
    COMPOSER("PHP", "Composer (composer.bat)", false, ""),

    JDK_DEFAUT("Java", "JDK par défaut", true, "bin/java.exe"),
    JDK_RECENT("Java", "JDK 17 ou plus (Spring Boot)", true, "bin/java.exe"),
    MAVEN("Java", "Maven (mvn.cmd)", false, ""),
    TOMCAT("Java", "Dossier Tomcat", true, "lib/catalina.jar"),
    WILDFLY("Java", "Dossier WildFly", true, "bin/standalone.bat"),

    MARIADB("Bases de données", "MariaDB / MySQL (mysql.exe)", false, ""),
    PSQL("Bases de données", "PostgreSQL (psql.exe)", false, ""),
    SQLITE("Bases de données", "SQLite (sqlite3.exe)", false, ""),

    NODE("Autres", "Node.js (node.exe)", false, ""),
    PYTHON("Autres", "Python (py ou python)", false, "");

    public final String groupe;
    public final String libelle;
    public final boolean dossier;
    public final String temoin;

    Outil(String groupe, String libelle, boolean dossier, String temoin) {
        this.groupe = groupe;
        this.libelle = libelle;
        this.dossier = dossier;
        this.temoin = temoin;
    }
}
