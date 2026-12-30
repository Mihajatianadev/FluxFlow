package app.web;

import app.noyau.Securite;
import jakarta.servlet.http.HttpServletRequest;
import java.sql.SQLException;
import java.util.List;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class ConnexionController {
    @GetMapping("/connexion")
    public String page(Model model) {
        return page(model, List.of());
    }

    @PostMapping("/connexion")
    public String connecter(@RequestParam String identifiant, @RequestParam("mot_de_passe") String motDePasse,
            HttpServletRequest req, Model model) throws SQLException {
        if (Securite.tropDEssais("connexion " + req.getRemoteAddr())) {
            return page(model, List.of("Trop d'essais. Patientez une minute."));
        }
        if (!Securite.connecter(identifiant, motDePasse)) {
            return page(model, List.of("Identifiant ou mot de passe incorrect."));
        }
        req.changeSessionId();
        req.getSession().setAttribute("utilisateur", identifiant);
        return "redirect:/";
    }

    @PostMapping("/deconnexion")
    public String quitter(HttpServletRequest req) {
        req.getSession().invalidate();
        return "redirect:/connexion";
    }

    private String page(Model model, List<String> erreurs) {
        model.addAttribute("erreurs", erreurs);
        model.addAttribute("inscription", Menu.INSCRIPTION);
        return "connexion";
    }
}
