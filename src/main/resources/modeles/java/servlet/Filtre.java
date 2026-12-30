package app.web;

import app.noyau.Securite;
import java.io.IOException;
import javax.servlet.Filter;
import javax.servlet.FilterChain;
import javax.servlet.FilterConfig;
import javax.servlet.ServletException;
import javax.servlet.ServletRequest;
import javax.servlet.ServletResponse;
import javax.servlet.annotation.WebFilter;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;

/** UTF-8, jeton des formulaires et pages réservées aux personnes connectées. */
@WebFilter("/*")
public class Filtre implements Filter {
    @Override
    public void init(FilterConfig config) {
    }

    @Override
    public void destroy() {
    }

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chaine)
            throws IOException, ServletException {
        HttpServletRequest req = (HttpServletRequest) request;
        HttpServletResponse res = (HttpServletResponse) response;
        req.setCharacterEncoding("UTF-8");
        HttpSession session = req.getSession();
        if (session.getAttribute("jeton") == null) {
            session.setAttribute("jeton", Securite.nouveauJeton());
        }
        if (req.getMethod().equals("POST")
                && !Securite.jetonValide(session.getAttribute("jeton"), req.getParameter("jeton"))) {
            res.sendError(403, "Formulaire expiré.");
            return;
        }
        String chemin = req.getRequestURI().substring(req.getContextPath().length());
        if (Menu.CONNEXION && !chemin.equals("/connexion") && !chemin.equals("/inscription")
                && session.getAttribute("utilisateur") == null) {
            res.sendRedirect(req.getContextPath() + "/connexion");
            return;
        }
        chaine.doFilter(request, response);
    }
}
