<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ include file="entete.jspf" %>
<h1>Connexion</h1>
<form method="post" action="${pageContext.request.contextPath}/connexion">
    <input type="hidden" name="jeton" value="${jeton}">
    <label>Identifiant</label><input name="identifiant" required autofocus>
    <label>Mot de passe</label><input type="password" name="mot_de_passe" required>
    <p><button>Se connecter</button></p>
</form>
<c:if test="${inscription}"><p><a href="${pageContext.request.contextPath}/inscription">Créer un compte</a></p></c:if>
</main></body></html>
