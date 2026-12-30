package devflow.web;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import devflow.Reglages;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Sert l'interface et ses actions, sur ce poste seulement. Les actions lancent des programmes :
 * chacune exige le jeton remis à la fenêtre au démarrage.
 */
public final class Serveur {
    private static final Map<String, String> TYPES = Map.of("html", "text/html; charset=utf-8",
            "js", "text/javascript; charset=utf-8", "css", "text/css; charset=utf-8", "svg", "image/svg+xml",
            "ttf", "font/ttf", "png", "image/png");

    private final Api api;
    private final HttpServer http;
    private final String jeton;
    private final AtomicInteger fenetres = new AtomicInteger();
    private volatile long derniereActivite = System.currentTimeMillis();
    private volatile boolean connectee;

    public Serveur(Reglages reglages) throws IOException {
        byte[] octets = new byte[24];
        new SecureRandom().nextBytes(octets);
        jeton = HexFormat.of().formatHex(octets);
        api = new Api(reglages);
        http = HttpServer.create(new InetSocketAddress(InetAddress.getByName("127.0.0.1"), 0), 0);
        http.setExecutor(Executors.newCachedThreadPool());
        http.createContext("/", this::traiter);
        http.start();
    }

    public String adresse() {
        return "http://127.0.0.1:" + http.getAddress().getPort() + "/#" + jeton;
    }

    /** Rend la main quand la fenêtre est fermée et qu'aucune création n'est en cours. */
    public void attendreFermeture() throws InterruptedException {
        while (true) {
            Thread.sleep(1000);
            long inactif = System.currentTimeMillis() - derniereActivite;
            if (fenetres.get() == 0 && !api.enCours() && inactif > (connectee ? 6000 : 120_000)) {
                http.stop(0);
                return;
            }
        }
    }

    private void traiter(HttpExchange e) throws IOException {
        try (e) {
            // Refuse les noms de domaine qui pointeraient vers ce poste.
            String hote = e.getRequestHeaders().getFirst("Host");
            if (!("127.0.0.1:" + http.getAddress().getPort()).equals(hote)) {
                e.sendResponseHeaders(403, -1);
                return;
            }
            String chemin = e.getRequestURI().getPath();
            if (!chemin.startsWith("/api/")) {
                fichier(e, chemin.equals("/") ? "/index.html" : chemin);
                return;
            }
            String recu = e.getRequestHeaders().getFirst("X-Jeton");
            if (!e.getRequestMethod().equals("POST") || recu == null
                    || !MessageDigest.isEqual(recu.getBytes(), jeton.getBytes())) {
                e.sendResponseHeaders(403, -1);
                return;
            }
            derniereActivite = System.currentTimeMillis();
            if (chemin.equals("/api/vie")) {
                suivre(e);
            } else {
                action(e, chemin.substring(5));
            }
        }
    }

    /** Reste ouvert tant que la fenêtre existe : sa rupture signale la fermeture. */
    private void suivre(HttpExchange e) throws IOException {
        fenetres.incrementAndGet();
        connectee = true;
        try {
            e.sendResponseHeaders(200, 0);
            OutputStream out = e.getResponseBody();
            while (true) {
                out.write('.');
                out.flush();
                Thread.sleep(1000);
            }
        } catch (IOException fermee) {
            // la fenêtre n'est plus là
        } catch (InterruptedException i) {
            Thread.currentThread().interrupt();
        } finally {
            derniereActivite = System.currentTimeMillis();
            fenetres.decrementAndGet();
        }
    }

    private void action(HttpExchange e, String nom) throws IOException {
        int code = 200;
        Object reponse;
        try (InputStream in = e.getRequestBody()) {
            String corps = new String(in.readNBytes(1_000_000), StandardCharsets.UTF_8);
            Object donnees = corps.isEmpty() ? Map.of() : Json.lire(corps);
            reponse = api.appeler(nom, donnees instanceof Map<?, ?> m ? m : Map.of());
        } catch (Exception | Error x) {
            code = 400;
            reponse = Map.of("erreur", x.getMessage() == null ? x.toString() : x.getMessage());
        }
        envoyer(e, code, "application/json; charset=utf-8", Json.ecrire(reponse).getBytes(StandardCharsets.UTF_8));
    }

    private void fichier(HttpExchange e, String chemin) throws IOException {
        InputStream in = chemin.matches("(/[A-Za-z0-9_-][A-Za-z0-9._-]*)+")
                ? Serveur.class.getResourceAsStream("/web" + chemin) : null;
        if (in == null) {
            e.sendResponseHeaders(404, -1);
            return;
        }
        try (in) {
            envoyer(e, 200, TYPES.getOrDefault(chemin.substring(chemin.lastIndexOf('.') + 1),
                    "application/octet-stream"), in.readAllBytes());
        }
    }

    private static void envoyer(HttpExchange e, int code, String type, byte[] contenu) throws IOException {
        e.getResponseHeaders().set("Content-Type", type);
        e.getResponseHeaders().set("Cache-Control", "no-store");
        e.sendResponseHeaders(code, contenu.length == 0 ? -1 : contenu.length);
        e.getResponseBody().write(contenu);
    }
}
