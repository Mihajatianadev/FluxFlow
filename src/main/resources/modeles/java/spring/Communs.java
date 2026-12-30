package app.web;

import jakarta.servlet.http.HttpSession;
import java.util.List;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/** Données présentes sur toutes les pages. */
@ControllerAdvice
public class Communs {
    @ModelAttribute
    public void ajouter(Model model, HttpSession session) {
        model.addAttribute("tables", List.copyOf(Menu.TABLES));
        model.addAttribute("utilisateur", session.getAttribute("utilisateur"));
        model.addAttribute("jeton", session.getAttribute("jeton"));
    }
}
