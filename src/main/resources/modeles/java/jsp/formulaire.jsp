<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ include file="entete.jspf" %>
<h1>${empty id ? 'Ajouter' : 'Modifier'} : ${route}</h1>
<form method="post" action="${pageContext.request.contextPath}/${route}${empty id ? '' : '/'}${id}">
    <input type="hidden" name="jeton" value="${jeton}">
    <c:forEach var="c" items="${champs}">
        <label>${c.nom}</label>
        <c:choose>
            <c:when test="${c.type == 'booleen'}">
                <input type="checkbox" name="${c.nom}" value="1" ${valeurs[c.nom] == '1' ? 'checked' : ''}>
            </c:when>
            <c:when test="${c.type == 'long'}">
                <textarea name="${c.nom}" rows="5" ${c.obligatoire ? 'required' : ''}><c:out value="${valeurs[c.nom]}"/></textarea>
            </c:when>
            <c:when test="${c.type == 'choix'}">
                <select name="${c.nom}" ${c.obligatoire ? 'required' : ''}>
                    <option value="">— choisir —</option>
                    <c:forEach var="o" items="${choix[c.nom]}">
                        <option value="${o.key}" ${valeurs[c.nom] == o.key ? 'selected' : ''}><c:out value="${o.value}"/></option>
                    </c:forEach>
                </select>
            </c:when>
            <c:otherwise>
                <input type="${c.type == 'date' ? 'date' : c.type == 'dateheure' ? 'datetime-local' : 'text'}" name="${c.nom}"
                       value="<c:out value='${valeurs[c.nom]}'/>" ${c.obligatoire ? 'required' : ''}>
            </c:otherwise>
        </c:choose>
    </c:forEach>
    <c:forEach var="lien" items="${liens}">
        <fieldset>
            <legend>${lien.cible}</legend>
            <c:forEach var="o" items="${choix[lien.nom]}">
                <label><input type="checkbox" name="${lien.nom}" value="${o.key}" ${coches[lien.nom].contains(o.key) ? 'checked' : ''}>
                    <c:out value="${o.value}"/></label>
            </c:forEach>
        </fieldset>
    </c:forEach>
    <p><button>Enregistrer</button> <a href="${pageContext.request.contextPath}/${route}">Annuler</a></p>
</form>
</main></body></html>
