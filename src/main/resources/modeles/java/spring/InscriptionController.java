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
public class InscriptionController {
    @GetMapping("/inscription")
    public String page(Model model) {
        model.addAttribute("erreurs", List.of());
        return "inscription";
    }

    @PostMapping("/inscription")
    public String inscrire(@RequestParam String identifiant, @RequestParam("mot_de_passe") String motDePasse,
            @RequestParam String confirmation, HttpServletRequest req, Model model) throws SQLException {
        List<String> erreurs = Securite.tropDEssais("inscription " + req.getRemoteAddr())
                ? List.of("Trop d'essais. Patientez une minute.")
                : Securite.inscrire(identifiant, motDePasse, confirmation);
        if (!erreurs.isEmpty()) {
            model.addAttribute("erreurs", erreurs);
            model.addAttribute("identifiant", identifiant);
            return "inscription";
        }
        req.changeSessionId();
        req.getSession().setAttribute("utilisateur", identifiant);
        return "redirect:/";
    }
}
