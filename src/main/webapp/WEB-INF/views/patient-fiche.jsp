<%-- Fiche d'un patient (URL contenue dans son QR code). Le QR code est servi par le CDN Apache. --%>
<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="p" value="${patient[0]}"/>
<c:set var="titre" value="${p.nomComplet}"/>
<c:set var="menu" value="patients"/>
<%@ include file="_entete.jspf" %>
<c:set var="estMedecin" value="${sessionScope.role == 'MEDECIN'}"/>

<div style="max-width: 960px; margin: 0 auto;">
    <div class="entete-page">
        <div>
            <a href="${ctx}/${estMedecin ? 'patients' : 'personnes'}" style="font-size: 14px; text-decoration: none;">
                &larr; ${estMedecin ? 'Retour aux patients' : 'Retour'}
            </a>
            <div class="personne" style="margin-top: 10px;">
                <span class="avatar" style="width: 52px; height: 52px; font-size: 18px;">${p.initiales}</span>
                <div>
                    <h1><c:out value="${p.nomComplet}"/></h1>
                    <p class="sous-titre" style="margin: 0;">Patient n&deg; ${p.id}</p>
                </div>
            </div>
        </div>
        <c:if test="${estMedecin}">
            <a class="bouton secondaire" href="${ctx}/patients/modifier?id=${p.id}">Modifier</a>
        </c:if>
    </div>

    <div class="fiche">
        <div class="carte">
            <div class="bloc">
                <p class="bloc-titre">Etat civil</p>
                <dl class="infos">
                    <dt>Nom</dt><dd><c:out value="${p.nom}"/></dd>
                    <dt>Prenom(s)</dt><dd><c:out value="${empty p.prenom ? '-' : p.prenom}"/></dd>
                    <dt>Sexe</dt>
                    <dd>
                        <c:choose>
                            <c:when test="${not empty p.sexe}">
                                <span class="badge ${p.sexe.libelle}"><c:out value="${p.sexe.libelle}"/></span>
                            </c:when>
                            <c:otherwise>-</c:otherwise>
                        </c:choose>
                    </dd>
                    <dt>Naissance</dt>
                    <dd>
                        ${empty p.dateNaissanceAffichee ? '-' : p.dateNaissanceAffichee}
                        <c:if test="${not empty p.lieuNaissance}"> a <c:out value="${p.lieuNaissance}"/></c:if>
                    </dd>
                </dl>
            </div>
            <div class="bloc" style="border-bottom: none;">
                <p class="bloc-titre">Coordonnees</p>
                <dl class="infos">
                    <dt>Email</dt><dd><c:out value="${p.email}"/></dd>
                    <dt>Telephone</dt><dd><c:out value="${empty p.telephone ? '-' : p.telephone}"/></dd>
                    <dt>Adresse</dt><dd><c:out value="${empty p.adresse ? '-' : p.adresse}"/></dd>
                </dl>
            </div>
        </div>

        <div class="carte qr">
            <p class="bloc-titre">QR code</p>
            <p class="bloc-aide">Scanner pour ouvrir cette fiche.</p>
            <img src="<c:out value='${qrcode[0]}'/>" alt="QR code du patient ${p.id}" width="200" height="200"
                 onerror="this.hidden = true; document.getElementById('qr-absent').hidden = false;">
            <div id="qr-absent" class="qr-absent" hidden>
                QR code pas encore genere.<br>
                Lancer le programme <code>qrcode-generator</code>.
            </div>
            <a class="bouton secondaire petit" href="<c:out value='${qrcode[0]}'/>" download>Telecharger</a>
        </div>
    </div>
</div>

<%@ include file="_pied.jspf" %>
