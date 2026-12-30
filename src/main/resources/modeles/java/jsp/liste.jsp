<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ include file="entete.jspf" %>
<h1>${route}</h1>
<p><a href="${pageContext.request.contextPath}/${route}/nouveau">Ajouter</a></p>
<table>
    <tr><th>id</th><c:forEach var="c" items="${champs}"><th>${c.nom}</th></c:forEach><th>Actions</th></tr>
    <c:forEach var="l" items="${lignes}">
        <tr>
            <td><c:out value="${l['id']}"/></td>
            <c:forEach var="c" items="${champs}"><td><c:out value="${l[c.nom]}"/></td></c:forEach>
            <td>
                <a href="${pageContext.request.contextPath}/${route}/${l['id']}/modifier">Modifier</a>
                <form class="ligne" method="post" action="${pageContext.request.contextPath}/${route}/${l['id']}/supprimer"
                      onsubmit="return confirm('Supprimer cette ligne ?')">
                    <input type="hidden" name="jeton" value="${jeton}">
                    <button>Supprimer</button>
                </form>
            </td>
        </tr>
    </c:forEach>
</table>
<c:if test="${pages > 1}">
    <c:forEach var="n" begin="1" end="${pages}"><a href="?page=${n}">${n}</a> </c:forEach>
</c:if>
</main></body></html>
