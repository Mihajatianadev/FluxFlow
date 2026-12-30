package app.web;

import java.io.IOException;
import java.util.Map;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/** Affiche une page avec ses données. */
final class Web {
    private Web() {
    }

    static void afficher(HttpServletRequest req, HttpServletResponse res, String vue, Map<String, ?> donnees)
            throws ServletException, IOException {
        req.setAttribute("tables", Menu.TABLES);
        req.setAttribute("utilisateur", req.getSession().getAttribute("utilisateur"));
        req.setAttribute("jeton", req.getSession().getAttribute("jeton"));
        // Un message ne s'affiche qu'une fois.
        for (String cle : new String[] {"message", "erreur"}) {
            req.setAttribute(cle, req.getSession().getAttribute(cle));
            req.getSession().removeAttribute(cle);
        }
        donnees.forEach(req::setAttribute);
        res.setContentType("text/html;charset=UTF-8");
        /*AFFICHAGE*/
    }
}
