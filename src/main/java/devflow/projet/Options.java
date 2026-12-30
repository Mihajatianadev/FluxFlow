package devflow.projet;

import devflow.base.Moteur;

/** Tout ce que l'assistant a demandé, plus les chemins des Réglages. */
public record Options(Technologie technologie, Moteur moteur, boolean connexion, boolean inscription,
        String php, String mysql, String vscode, int portWeb, int portBase,
        String utilisateur, String motDePasse, String compte, String compteMotDePasse,
        Affichage affichage, String node, String npm, String jdk, String fichierSqlite, String maven, String tomcat) {

    public enum Affichage {
        PHP("Pages PHP"),
        VUE("Vue"),
        REACT("React"),
        CONSOLE("Console (CMD)"),
        JSP("JSP"),
        THYMELEAF("Thymeleaf");

        public final String libelle;

        Affichage(String libelle) {
            this.libelle = libelle;
        }
    }

    public boolean javaWeb() {
        return technologie == Technologie.SERVLET || technologie == Technologie.SPRINGBOOT;
    }

    /** Vrai pour Vue et React : le site PHP sert alors d'API. */
    public boolean front() {
        return affichage == Affichage.VUE || affichage == Affichage.REACT;
    }

    public enum Technologie {
        CODEIGNITER("CodeIgniter 4"),
        FLIGHT("Flight"),
        JAVA("Java simple"),
        SERVLET("Servlet"),
        SPRINGBOOT("Spring Boot");

        public final String libelle;

        Technologie(String libelle) {
            this.libelle = libelle;
        }
    }
}
