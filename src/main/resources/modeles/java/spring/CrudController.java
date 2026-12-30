package app.web;

import app.noyau.Crud;
import app.noyau.Table;
import jakarta.servlet.http.HttpServletRequest;
import java.sql.SQLException;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

public abstract class CrudController {
    private final Crud crud;
    private final String route;

    protected CrudController(Table table) {
        this.crud = new Crud(table);
        this.route = table.nom;
    }

    @GetMapping
    public String liste(@RequestParam(defaultValue = "1") int page, Model model) throws SQLException {
        model.addAllAttributes(crud.liste(page));
        return "liste";
    }

    @GetMapping("/nouveau")
    public String nouveau(Model model) throws SQLException {
        return formulaire(crud.formulaire(null), model);
    }

    @GetMapping("/{id:\\d{1,18}}/modifier")
    public String modifier(@PathVariable String id, Model model) throws SQLException {
        return formulaire(crud.formulaire(id), model);
    }

    @PostMapping
    public String ajouter(HttpServletRequest req, Model model, RedirectAttributes flash) throws SQLException {
        return enregistrer(null, req, model, flash);
    }

    @PostMapping("/{id:\\d{1,18}}")
    public String changer(@PathVariable String id, HttpServletRequest req, Model model, RedirectAttributes flash)
            throws SQLException {
        return enregistrer(id, req, model, flash);
    }

    @PostMapping("/{id:\\d{1,18}}/supprimer")
    public String supprimer(@PathVariable String id, RedirectAttributes flash) throws SQLException {
        if (crud.supprimer(id)) {
            flash.addFlashAttribute("message", "Supprimé.");
        } else {
            flash.addFlashAttribute("erreur", "Suppression impossible : cette ligne est encore utilisée ailleurs.");
        }
        return "redirect:/" + route;
    }

    private String enregistrer(String id, HttpServletRequest req, Model model, RedirectAttributes flash)
            throws SQLException {
        Map<String, Object> erreurs = crud.enregistrer(id, req::getParameter, req::getParameterValues);
        if (erreurs != null) {
            return formulaire(erreurs, model);
        }
        flash.addFlashAttribute("message", "Enregistré.");
        return "redirect:/" + route;
    }

    private String formulaire(Map<String, Object> donnees, Model model) {
        if (donnees == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        model.addAllAttributes(donnees);
        return "formulaire";
    }
}
