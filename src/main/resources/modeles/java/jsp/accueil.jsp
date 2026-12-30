<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ include file="entete.jspf" %>
<h1>Accueil</h1>
<ul><c:forEach var="t" items="${tables}"><li><a href="${pageContext.request.contextPath}/${t}">${t}</a></li></c:forEach></ul>
</main></body></html>
