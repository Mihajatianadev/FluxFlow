package app.web;

import app.noyau.Securite;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** Jeton des formulaires et pages réservées aux personnes connectées. */
@Configuration
public class Securisation implements WebMvcConfigurer, HandlerInterceptor {
    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(this).excludePathPatterns("/error", "/WEB-INF/**");
    }

    @Override
    public boolean preHandle(HttpServletRequest req, HttpServletResponse res, Object handler) throws Exception {
        HttpSession session = req.getSession();
        if (session.getAttribute("jeton") == null) {
            session.setAttribute("jeton", Securite.nouveauJeton());
        }
        // La page JSP est appelée en interne après le contrôleur : déjà vérifiée.
        if (req.getDispatcherType() != jakarta.servlet.DispatcherType.REQUEST) {
            return true;
        }
        if (req.getMethod().equals("POST")
                && !Securite.jetonValide(session.getAttribute("jeton"), req.getParameter("jeton"))) {
            res.sendError(403, "Formulaire expiré.");
            return false;
        }
        String chemin = req.getRequestURI().substring(req.getContextPath().length());
        if (Menu.CONNEXION && !chemin.equals("/connexion") && !chemin.equals("/inscription")
                && session.getAttribute("utilisateur") == null) {
            res.sendRedirect(req.getContextPath() + "/connexion");
            return false;
        }
        return true;
    }
}
