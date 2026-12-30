package app.web;

import app.noyau.Crud;
import app.noyau.Table;
import java.io.IOException;
import java.sql.SQLException;
import java.util.Map;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/** Adresses : /t, /t/nouveau, /t/{id}/modifier, /t/{id}, /t/{id}/supprimer. */
public abstract class CrudServlet extends HttpServlet {
    private final Crud crud;
    private final String route;

    protected CrudServlet(Table table) {
        this.crud = new Crud(table);
        this.route = table.nom;
    }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse res) throws ServletException, IOException {
        String chemin = req.getPathInfo() == null ? "" : req.getPathInfo();
        try {
            if (chemin.isEmpty() || chemin.equals("/")) {
                String page = req.getParameter("page");
                Web.afficher(req, res, "liste",
                        crud.liste(page != null && page.matches("\\d{1,6}") ? Integer.parseInt(page) : 1));
                return;
            }
            Map<String, Object> modele = null;
            if (chemin.equals("/nouveau")) {
                modele = crud.formulaire(null);
            } else if (chemin.matches("/\\d{1,18}/modifier")) {
                modele = crud.formulaire(chemin.split("/")[1]);
            }
            if (modele == null) {
                res.sendError(404);
            } else {
                Web.afficher(req, res, "formulaire", modele);
            }
        } catch (SQLException e) {
            throw new ServletException(e);
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse res) throws ServletException, IOException {
        String chemin = req.getPathInfo() == null ? "" : req.getPathInfo();
        try {
            if (chemin.matches("/\\d{1,18}/supprimer")) {
                if (crud.supprimer(chemin.split("/")[1])) {
                    req.getSession().setAttribute("message", "Supprimé.");
                } else {
                    req.getSession().setAttribute("erreur", "Suppression impossible : cette ligne est encore utilisée ailleurs.");
                }
            } else if (chemin.isEmpty() || chemin.matches("/\\d{1,18}")) {
                String id = chemin.isEmpty() ? null : chemin.substring(1);
                Map<String, Object> modele = crud.enregistrer(id, req::getParameter, req::getParameterValues);
                if (modele != null) {
                    Web.afficher(req, res, "formulaire", modele);
                    return;
                }
                req.getSession().setAttribute("message", "Enregistré.");
            } else {
                res.sendError(404);
                return;
            }
            res.sendRedirect(req.getContextPath() + "/" + route);
        } catch (SQLException e) {
            throw new ServletException(e);
        }
    }
}
