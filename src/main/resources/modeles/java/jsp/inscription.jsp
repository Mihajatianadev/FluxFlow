<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ include file="entete.jspf" %>
<h1>Inscription</h1>
<form method="post" action="${pageContext.request.contextPath}/inscription">
    <input type="hidden" name="jeton" value="${jeton}">
    <label>Identifiant</label><input name="identifiant" value="<c:out value='${identifiant}'/>" required autofocus>
    <label>Mot de passe (6 caractères au moins)</label><input type="password" name="mot_de_passe" required>
    <label>Confirmer le mot de passe</label><input type="password" name="confirmation" required>
    <p><button>Créer mon compte</button> <a href="${pageContext.request.contextPath}/connexion">J'ai déjà un compte</a></p>
</form>
</main></body></html>
