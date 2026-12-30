package devflow.projet;

import static devflow.projet.Fichiers.classe;
import static devflow.projet.Fichiers.ecrire;

import devflow.base.Schema;
import devflow.base.Schema.Colonne;
import devflow.base.Schema.Relation;
import devflow.base.Schema.Table;
import devflow.base.Schema.TypeRelation;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Java simple : une classe par table avec attributs, constructeurs, getters, setters, et un Main console. */
final class GenerateurJava {

    private record Attribut(String type, String nom) {
    }

    private GenerateurJava() {
    }

    static List<String> apercu(Schema s) {
        List<String> f = new ArrayList<>(s.tables.stream().map(t -> "src/" + classe(t.nom) + ".java").toList());
        f.add("src/Main.java");
        f.add("lancer.bat");
        return f;
    }

    static void generer(Path projet, Schema s, Options o) throws IOException {
        for (Table t : s.tables) {
            ecrire(projet, "src/" + classe(t.nom) + ".java", code(s, t));
        }
        ecrire(projet, "src/Main.java", main(s));
        ecrire(projet, "lancer.bat", ("""
                @echo off
                rem Genere par FluxFlow : compile puis execute en console.
                chcp 65001 >nul
                cd /d "%%~dp0"
                set "JDK=%s"
                if not exist out mkdir out
                "%%JDK%%\\bin\\javac.exe" -encoding UTF-8 -d out src\\*.java
                if errorlevel 1 goto fin
                "%%JDK%%\\bin\\java.exe" -Dfile.encoding=UTF-8 -cp out Main
                :fin
                pause
                """.formatted(o.jdk())).replace("\n", "\r\n"));
    }

    private static List<Attribut> attributs(Schema s, Table t) {
        List<Attribut> a = new ArrayList<>(List.of(new Attribut("int", "id")));
        for (Colonne c : t.colonnes) {
            String type = switch (c.type) {
                case TEXTE, TEXTE_LONG -> "String";
                case ENTIER -> "int";
                case DECIMAL -> "BigDecimal";
                case BOOLEEN -> "boolean";
                case DATE -> "LocalDate";
                case DATE_HEURE -> "LocalDateTime";
            };
            a.add(new Attribut(type, nom(c.nom)));
        }
        for (Relation r : s.relations) {
            if (r.type == TypeRelation.UN_A_PLUSIEURS && r.vers.equals(t.nom)) {
                String cle = r.cle().endsWith("_id") ? r.cle().substring(0, r.cle().length() - 3) : r.cle();
                a.add(new Attribut(classe(r.de), nom(cle)));
            } else if (r.type == TypeRelation.PLUSIEURS_A_PLUSIEURS && (r.de.equals(t.nom) || r.vers.equals(t.nom))) {
                String autre = r.de.equals(t.nom) ? r.vers : r.de;
                a.add(new Attribut("List<" + classe(autre) + ">", nom("liste_" + autre)));
            }
        }
        return a;
    }

    /** « date_creation » devient « dateCreation » ; un mot réservé de Java reçoit un suffixe. */
    private static String nom(String colonne) {
        String n = classe(colonne);
        n = Character.toLowerCase(n.charAt(0)) + n.substring(1);
        return javax.lang.model.SourceVersion.isKeyword(n) ? n + "Valeur" : n;
    }

    static String code(Schema s, Table t) {
        String nom = classe(t.nom);
        List<Attribut> attributs = attributs(s, t);
        StringBuilder c = new StringBuilder();
        String types = String.join(" ", attributs.stream().map(Attribut::type).toList());
        if (types.contains("BigDecimal")) {
            c.append("import java.math.BigDecimal;\n");
        }
        if (types.matches(".*\\bLocalDate\\b.*")) {
            c.append("import java.time.LocalDate;\n");
        }
        if (types.contains("LocalDateTime")) {
            c.append("import java.time.LocalDateTime;\n");
        }
        if (types.contains("List<")) {
            c.append("import java.util.ArrayList;\nimport java.util.List;\n");
        }
        c.append("\npublic class ").append(nom).append(" {\n");
        for (Attribut a : attributs) {
            c.append("    private ").append(a.type()).append(' ').append(a.nom())
                    .append(a.type().startsWith("List<") ? " = new ArrayList<>()" : "").append(";\n");
        }
        c.append("\n    public ").append(nom).append("() {\n    }\n");
        c.append("\n    public ").append(nom).append('(')
                .append(String.join(", ", attributs.stream().map(a -> a.type() + " " + a.nom()).toList()))
                .append(") {\n");
        attributs.forEach(a -> c.append("        this.").append(a.nom()).append(" = ").append(a.nom()).append(";\n"));
        c.append("    }\n");
        for (Attribut a : attributs) {
            String maj = Character.toUpperCase(a.nom().charAt(0)) + a.nom().substring(1);
            c.append("\n    public ").append(a.type()).append(a.type().equals("boolean") ? " is" : " get").append(maj)
                    .append("() {\n        return ").append(a.nom()).append(";\n    }\n");
            c.append("\n    public void set").append(maj).append('(').append(a.type()).append(' ').append(a.nom())
                    .append(") {\n        this.").append(a.nom()).append(" = ").append(a.nom()).append(";\n    }\n");
        }
        // Les objets liés ne sont pas affichés : une relation dans les deux sens bouclerait sans fin.
        c.append("\n    @Override\n    public String toString() {\n        return \"").append(nom).append(" {\"");
        String separateur = "";
        for (Attribut a : attributs) {
            if (a.type().matches("int|boolean|String|BigDecimal|LocalDate|LocalDateTime")) {
                c.append("\n                + \"").append(separateur).append(a.nom()).append('=').append("\" + ").append(a.nom());
                separateur = ", ";
            }
        }
        c.append("\n                + \"}\";\n    }\n}\n");
        return c.toString();
    }

    private static String main(Schema s) {
        StringBuilder m = new StringBuilder("public class Main {\n    public static void main(String[] args) {\n");
        for (Table t : s.tables) {
            String nom = classe(t.nom);
            m.append("        ").append(nom).append(" objet").append(nom).append(" = new ").append(nom)
                    .append("();\n        System.out.println(objet").append(nom).append(");\n");
        }
        return m.append("    }\n}\n").toString();
    }
}
