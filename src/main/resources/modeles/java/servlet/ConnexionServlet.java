package app.web;

import app.noyau.Securite;
import java.io.IOException;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

@WebServlet({"/connexion", "/deconnexion"})
public class ConnexionServlet extends HttpServlet {
    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse res) throws ServletException, IOException {
        page(req, res, List.of());
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse res) throws ServletException, IOException {
        if (req.getServletPath().equals("/deconnexion")) {
            req.getSession().invalidate();
            res.sendRedirect(req.getContextPath() + "/connexion");
            return;
        }
        if (Securite.tropDEssais("connexion " + req.getRemoteAddr())) {
            page(req, res, List.of("Trop d'essais. Patientez une minute."));
            return;
        }
        String identifiant = req.getParameter("identifiant");
        try {
            if (!Securite.connecter(identifiant, req.getParameter("mot_de_passe"))) {
                page(req, res, List.of("Identifiant ou mot de passe incorrect."));
                return;
            }
        } catch (SQLException e) {
            throw new ServletException(e);
        }
        req.changeSessionId();
        req.getSession().setAttribute("utilisateur", identifiant);
        res.sendRedirect(req.getContextPath() + "/");
    }

    private void page(HttpServletRequest req, HttpServletResponse res, List<String> erreurs)
            throws ServletException, IOException {
        Web.afficher(req, res, "connexion", Map.of("erreurs", erreurs, "inscription", Menu.INSCRIPTION));
    }
}
