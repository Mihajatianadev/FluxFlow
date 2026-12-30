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

@WebServlet("/inscription")
public class InscriptionServlet extends HttpServlet {
    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse res) throws ServletException, IOException {
        Web.afficher(req, res, "inscription", Map.of("erreurs", List.of()));
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse res) throws ServletException, IOException {
        List<String> erreurs;
        String identifiant = req.getParameter("identifiant");
        try {
            erreurs = Securite.tropDEssais("inscription " + req.getRemoteAddr())
                    ? List.of("Trop d'essais. Patientez une minute.")
                    : Securite.inscrire(identifiant, req.getParameter("mot_de_passe"), req.getParameter("confirmation"));
        } catch (SQLException e) {
            throw new ServletException(e);
        }
        if (!erreurs.isEmpty()) {
            Web.afficher(req, res, "inscription",
                    Map.of("erreurs", erreurs, "identifiant", identifiant == null ? "" : identifiant));
            return;
        }
        req.changeSessionId();
        req.getSession().setAttribute("utilisateur", identifiant);
        res.sendRedirect(req.getContextPath() + "/");
    }
}
