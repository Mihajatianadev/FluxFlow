package devflow.web;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Le strict nécessaire pour échanger avec l'interface : Map, List, String, Number, Boolean, null. */
final class Json {
    private final String s;
    private int i;

    private Json(String s) {
        this.s = s;
    }

    /** @throws IllegalArgumentException si le texte n'est pas du JSON. */
    static Object lire(String texte) {
        try {
            Json j = new Json(texte);
            Object v = j.valeur(0);
            j.blancs();
            if (j.i != texte.length()) {
                throw new IllegalArgumentException("JSON invalide");
            }
            return v;
        } catch (IndexOutOfBoundsException | NumberFormatException e) {
            throw new IllegalArgumentException("JSON invalide", e);
        }
    }

    private void blancs() {
        while (i < s.length() && Character.isWhitespace(s.charAt(i))) {
            i++;
        }
    }

    private Object valeur(int niveau) {
        if (niveau > 20) {
            throw new IllegalArgumentException("JSON trop profond");
        }
        blancs();
        char c = s.charAt(i);
        if (c == '"') {
            return chaine();
        }
        if (c == '{' || c == '[') {
            i++;
            boolean objet = c == '{';
            char fin = objet ? '}' : ']';
            Map<String, Object> map = new LinkedHashMap<>();
            List<Object> liste = new ArrayList<>();
            blancs();
            while (s.charAt(i) != fin) {
                if (objet) {
                    blancs();
                    String cle = chaine();
                    blancs();
                    attendre(':');
                    map.put(cle, valeur(niveau + 1));
                } else {
                    liste.add(valeur(niveau + 1));
                }
                blancs();
                if (s.charAt(i) != fin) {
                    attendre(',');
                    blancs();
                }
            }
            i++;
            return objet ? map : liste;
        }
        for (var mot : new String[] {"true", "false", "null"}) {
            if (s.startsWith(mot, i)) {
                i += mot.length();
                return mot.equals("null") ? null : Boolean.valueOf(mot);
            }
        }
        int debut = i;
        while (i < s.length() && "+-.eE0123456789".indexOf(s.charAt(i)) >= 0) {
            i++;
        }
        return Double.valueOf(s.substring(debut, i));
    }

    private void attendre(char c) {
        if (s.charAt(i++) != c) {
            throw new IllegalArgumentException("JSON invalide");
        }
    }

    private String chaine() {
        attendre('"');
        StringBuilder t = new StringBuilder();
        for (char c = s.charAt(i++); c != '"'; c = s.charAt(i++)) {
            if (c != '\\') {
                t.append(c);
                continue;
            }
            char e = s.charAt(i++);
            switch (e) {
                case 'n' -> t.append('\n');
                case 't' -> t.append('\t');
                case 'r' -> t.append('\r');
                case 'b' -> t.append('\b');
                case 'f' -> t.append('\f');
                case 'u' -> {
                    t.append((char) Integer.parseInt(s.substring(i, i + 4), 16));
                    i += 4;
                }
                default -> t.append(e);
            }
        }
        return t.toString();
    }

    static String ecrire(Object v) {
        StringBuilder t = new StringBuilder();
        ecrire(v, t);
        return t.toString();
    }

    private static void ecrire(Object v, StringBuilder t) {
        if (v == null || v instanceof Number || v instanceof Boolean) {
            t.append(v);
        } else if (v instanceof Map<?, ?> map) {
            t.append('{');
            String sep = "";
            for (var e : map.entrySet()) {
                t.append(sep);
                ecrire(String.valueOf(e.getKey()), t);
                t.append(':');
                ecrire(e.getValue(), t);
                sep = ",";
            }
            t.append('}');
        } else if (v instanceof Iterable<?> liste) {
            t.append('[');
            String sep = "";
            for (Object o : liste) {
                t.append(sep);
                ecrire(o, t);
                sep = ",";
            }
            t.append(']');
        } else {
            t.append('"');
            for (char c : v.toString().toCharArray()) {
                if (c == '"' || c == '\\') {
                    t.append('\\').append(c);
                } else if (c < 32) {
                    t.append(String.format("\\u%04x", (int) c));
                } else {
                    t.append(c);
                }
            }
            t.append('"');
        }
    }
}
