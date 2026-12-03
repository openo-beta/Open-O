<%--

    Copyright (c) 2008-2012 Indivica Inc.

    This software is made available under the terms of the
    GNU General Public License, Version 2, 1991 (GPLv2).
    License details are available via "indivica.ca/gplv2"
    and "gnu.org/licenses/gpl-2.0.html".

--%>
<%@ page import="java.nio.charset.StandardCharsets" %>
<%@ page import="ca.openosp.openo.lab.ca.on.CommonLabResultData" %>
<%@page import="ca.openosp.openo.commn.model.Demographic" %>
<%@page import="ca.openosp.openo.commn.dao.DemographicDao" %>
<%@page import="ca.openosp.openo.utility.HtmlEncodingUtils" %>
<%@page import="ca.openosp.openo.lab.ca.all.parsers.Hl7FormattedText" %>
<%@page import="ca.openosp.openo.utility.LoggedInInfo" %>
<%@page import="ca.openosp.openo.lab.ca.all.upload.MessageUploader" %>
<%@ page language="java" errorPage="/errorpage.jsp" %>
<%@ page
        import="java.util.*,java.sql.*,ca.openosp.openo.olis.*,ca.openosp.openo.commn.dao.PatientLabRoutingDao, ca.openosp.openo.utility.SpringUtils, ca.openosp.openo.commn.model.PatientLabRouting,ca.openosp.openo.lab.ca.all.*,ca.openosp.openo.lab.ca.all.util.*,ca.openosp.openo.lab.ca.all.parsers.*,ca.openosp.openo.lab.LabRequestReportLink,ca.openosp.openo.mds.data.ReportStatus,ca.openosp.openo.log.*,org.apache.commons.codec.binary.Base64" %>
<%@page import="ca.openosp.openo.utility.AppointmentUtil" %>
<%@ page import="ca.openosp.openo.log.LogAction" %>
<%@ page import="ca.openosp.openo.log.LogConst" %>
<%@ page import="ca.openosp.openo.lab.ca.all.parsers.MessageHandler" %>
<%@ page import="ca.openosp.openo.lab.ca.all.parsers.OLISHL7Handler" %>
<%@ page import="ca.openosp.openo.lab.ca.all.parsers.Factory" %>
<%@ page import="ca.openosp.openo.lab.ca.all.Hl7textResultsData" %>
<%@ page import="ca.openosp.openo.lab.ca.all.AcknowledgementData" %>
<%@ page import="ca.openosp.openo.olis.OLISResults2Action" %>
<%@ page import="ca.openosp.Misc" %>
<%@ page import="org.owasp.encoder.Encode" %>
<%@ taglib uri="http://java.sun.com/jsp/jstl/fmt" prefix="fmt" %>
<%@ taglib uri="/WEB-INF/oscar-tag.tld" prefix="oscar" %>
<%@ taglib uri="/WEB-INF/oscarProperties-tag.tld" prefix="oscarProperties" %>
<%@ taglib uri="/WEB-INF/security.tld" prefix="security" %>
<%
    String roleName$ = (String) session.getAttribute("userrole") + "," + (String) session.getAttribute("user");
    boolean authed = true;
%>
<security:oscarSec roleName="<%=roleName$%>" objectName="_lab" rights="r" reverse="<%=true%>">
    <%authed = false; %>
    <%response.sendRedirect(request.getContextPath() + "/securityError.jsp?type=_lab");%>
</security:oscarSec>
<%
    if (!authed) {
        return;
    }
%>

<%
    DemographicDao demographicDao = SpringUtils.getBean(DemographicDao.class);

    String segmentID = request.getParameter("segmentID");
    String originalSegmentID = segmentID;
    String providerNo = request.getParameter("providerNo");
    String searchProviderNo = request.getParameter("searchProviderNo");

    boolean preview = Misc.getStr(request.getParameter("preview"), "").equals("true");
    Long reqIDL = preview ? null : LabRequestReportLink.getIdByReport("hl7TextMessage", Long.valueOf(segmentID));
    String reqID = reqIDL == null ? "" : reqIDL.toString();
    reqIDL = preview ? null : LabRequestReportLink.getRequestTableIdByReport("hl7TextMessage", Long.valueOf(segmentID));
    String reqTableID = reqIDL == null ? "" : reqIDL.toString();

    PatientLabRoutingDao plrDao = (PatientLabRoutingDao) SpringUtils.getBean(PatientLabRoutingDao.class);
    PatientLabRouting plr = preview ? null : plrDao.findDemographicByLabId(Integer.valueOf(segmentID));
    String demographicID = plr != null ? (preview || plr.getDemographicNo() == null ? "" : plr.getDemographicNo().toString()) : "";

    Integer demographicIDThatWillMatch = null;

    if (demographicID != null && !demographicID.equals("")) {
        LogAction.addLog((String) session.getAttribute("user"), LogConst.READ, LogConst.CON_HL7_LAB, segmentID, request.getRemoteAddr(), demographicID);
    } else {
        LogAction.addLog((String) session.getAttribute("user"), LogConst.READ, LogConst.CON_HL7_LAB, segmentID, request.getRemoteAddr());
    }


    boolean ackFlag = false;
    ArrayList ackList = preview ? null : AcknowledgementData.getAcknowledgements(segmentID);
    Factory f;
    MessageHandler handlerMain;
    String hl7 = "";
    // OLIS preview uuid (only set on the segmentID=0 preview path); forwarded to the print form below.
    String resultUuid = Misc.getStr(request.getParameter("uuid"), "");

    if (!preview) {

        if (ackList != null) {
            for (int i = 0; i < ackList.size(); i++) {
                ReportStatus reportStatus = (ReportStatus) ackList.get(i);
                if (reportStatus.getProviderNo().equals(providerNo) && reportStatus.getStatus().equals("A")) {
                    ackFlag = true;
                    break;
                }
            }
        }
        handlerMain = Factory.getHandler(segmentID);
        hl7 = Factory.getHL7Body(segmentID);

    } else {
        handlerMain = OLISResults2Action.searchResultsMap.get(resultUuid);
    }


    OLISHL7Handler handler = null;
    if (handlerMain instanceof OLISHL7Handler) {
        handler = (OLISHL7Handler) handlerMain;
    } else {
%>
<jsp:forward page="labDisplay.jsp"/>
<%
    }
    if (!preview && "true".equals(request.getParameter("showLatest"))) {

        String multiLabId = Hl7textResultsData.getMatchingLabs(segmentID);
        segmentID = multiLabId.split(",")[multiLabId.split(",").length - 1];
    }

    // Matched lab: open the eChart in the shared "encounter" window, so an open eChart is reused.
    // Unmatched lab: open the patient search in its own window, so it does not replace an open eChart.
    // Checked on the newest version, which the links send, as SearchPatient.do does. Unlink unlinks one version only.
    String eChartWindow = "0".equals(CommonLabResultData.searchPatient(segmentID, "HL7")) ? "searchPatientWindow" : "encounter";

    String multiLabId = preview ? "" : Hl7textResultsData.getMatchingLabs(segmentID);

    for (String tempId : multiLabId.split(",")) {
        if (tempId.equals(segmentID) || tempId.equals("")) {
            continue;
        } else {
            try {
                handler.importSourceOrganizations((OLISHL7Handler) Factory.getHandler(tempId));
            } catch (Exception e) {
                ca.openosp.openo.utility.MiscUtils.getLogger().error("error", e);
            }
        }
    }


    if (preview) {
        demographicIDThatWillMatch = MessageUploader.willOLISLabReportMatch(LoggedInInfo.getLoggedInInfoFromSession(request), handler.getLastName(), handler.getFirstName(), handler.getSex(), handler.getDOB(), handler.getHealthNum());
    }

// check for errors printing
    if (request.getAttribute("printError") != null && (Boolean) request.getAttribute("printError")) {
%>
<script language="JavaScript">
    alert("The lab could not be printed due to an error. Please see the server logs for more detail.");
</script>
<%
    }
%>
<%!
    public String strikeOutInvalidContent(String content, String status) {
        // CT 12.8.3: strike out result data for an invalidated (W) result. The content is
        // HTML-encoded HERE and the markup returned is written raw by callers, so the <s>
        // tags actually render instead of being escaped (the historical bug where callers
        // wrapped this in Encode.forHtml and the strikeout showed as literal "<s>" text).
        String safe = Encode.forHtml(content == null ? "" : content);
        return status != null && status.startsWith("W") ? "<s>" + safe + "</s>" : safe;
    }

    public String strikeOutInvalidHtml(String safeHtml, String status) {
        // CT 12.8.3 variant for content that is ALREADY safe HTML (e.g. from
        // Hl7FormattedText.toHtml, which carries highlight/centre markup). The
        // argument must not be re-encoded or its markup would show as literal
        // text; only the strikeout wrapper is added for an invalidated (W) result.
        String safe = safeHtml == null ? "" : safeHtml;
        return status != null && status.startsWith("W") ? "<s>" + safe + "</s>" : safe;
    }
%>
<!DOCTYPE HTML PUBLIC "-//W3C//DTD HTML 4.01 Transitional//EN"
"http://www.w3.org/TR/html4/loose.dtd">

<html>
<!--  This is an OLIS lab display -->
<head>
    <base href="<%= request.getScheme() + "://" + request.getServerName() + ":" + request.getServerPort() + request.getContextPath() + "/" %>">
    <title><%=Encode.forHtml(String.valueOf(handler.getPatientName() + " Lab Results"))%>
    </title>
    <meta http-equiv="Content-Type" content="text/html; charset=UTF-8">
    <script language="javascript" type="text/javascript" src="<%= request.getContextPath() %>/share/javascript/Oscar.js"></script>
    <link rel="stylesheet" type="text/css" href="<%= request.getContextPath() %>/share/css/OscarStandardLayout.css">
    <style type="text/css">
        <!--
        * {
            word-wrap: break-word;
        }

        .RollRes {
            font-weight: 700;
            font-size: 8pt;
            color: white;
            font-family: Verdana, Arial, Helvetica
        }

        .RollRes a:link {
            color: white
        }

        .RollRes a:hover {
            color: white
        }

        .RollRes a:visited {
            color: white
        }

        .RollRes a:active {
            color: white
        }

        .AbnormalRollRes {
            font-weight: 700;
            font-size: 8pt;
            color: #CC0000;
            font-family: Verdana, Arial, Helvetica
        }

        .AbnormalRollRes a:link {
            color: #CC0000
        }

        .AbnormalRollRes a:hover {
            color: #CC0000
        }

        .AbnormalRollRes a:visited {
            color: #CC0000
        }

        .AbnormalRollRes a:active {
            color: #CC0000
        }

        .CorrectedRollRes {
            font-weight: 700;
            font-size: 8pt;
            color: yellow;
            font-family: Verdana, Arial, Helvetica
        }

        .CorrectedRollRes a:link {
            color: yellow
        }

        .CorrectedRollRes a:hover {
            color: yellow
        }

        .CorrectedRollRes a:visited {
            color: yellow
        }

        .CorrectedRollRes a:active {
            color: yellow
        }

        .AbnormalRes {
            font-weight: bold;
            font-size: 8pt;
            color: #CC0000;
            font-family: Verdana, Arial, Helvetica
        }

        .AbnormalRes a:link {
            color: #CC0000
        }

        .AbnormalRes a:hover {
            color: #CC0000
        }

        .AbnormalRes a:visited {
            color: #CC0000
        }

        .AbnormalRes a:active {
            color: #CC0000
        }

        .NormalRes {
            font-weight: bold;
            font-size: 8pt;
            color: black;
            font-family: Verdana, Arial, Helvetica
        }

        .NormalRes a:link {
            color: black
        }

        .NormalRes a:hover {
            color: black
        }

        .NormalRes a:visited {
            color: black
        }

        .NormalRes a:active {
            color: black
        }

        .HiLoRes {
            font-weight: bold;
            font-size: 8pt;
            color: blue;
            font-family: Verdana, Arial, Helvetica
        }

        .HiLoRes a:link {
            color: blue
        }

        .HiLoRes a:hover {
            color: blue
        }

        .HiLoRes a:visited {
            color: blue
        }

        .HiLoRes a:active {
            color: blue
        }

        .CorrectedRes {
            font-weight: bold;
            font-size: 8pt;
            color: #E000D0;
            font-family: Verdana, Arial, Helvetica
        }

        .CorrectedRes a:link {
            color: #6da997
        }

        .CorrectedRes a:hover {
            color: #6da997
        }

        .CorrectedRes a:visited {
            color: #6da997
        }

        .CorrectedRes a:active {
            color: #6da997
        }

        .Field {
            font-weight: bold;
            font-size: 8.5pt;
            color: black;
            font-family: Verdana, Arial, Helvetica
        }

        div.Field a:link {
            color: black
        }

        div.Field a:hover {
            color: black
        }

        div.Field a:visited {
            color: black
        }

        div.Field a:active {
            color: black
        }

        .Field2 {
            font-weight: bold;
            font-size: 8pt;
            color: #ffffff;
            font-family: Verdana, Arial, Helvetica
        }

        div.Field2 {
            font-weight: bold;
            font-size: 8pt;
            color: #ffffff;
            font-family: Verdana, Arial, Helvetica
        }

        div.FieldData {
            font-weight: normal;
            font-size: 8pt;
            color: black;
            font-family: Verdana, Arial, Helvetica
        }

        div.Field3 {
            font-weight: normal;
            font-size: 8pt;
            color: black;
            font-style: italic;
            font-family: Verdana, Arial, Helvetica
        }

        div.Title {
            font-weight: 800;
            font-size: 10pt;
            color: white;
            font-family: Verdana, Arial, Helvetica;
            padding-top: 4pt;
            padding-bottom: 2pt
        }

        div.Title a:link {
            color: white
        }

        div.Title a:hover {
            color: white
        }

        div.Title a:visited {
            color: white
        }

        div.Title a:active {
            color: white
        }

        div.Title2 {
            font-weight: bolder;
            font-size: 9pt;
            color: black;
            text-indent: 5pt;
            font-family: Verdana, Arial, Helvetica;
            padding: 10pt 15pt 2pt 2pt
        }

        div.Title2 a:link {
            color: black
        }

        div.Title2 a:hover {
            color: black
        }

        div.Title2 a:visited {
            color: black
        }

        div.Title2 a:active {
            color: black
        }

        .Cell {
            background-color: #9999CC;
            border-left: thin solid #CCCCFF;
            border-right: thin solid #6666CC;
            border-top: thin solid #CCCCFF;
            border-bottom: thin solid #6666CC
        }

        .Cell2 {
            background-color: #376c95;
            border-left-style: none;
            border-left-width: medium;
            border-right-style: none;
            border-right-width: medium;
            border-top: thin none #bfcbe3;
            border-bottom-style: none;
            border-bottom-width: medium
        }

        .Cell3 {
            background-color: #add9c7;
            border-left: thin solid #dbfdeb;
            border-right: thin solid #5d9987;
            border-top: thin solid #dbfdeb;
            border-bottom: thin solid #5d9987
        }

        .CellHdr {
            background-color: #cbe5d7;
            border-right-style: none;
            border-right-width: medium;
            border-bottom-style: none;
            border-bottom-width: medium
        }

        .Nav {
            font-weight: bold;
            font-size: 8pt;
            color: black;
            font-family: Verdana, Arial, Helvetica
        }

        .PageLink a:link {
            font-size: 8pt;
            color: white
        }

        .PageLink a:hover {
            color: red
        }

        .PageLink a:visited {
            font-size: 9pt;
            color: yellow
        }

        .PageLink a:active {
            font-size: 12pt;
            color: yellow
        }

        .PageLink {
            font-family: Verdana
        }

        .text1 {
            font-size: 8pt;
            color: black;
            font-family: Verdana, Arial, Helvetica
        }

        div.txt1 {
            font-size: 8pt;
            color: black;
            font-family: Verdana, Arial
        }

        div.txt2 {
            font-weight: bolder;
            font-size: 6pt;
            color: black;
            font-family: Verdana, Arial
        }

        div.Title3 {
            font-weight: bolder;
            font-size: 12pt;
            color: black;
            font-family: Verdana, Arial
        }

        .red {
            color: #CC0000
        }

        .text2 {
            font-size: 7pt;
            color: black;
            font-family: Verdana, Arial
        }

        .white {
            color: white
        }

        .title1 {
            font-size: 9pt;
            color: black;
            font-family: Verdana, Arial
        }

        div.Title4 {
            font-weight: 600;
            font-size: 8pt;
            color: white;
            font-family: Verdana, Arial, Helvetica
        }

        -->
    </style>
    <link rel="stylesheet" type="text/css" media="all"
          href="${pageContext.servletContext.contextPath}/library/jquery/jquery-ui.theme-1.12.1.min.css"/>
    <link rel="stylesheet" type="text/css" media="all"
          href="${pageContext.servletContext.contextPath}/library/jquery/jquery-ui-1.12.1.min.css"/>
    <link rel="stylesheet" type="text/css" media="all"
          href="${pageContext.servletContext.contextPath}/library/jquery/jquery-ui.structure-1.12.1.min.css"/>
    <script type="text/javascript"
            src="${pageContext.servletContext.contextPath}/library/jquery/jquery-1.12.0.min.js"></script>
    <script type="text/javascript"
            src="${pageContext.servletContext.contextPath}/library/jquery/jquery-ui-1.12.1.min.js"></script>
    <script type="text/javascript">
        jQuery.noConflict();
        var contextpath = "${pageContext.servletContext.contextPath}";
        const ctx = contextpath;
    </script>

    <script type="text/javascript" src="<%= request.getContextPath() %>/share/jquery/jquery.form.js"></script>

    <script type="text/javaScript">
        function popupStart(vheight, vwidth, varpage, windowname) {
            var page = varpage;
            windowprops = "height=" + vheight + ",width=" + vwidth + ",location=no,scrollbars=yes,menubars=no,toolbars=no,resizable=yes";
            var popup = window.open(varpage, windowname, windowprops);
        }

        function getComment() {
            var ret = true;
            var commentVal = prompt('<fmt:setBundle basename="oscarResources"/><fmt:message key="oscarMDS.segmentDisplay.msgComment"/>', '');

            if (commentVal == null)
                ret = false;
            else
                document.acknowledgeForm.comment.value = commentVal;

            return ret;
        }

        function printPDF() {
            document.acknowledgeForm.action = "<%=request.getContextPath()%>/lab/CA/ALL/PrintOLISLab.do";
            document.acknowledgeForm.submit();
        }

        function linkreq(rptId, reqId) {
            var link = "<%= request.getContextPath() %>/lab/LinkReq.jsp?table=hl7TextMessage&rptid=" + rptId + "&reqid=" + reqId + "<%=Encode.forJavaScript(String.valueOf(demographicID != null ? "&demographicNo=" + demographicID : ""))%>";
            window.open(link, "linkwin", "width=500, height=200");
        }
    </script>

    <script type="text/javascript"
            src="${pageContext.servletContext.contextPath}/share/javascript/oscarMDSIndex.js"></script>

</head>

<body style="width:800px">
<form name="acknowledgeForm" method="post" action="<%=request.getContextPath()%>/oscarMDS/UpdateStatus.do">
    <input type="hidden" name="originalSegmentID" value="<%=Encode.forHtmlAttribute(String.valueOf(originalSegmentID))%>"/>
    <table width="100%" height="100%" border="0" cellspacing="0" cellpadding="0">
        <tr>
            <td valign="top">
                <table width="100%" border="0" cellspacing="0" cellpadding="3">
                    <tr>
                        <td align="left" class="MainTableTopRowRightColumn" width="100%">
                            <input type="hidden" name="labName" value="<%=Encode.forHtmlAttribute(String.valueOf(handler.getAccessionNum()))%>"/>
                            <input type="hidden" name="segmentID" value="<%=Encode.forHtmlAttribute(String.valueOf(segmentID))%>"/>
                            <%-- Forward the OLIS uuid so PrintOLISLab can resolve the cached handler when printing a not-yet-saved preview (segmentID=0). --%>
                            <input type="hidden" name="uuid" value="<%=Encode.forHtmlAttribute(String.valueOf(resultUuid))%>"/>
                            <input type="hidden" name="multiID" value="<%=Encode.forHtmlAttribute(String.valueOf(multiLabId))%>"/>
                            <input type="hidden" name="providerNo" value="<%=Encode.forHtmlAttribute(String.valueOf(providerNo))%>"/>
                            <input type="hidden" name="status" value="A"/>
                            <input type="hidden" name="comment" value=""/>
                            <input type="hidden" name="labType" value="HL7"/>
                            <% if (!ackFlag) { %>
                            <input type="submit" value="<fmt:setBundle basename="oscarResources"/><fmt:message key="oscarMDS.segmentDisplay.btnAcknowledge"/>"
                                   onclick="return getComment();">
                            <% } %>
                            <input type="button" class="smallButton"
                                   value="<fmt:setBundle basename="oscarResources"/><fmt:message key="oscarMDS.index.btnForward"/>"
                                   onClick="ForwardSelectedRows('<%=Encode.forJavaScript(String.valueOf(segmentID))%>:HL7', '', '')">
                            <input type="button" value=" <fmt:setBundle basename="oscarResources"/><fmt:message key="global.btnClose"/> "
                                   onClick="window.close()">
                            <input type="button" value=" <fmt:setBundle basename="oscarResources"/><fmt:message key="global.btnPrint"/> " onClick="printPDF()">
                            <% if (demographicID != null && !demographicID.equals("") && !demographicID.equalsIgnoreCase("null")) { %>
                            <input type="button" value="Msg"
                                   onclick="popup(700,960,'${pageContext.request.contextPath}/messenger/SendDemoMessage.do?demographic_no=<%=Encode.forUriComponent(String.valueOf(demographicID))%>','msg')"/>
                            <input type="button" value="Tickler"
                                   onclick="popup(450,600,'${pageContext.request.contextPath}/tickler/ForwardDemographicTickler.do?docType=HL7&docId=<%=Encode.forUriComponent(String.valueOf(segmentID))%>&demographic_no=<%=Encode.forUriComponent(String.valueOf(demographicID))%>','tickler')"/>
                            <% } %>

                            <input type="button" value=" <fmt:setBundle basename="oscarResources"/><fmt:message key="oscarMDS.segmentDisplay.btnEChart"/> "
                                   onClick="popupStart(360, 680, '${pageContext.request.contextPath}/oscarMDS/SearchPatient.do?labType=HL7&segmentID=<%=Encode.forUriComponent(String.valueOf(segmentID))%>&name=<%=Encode.forUriComponent(String.valueOf(handler.getLastName()+", "+handler.getFirstName()))%>', '<%=eChartWindow%>')">

                            <input type="button" value="Req# <%=Encode.forHtmlAttribute(String.valueOf(reqTableID))%>" title="Link to Requisition"
                                   onclick="linkreq('<%=Encode.forJavaScript(String.valueOf(segmentID))%>','<%=Encode.forJavaScript(String.valueOf(reqID))%>');"/>
                            <span class="Field2"><i>Next Appointment: <%=Encode.forHtml(String.valueOf(AppointmentUtil.getNextAppointment(demographicID)))%></i></span>
                        </td>
                    </tr>
                </table>
                <table width="100%" border="1" cellspacing="0" cellpadding="3" bgcolor="#9999CC"
                       bordercolordark="#bfcbe3">
                    <%
                        if (multiLabId != null) {
                            String[] multiID = multiLabId.split(",");
                            if (multiID.length > 1) {
                    %>
                    <tr>
                        <td class="Cell" colspan="2" align="middle">
                            <div class="Field2">
                                Version:&#160;&#160;
                                <%
                                    for (int i = 0; i < multiID.length; i++) {
                                        if (multiID[i].equals(segmentID)) {
                                %>v<%=Encode.forHtml(String.valueOf(i + 1))%>&#160;<%
                            } else {
                                if (searchProviderNo != null) { // null if we were called from e-chart
                            %><a href="labDisplay.jsp?segmentID=<%=Encode.forUriComponent(String.valueOf(multiID[i]))%>&multiID=<%=Encode.forUriComponent(String.valueOf(multiLabId))%>&providerNo=<%=Encode.forUriComponent(String.valueOf(providerNo))%>&searchProviderNo=<%=Encode.forUriComponent(String.valueOf(searchProviderNo))%>">v<%=Encode.forHtml(String.valueOf(i + 1))%>
                            </a>&#160;<%
                            } else {
                            %><a href="labDisplay.jsp?segmentID=<%=Encode.forUriComponent(String.valueOf(multiID[i]))%>&multiID=<%=Encode.forUriComponent(String.valueOf(multiLabId))%>&providerNo=<%=Encode.forUriComponent(String.valueOf(providerNo))%>">v<%=Encode.forHtml(String.valueOf(i + 1))%>
                            </a>&#160;<%
                                        }
                                    }
                                }
                            %>
                            </div>
                        </td>
                    </tr>
                    <%
                            }
                        }
                    %>
                    <tr>
                        <%-- CT 1.2 [R,P]: PATIENT heading above all patient information,
                             REPORT DETAILS above all order/report information. --%>
                        <td align="middle" class="Cell">
                            <div class="Field2">PATIENT</div>
                        </td>
                        <td align="middle" class="Cell">
                            <div class="Field2">REPORT DETAILS</div>
                        </td>
                    </tr>
                    <tr>
                        <td bgcolor="white" valign="top">
                            <table valign="top" border="0" cellpadding="2" cellspacing="0" width="100%">
                                <tr valign="top">
                                    <td valign="top" width="33%" align="left">
                                        <table width="100%" border="0" cellpadding="2" cellspacing="0" valign="top">
                                            <tr>
                                                <td valign="top" align="left">
                                                    <table valign="top" border="0" cellpadding="3" cellspacing="0"
                                                           width="100%">
                                                        <tr>
                                                            <td valign="top">
                                                                <div class="FieldData">
                                                                    <strong>
                                                                        Ontario Health Number
                                                                    </strong>
                                                                </div>
                                                            </td>
                                                            <td>
                                                                <div class="FieldData">
                                                                    <%=Encode.forHtml(String.valueOf(handler.getFormattedHealthNum()))%>
                                                                </div>
                                                            </td>

                                                        </tr>


                                                        <%
                                                            Set<String> patientIdentifiers = handler.getPatientIdentifiers();
                                                            for (String ident : patientIdentifiers) {
                                                                // The health number is displayed in a seperate location.
                                                                if (ident.equals("JHN")) {
                                                                    continue;
                                                                }
                                                                String[] values = handler.getPatientIdentifier(ident);
                                                                String value = values[0];
                                                                String attrib = values[1];
                                                                String attribName = null;
                                                                if (attrib != null) {
                                                                    attribName = handler.getSourceOrganization(attrib);
                                                                }

                                                        %>
                                                        <tr>
                                                            <td valign="top">
                                                                <div class="FieldData">
                                                                    <strong><%=Encode.forHtml(String.valueOf(handler.getNameOfIdentifier(ident)))%>
                                                                        : </strong>
                                                                </div>
                                                            </td>
                                                            <td>
                                                                <div class="FieldData">
                                                                    <%=Encode.forHtml(String.valueOf(value))%>
                                                                    <% if (attribName != null) { %>
                                                                    <span style="margin-left:15px; font-size:8px; color:#333333;">
	                                                                             <%=Encode.forHtml(String.valueOf(attribName))%> (Lab <%=Encode.forHtml(String.valueOf(attrib))%>)
	                                                                             </span>
                                                                    <% } %>
                                                                </div>
                                                            </td>
                                                        </tr>
                                                        <% } %>
                                                        <tr>
                                                            <td valign="top">
                                                                <div class="FieldData">
                                                                    <strong><fmt:setBundle basename="oscarResources"/><fmt:message key="oscarMDS.segmentDisplay.formPatientName"/>: </strong>
                                                                </div>
                                                            </td>
                                                            <td>
                                                                <div class="FieldData">
                                                                    <% if (searchProviderNo == null) { // we were called from e-chart%>
                                                                    <span><%=Encode.forHtml(String.valueOf(handler.getPatientName()))%>
                                                                            	<%
                                                                                    if (preview) {
                                                                                        if (demographicIDThatWillMatch != null) {
                                                                                            Demographic pt = demographicDao.getDemographicById(demographicIDThatWillMatch);
                                                                                            if (pt != null) {
                                                                                %><a target="_blank"
                                                                                     href="<%=request.getContextPath()%>/demographic/demographiccontrol.jsp?demographic_no=<%=Encode.forUriComponent(String.valueOf(demographicIDThatWillMatch))%>&displaymode=edit&dboperation=search_detail">(Matched)</a><%
                                                                            }
                                                                        } else {
                                                                        %>(Unmatched)<%
                                                                                }
                                                                            }
                                                                        %>
                                                                            </span>
                                                                    <% } else { // we were called from lab module%>
                                                                    <a href="javascript:popupStart(360, 680, '${pageContext.request.contextPath}/oscarMDS/SearchPatient.do?labType=HL7&segmentID=<%=Encode.forUriComponent(String.valueOf(segmentID))%>&name=<%=Encode.forUriComponent(String.valueOf(handler.getLastName()+", "+handler.getFirstName()))%>', '<%=eChartWindow%>')">

                                                                        <%=Encode.forHtml(String.valueOf(handler.getPatientName()))%>
                                                                    </a>
                                                                    <% } %>
                                                                </div>
                                                            </td>
                                                        </tr>
                                                        <tr>
                                                            <td valign="top">
                                                                <div class="FieldData">
                                                                    <strong><fmt:setBundle basename="oscarResources"/><fmt:message key="oscarMDS.segmentDisplay.formDateBirth"/>: </strong>
                                                                </div>
                                                            </td>
                                                            <td>
                                                                <div class="FieldData">
                                                                    <%=Encode.forHtml(String.valueOf(handler.getDOB()))%>
                                                                </div>
                                                            </td>

                                                        </tr>
                                                        <tr>
                                                            <td valign="top">
                                                                <div class="FieldData">
                                                                    <strong><fmt:setBundle basename="oscarResources"/><fmt:message key="oscarMDS.segmentDisplay.formAge"/>: </strong>
                                                                </div>
                                                            </td>
                                                            <td>
                                                                <div class="FieldData">
                                                                    <%=Encode.forHtml(String.valueOf(handler.getAge()))%>
                                                                </div>
                                                            </td>
                                                        </tr>
                                                        <tr>
                                                            <td valign="top">
                                                                <div class="FieldData">
                                                                    <strong><fmt:setBundle basename="oscarResources"/><fmt:message key="oscarMDS.segmentDisplay.formSex"/>: </strong>
                                                                </div>
                                                            </td>
                                                            <td align="left">
                                                                <div class="FieldData">
                                                                    <%=Encode.forHtml(String.valueOf(handler.getSex()))%>
                                                                </div>
                                                            </td>
                                                        </tr>

                                                        <%!

                                                            public boolean stringIsNullOrEmpty(String s) {
                                                                return s == null || s.trim().length() == 0;
                                                            }

                                                            // Returns the raw address field value (or "" if missing). Previously appended a
                                                            // literal "<br />" for the default newLine=true branch, which the template then
                                                            // HTML-escaped at the render site so it rendered as the literal text "<br />"
                                                            // The helper now stays in the data layer; the template emits its own
                                                            // <br/> tags below where line breaks are wanted.
                                                            public String getAddressField(HashMap<String, String> address, String key) {
                                                                String value = address.get(key);
                                                                return stringIsNullOrEmpty(value) ? "" : value;
                                                            }

                                                            // Returns a safe HTML fragment for the OBX test-name cell: the obxName is
                                                            // wrapped in <u>...</u>, optionally wrapped in <s>...</s> for strikeout/
                                                            // deleted results, and optionally followed by the abnormal-nature styled
                                                            // span. Previously these styling tags were synthesized into a String that
                                                            // each render site then ran through Encode.forHtmlAttribute, escaping the
                                                            // tags so they rendered as literal text. Now the tags are static
                                                            // template HTML; only obxName and abnormalNatureRaw are encoded as data.
                                                            // Render sites consume the return value raw (no Encode wrap).
                                                            public String buildObxDisplayHtml(boolean strikeout, String obxName, String abnormalNatureRaw) {
                                                                StringBuilder sb = new StringBuilder();
                                                                if (strikeout) sb.append("<s>");
                                                                sb.append("<u>");
                                                                sb.append(org.owasp.encoder.Encode.forHtml(obxName == null ? "" : obxName));
                                                                sb.append("</u>");
                                                                if (strikeout) sb.append("</s>");
                                                                if (!stringIsNullOrEmpty(abnormalNatureRaw)) {
                                                                    sb.append(" <span style=\"font-size:8px; color:#333333;\">");
                                                                    sb.append(org.owasp.encoder.Encode.forHtml(abnormalNatureRaw));
                                                                    sb.append("</span>");
                                                                }
                                                                return sb.toString();
                                                            }
                                                        %>
                                                        <%
                                                            ArrayList<HashMap<String, String>> addresses = handler.getPatientAddresses();
                                                            for (HashMap<String, String> address : addresses) {
                                                                String streetAddress = getAddressField(address, "Street Address");
                                                                String otherDesignation = getAddressField(address, "Other Designation");
                                                                String postalCode = getAddressField(address, "Postal Code");
                                                                String city = getAddressField(address, "City");
                                                                String province = getAddressField(address, "Province");
                                                                String country = getAddressField(address, "Country");
                                                        %>
                                                        <tr>
                                                            <td valign="top">
                                                                <div align="left" class="FieldData">
                                                                    <strong><%=Encode.forHtml(String.valueOf(address.get("Address Type")))%>
                                                                    </strong>
                                                                </div>
                                                            </td>
                                                            <td>
                                                                <div align="left" class="FieldData">
                                                                    <%=Encode.forHtml(streetAddress)%><%=streetAddress.isEmpty() ? "" : "<br/>"%>
                                                                    <%=Encode.forHtml(otherDesignation)%><%=otherDesignation.isEmpty() ? "" : "<br/>"%>
                                                                    <%=Encode.forHtml(postalCode)%><%=postalCode.isEmpty() ? "" : "<br/>"%>
                                                                    <%=Encode.forHtml(city)%><%=city.isEmpty() || province.isEmpty() ? "" : ", "%><%=Encode.forHtml(province)%><%=city.isEmpty() && province.isEmpty() ? "" : "<br/>"%>
                                                                    <%=Encode.forHtml(country)%>
                                                                </div>
                                                            </td>
                                                        </tr>
                                                        <% } %>
                                                        <%
                                                            ArrayList<HashMap<String, String>> homePhones = handler.getPatientHomeTelecom();
                                                            if (homePhones.size() > 0) {
                                                        %>
                                                        <tr>
                                                            <td colspan="2">
                                                                <fieldset>
                                                                    <legend>Home</legend>
                                                                    <table>
                                                                        <%
                                                                            }
                                                                            for (HashMap<String, String> homePhone : homePhones) {
                                                                        %>
                                                                        <tr>
                                                                            <td valign="top">
                                                                                <div align="left" class="FieldData">
                                                                                    <strong><%=Encode.forHtml(String.valueOf(homePhone.get("equipType")))%>
                                                                                    </strong>
                                                                                </div>
                                                                            </td>
                                                                            <td>
                                                                                <div align="left" class="FieldData">
                                                                                    <%
                                                                                        if (homePhone.get("email") != null) {
                                                                                    %>
                                                                                    <%=Encode.forHtml(String.valueOf(homePhone.get("email")))%>
                                                                                    <%
                                                                                    } else {

                                                                                        String countryCode = homePhone.get("countryCode");
                                                                                        if (stringIsNullOrEmpty(countryCode)) {
                                                                                            countryCode = "";
                                                                                        }

                                                                                        String localNumber = homePhone.get("localNumber");
                                                                                        if (!stringIsNullOrEmpty(localNumber) && localNumber.length() > 4) {
                                                                                            localNumber = localNumber.substring(0, 3) + "-" + localNumber.substring(3);
                                                                                        } else {
                                                                                            localNumber = "";
                                                                                        }
                                                                                        String areaCode = homePhone.get("areaCode");
                                                                                        if (!stringIsNullOrEmpty(areaCode)) {
                                                                                            areaCode = " (" + areaCode + ") ";
                                                                                        } else {
                                                                                            areaCode = "";
                                                                                        }
                                                                                        String extension = homePhone.get("extension");
                                                                                        if (!stringIsNullOrEmpty(extension)) {
                                                                                            extension = " x" + extension;
                                                                                        } else {
                                                                                            extension = "";
                                                                                        }
                                                                                    %>
                                                                                    <%=Encode.forHtml(String.valueOf(countryCode + areaCode + localNumber + extension))%>
                                                                                    <%
                                                                                        }
                                                                                    %>
                                                                                    <span style="margin-left:15px; font-size:8px; color:#333333;">
						                                                    	<%=Encode.forHtml(String.valueOf(homePhone.get("useCode")))%>
						                                                    </span>
                                                                                </div>
                                                                            </td>
                                                                        </tr>
                                                                        <% }
                                                                            if (homePhones.size() > 0) {
                                                                        %>
                                                                    </table>
                                                                </fieldset>
                                                            </td>
                                                        </tr>
                                                        <%
                                                            }
                                                        %>
                                                        <%
                                                            ArrayList<HashMap<String, String>> workPhones = handler.getPatientWorkTelecom();
                                                            if (workPhones.size() > 0) {
                                                        %>
                                                        <tr>
                                                            <td colspan="2">
                                                                <fieldset>
                                                                    <legend>Work</legend>
                                                                    <table>
                                                                        <%
                                                                            }
                                                                            for (HashMap<String, String> workPhone : workPhones) {
                                                                        %>
                                                                        <tr>
                                                                            <td valign="top">
                                                                                <div align="left" class="FieldData">
                                                                                    <strong><%=Encode.forHtml(String.valueOf(workPhone.get("equipType")))%>
                                                                                    </strong>
                                                                                </div>
                                                                            </td>
                                                                            <td>
                                                                                <div align="left" class="FieldData">
                                                                                    <%
                                                                                        if (workPhone.get("email") != null) {
                                                                                    %>
                                                                                    <%=Encode.forHtml(String.valueOf(workPhone.get("email")))%>
                                                                                    <%
                                                                                    } else {

                                                                                        String countryCode = workPhone.get("countryCode");
                                                                                        if (stringIsNullOrEmpty(countryCode)) {
                                                                                            countryCode = "";
                                                                                        }

                                                                                        String localNumber = workPhone.get("localNumber");
                                                                                        if (!stringIsNullOrEmpty(localNumber) && localNumber.length() > 4) {
                                                                                            localNumber = localNumber.substring(0, 3) + "-" + localNumber.substring(3);
                                                                                        } else {
                                                                                            localNumber = "";
                                                                                        }
                                                                                        String areaCode = workPhone.get("areaCode");
                                                                                        if (!stringIsNullOrEmpty(areaCode)) {
                                                                                            areaCode = " (" + areaCode + ") ";
                                                                                        } else {
                                                                                            areaCode = "";
                                                                                        }
                                                                                        String extension = workPhone.get("extension");
                                                                                        if (!stringIsNullOrEmpty(extension)) {
                                                                                            extension = " x" + extension;
                                                                                        } else {
                                                                                            extension = "";
                                                                                        }
                                                                                    %>
                                                                                    <%=Encode.forHtml(String.valueOf(countryCode + areaCode + localNumber + extension))%>
                                                                                    <%
                                                                                        }
                                                                                    %>
                                                                                    <span style="margin-left:15px; font-size:8px; color:#333333;">
						                                                    	<%=Encode.forHtml(String.valueOf(workPhone.get("useCode")))%>
						                                                    </span>
                                                                                </div>
                                                                            </td>
                                                                        </tr>
                                                                        <% }
                                                                            if (workPhones.size() > 0) {
                                                                        %>
                                                                    </table>
                                                                </fieldset>
                                                            </td>
                                                        </tr>
                                                        <%
                                                            }
                                                        %>
                                                    </table>
                                                </td>
                                            </tr>
                                        </table>
                                    </td>
                                </tr>
                            </table>
                        </td>
                        <td bgcolor="white" valign="top">
                            <table width="100%" border="0" cellspacing="0" cellpadding="1">
                                <%--
                                <tr>
                                    <td>
                                        <div class="FieldData">
                                            <strong><fmt:setBundle basename="oscarResources"/><fmt:message key="oscarMDS.segmentDisplay.formDateService"/>:</strong>
                                        </div>
                                    </td>
                                    <td>
                                        <div class="FieldData">
                                            <%=Encode.forHtml(String.valueOf(handler.getServiceDate()))%>
                                        </div>
                                    </td>
                                </tr>
                                 --%>
                                <tr>
                                    <td valign="top">
                                        <div class="FieldData">
                                            <strong><fmt:setBundle basename="oscarResources"/><fmt:message key="oscarMDS.segmentDisplay.formReportStatus"/>:</strong>
                                        </div>
                                    </td>
                                    <td>
                                        <div class="FieldData">
                                            <%=Encode.forHtml(String.valueOf(((String) (handler.getOrderStatus().equals("F") ? "Final" : handler.getOrderStatus().equals("C") ? "Corrected" : "Partial"))))%>
                                            <% if (!handler.getAmendedReportStatusText().equals("")) { %><span style="color:#CC0000; font-weight:bold;">&nbsp;<%=Encode.forHtml(String.valueOf(handler.getAmendedReportStatusText()))%></span><% } %>
                                        </div>
                                    </td>
                                </tr>
                                <tr>
                                    <td valign="top">
                                        <div class="FieldData">
                                            <strong>Abnormal Result(s):</strong>
                                        </div>
                                    </td>
                                    <td>
                                        <div class="FieldData">
                                            <%
                                                boolean abnormalD = false;
                                                for (int x = 0; x < handler.getOBRCount(); x++) {
                                                    for (int y = 0; y < handler.getOBXCount(x); y++) {
                                                        if (handler.isOBXAbnormal(x, y)) {
                                                            abnormalD = true;
                                                            break;
                                                        }
                                                    }
                                                }
                                            %>
                                            <%=abnormalD ? "<span style='color:#CC0000'>Yes</span>" : "No" %>
                                        </div>
                                    </td>
                                </tr>

                                <tr>
                                    <td></td>
                                </tr>
                                <tr>
                                    <td valign="top">
                                        <div class="FieldData">
                                            <strong>Order ID:</strong>
                                        </div>
                                    </td>
                                    <td>
                                        <div class="FieldData">
                                            <%=Encode.forHtml(String.valueOf(handler.getAccessionNum()))%>
                                            <span style="margin-left:15px; font-size:8px; color:#333333;">
                                                    <%=Encode.forHtml(String.valueOf(handler.getAccessionNumSourceOrganization()))%>
                                                    </span>
                                        </div>
                                    </td>
                                </tr>
                                <tr>
                                    <td valign="top">
                                        <div class="FieldData">
                                            <strong>Order Received Date:</strong>
                                        </div>
                                    </td>
                                    <td>
                                        <div class="FieldData">
                                            <%=Encode.forHtml(String.valueOf(handler.getOrderDate()))%>
                                        </div>
                                    </td>
                                </tr>
                                <% String lastUpdate = handler.getLastUpdateInOLIS();
                                    if (!stringIsNullOrEmpty(lastUpdate)) {
                                %>
                                <tr>
                                    <td valign="top">
                                        <div class="FieldData">
                                            <strong>Last Updated in OLIS:</strong>
                                        </div>
                                    </td>
                                    <td>
                                        <div class="FieldData">
                                            <%=Encode.forHtml(String.valueOf(lastUpdate))%>
                                        </div>
                                    </td>
                                </tr>
                                <% }
                                    String specimenReceived = handler.getSpecimenReceivedDateTime();
                                    if (!stringIsNullOrEmpty(specimenReceived)) {
                                %>
                                <tr>
                                    <td valign="top">
                                        <div class="FieldData">
                                            <strong>Specimen Received:</strong>
                                        </div>
                                    </td>
                                    <td valign="top">
                                        <div class="FieldData">
                                            <%=Encode.forHtml(String.valueOf(specimenReceived))%>
                                        </div>
                                    </td>
                                </tr>
                                <%
                                    }
                                    if (!"".equals(handler.getOrderingFacilityName())) {
                                %>
                                <tr>

                                    <td colspan="2">
                                        <div class="FieldData">
                                            <strong>Ordering Facility:</strong>
                                        </div>
                                    </td>
                                </tr>
                                <tr>
                                    <td colspan="2">
                                        <div class="FieldData">
                                            <%=Encode.forHtml(String.valueOf(handler.getOrderingFacilityName()))%>
                                            <%
                                                HashMap<String, String> address = handler.getOrderingFacilityAddress();
                                                if (address != null && address.size() > 0) {
                                                    String streetAddress = getAddressField(address, "Street Address");
                                                    String otherDesignation = getAddressField(address, "Other Designation");
                                                    String postalCode = getAddressField(address, "Postal Code");
                                                    String city = getAddressField(address, "City");
                                                    String province = getAddressField(address, "Province");
                                                    String country = getAddressField(address, "Country");
                                            %>
                                            <br/>
                                            <strong>Address:</strong><br/>
                                            <%=Encode.forHtml(streetAddress)%><%=streetAddress.isEmpty() ? "" : "<br/>"%>
                                            <%=Encode.forHtml(otherDesignation)%><%=otherDesignation.isEmpty() ? "" : "<br/>"%>
                                            <%=Encode.forHtml(postalCode)%><%=postalCode.isEmpty() ? "" : "<br/>"%>
                                            <%=Encode.forHtml(city)%><%=city.isEmpty() || province.isEmpty() ? "" : ", "%><%=Encode.forHtml(province)%><%=city.isEmpty() && province.isEmpty() ? "" : "<br/>"%>
                                            <%=Encode.forHtml(country)%>
                                            <% } %>
                                        </div>
                                    </td>
                                </tr>
                                <% } %>
                                <%-- CT 1.2 [R,P]: PROVIDER heading above all ordering practitioner information. --%>
                                <tr>
                                    <td colspan="2" align="middle" class="Cell">
                                        <div class="Field2">PROVIDER</div>
                                    </td>
                                </tr>
                                <tr>
                                    <td bgcolor="white" colspan="2">
                                        <div class="FieldData">
                                            <strong>Ordering Provider: </strong>
                                        </div>
                                    </td>

                                </tr>
                                <tr>
                                    <td colspan="2">
                                        <div class="FieldData">
                                            <%=Encode.forHtml(handler.getDocName())%>
                                            <%
                                                HashMap<String, String> address = handler.getOrderingProviderAddress();
                                                if (address != null && address.size() > 0) {
                                                    String streetAddress = getAddressField(address, "Street Address");
                                                    String otherDesignation = getAddressField(address, "Other Designation");
                                                    String postalCode = getAddressField(address, "Postal Code");
                                                    String city = getAddressField(address, "City");
                                                    String province = getAddressField(address, "Province");
                                                    String country = getAddressField(address, "Country");
                                            %>
                                            <br/>
                                            <strong>Address:</strong><br/>
                                            <%=Encode.forHtml(streetAddress)%><%=streetAddress.isEmpty() ? "" : "<br/>"%>
                                            <%=Encode.forHtml(otherDesignation)%><%=otherDesignation.isEmpty() ? "" : "<br/>"%>
                                            <%=Encode.forHtml(postalCode)%><%=postalCode.isEmpty() ? "" : "<br/>"%>
                                            <%=Encode.forHtml(city)%><%=city.isEmpty() || province.isEmpty() ? "" : ", "%><%=Encode.forHtml(province)%><%=city.isEmpty() && province.isEmpty() ? "" : "<br/>"%>
                                            <%=Encode.forHtml(country)%>
                                            <% } %>
                                            <%
                                                ArrayList<HashMap<String, String>> phones = handler.getOrderingProviderPhones();
                                                for (HashMap<String, String> phone : phones) {
                                            %>

                                            <br/>
                                            <strong><%=Encode.forHtml(String.valueOf(phone.get("useCode")))%>
                                            </strong>
                                            <br/>

                                            <%
                                                if (phone.get("email") != null) {
                                            %>
                                            <%=Encode.forHtml(String.valueOf(phone.get("email")))%>
                                            <%
                                            } else {

                                                String countryCode = phone.get("countryCode");
                                                if (stringIsNullOrEmpty(countryCode)) {
                                                    countryCode = "";
                                                }

                                                String localNumber = phone.get("localNumber");
                                                if (!stringIsNullOrEmpty(localNumber) && localNumber.length() > 4) {
                                                    localNumber = localNumber.substring(0, 3) + "-" + localNumber.substring(3);
                                                } else {
                                                    localNumber = "";
                                                }
                                                String areaCode = phone.get("areaCode");
                                                if (!stringIsNullOrEmpty(areaCode)) {
                                                    areaCode = " (" + areaCode + ") ";
                                                } else {
                                                    areaCode = "";
                                                }
                                                String extension = phone.get("extension");
                                                if (!stringIsNullOrEmpty(extension)) {
                                                    extension = " x" + extension;
                                                } else {
                                                    extension = "";
                                                }
                                            %>
                                            <%=Encode.forHtml(String.valueOf(countryCode + areaCode + localNumber + extension))%>
                                            <%
                                                }
                                            %>

                                            <% }

                                            %>
                                        </div>
                                    </td>
                                </tr>
                                <% if (!"".equals(handler.getAttendingProviderName())) { %>
                                <tr>

                                    <td colspan="2">
                                        <div class="FieldData">
                                            <strong>Attending Provider:</strong>
                                        </div>
                                    </td>
                                </tr>
                                <tr>
                                    <td colspan="2">
                                        <div class="FieldData">
                                            <%=Encode.forHtml(handler.getAttendingProviderName())%>
                                        </div>
                                    </td>
                                </tr>
                                <% }%>
                                <% if (!"".equals(handler.getAdmittingProviderName())) { %>
                                <tr>

                                    <td colspan="2">
                                        <div class="FieldData">
                                            <strong>Admitting Provider:</strong>
                                        </div>
                                    </td>
                                </tr>
                                <tr>
                                    <td colspan="2">
                                        <div class="FieldData">
                                            <%=Encode.forHtml(handler.getAdmittingProviderName())%>
                                        </div>
                                    </td>
                                </tr>
                                <% }%>
                                <%
                                    String primaryFacility = handler.getPerformingFacilityName();
                                    String reportingFacility = handler.getReportingFacilityName();
                                    if (!stringIsNullOrEmpty(primaryFacility)) {
                                %>
                                <tr>

                                    <td colspan="2">
                                        <div class="FieldData">
                                            <strong>Primary <%=Encode.forHtml(String.valueOf((primaryFacility.equals(reportingFacility) ? "Reporting and " : "")))%>Performing
                                                Lab:</strong>
                                        </div>
                                    </td>
                                </tr>
                                <tr>
                                    <td colspan="2">
                                        <div class="FieldData">
                                            <%=Encode.forHtml(String.valueOf(handler.getPerformingFacilityName()))%>
                                            <%
                                                address = handler.getPerformingFacilityAddress();
                                                if (address != null && address.size() > 0) {
                                                    String streetAddress = getAddressField(address, "Street Address");
                                                    String otherDesignation = getAddressField(address, "Other Designation");
                                                    String postalCode = getAddressField(address, "Postal Code");
                                                    String city = getAddressField(address, "City");
                                                    String province = getAddressField(address, "Province");
                                                    String country = getAddressField(address, "Country");
                                            %>
                                            <br/>
                                            <strong>Address:</strong><br/>
                                            <%=Encode.forHtml(streetAddress)%><%=streetAddress.isEmpty() ? "" : "<br/>"%>
                                            <%=Encode.forHtml(otherDesignation)%><%=otherDesignation.isEmpty() ? "" : "<br/>"%>
                                            <%=Encode.forHtml(postalCode)%><%=postalCode.isEmpty() ? "" : "<br/>"%>
                                            <%=Encode.forHtml(city)%><%=city.isEmpty() || province.isEmpty() ? "" : ", "%><%=Encode.forHtml(province)%><%=city.isEmpty() && province.isEmpty() ? "" : "<br/>"%>
                                            <%=Encode.forHtml(country)%>
                                            <% } %>
                                        </div>
                                    </td>
                                </tr>
                                <% } %>

                                <%

                                    if (!stringIsNullOrEmpty(reportingFacility) && !reportingFacility.equals(primaryFacility)) {
                                %>
                                <tr>

                                    <td colspan="2">
                                        <div class="FieldData">
                                            <strong>Primary Reporting Lab:</strong>
                                        </div>
                                    </td>
                                </tr>
                                <tr>
                                    <td colspan="2">
                                        <div class="FieldData">
                                            <%=Encode.forHtml(String.valueOf(reportingFacility))%>
                                            <%
                                                address = handler.getReportingFacilityAddress();
                                                if (address != null && address.size() > 0) {
                                                    String streetAddress = getAddressField(address, "Street Address");
                                                    String otherDesignation = getAddressField(address, "Other Designation");
                                                    String postalCode = getAddressField(address, "Postal Code");
                                                    String city = getAddressField(address, "City");
                                                    String province = getAddressField(address, "Province");
                                                    String country = getAddressField(address, "Country");
                                            %>
                                            <br/>
                                            <strong>Address:</strong><br/>
                                            <%=Encode.forHtml(streetAddress)%><%=streetAddress.isEmpty() ? "" : "<br/>"%>
                                            <%=Encode.forHtml(otherDesignation)%><%=otherDesignation.isEmpty() ? "" : "<br/>"%>
                                            <%=Encode.forHtml(postalCode)%><%=postalCode.isEmpty() ? "" : "<br/>"%>
                                            <%=Encode.forHtml(city)%><%=city.isEmpty() || province.isEmpty() ? "" : ", "%><%=Encode.forHtml(province)%><%=city.isEmpty() && province.isEmpty() ? "" : "<br/>"%>
                                            <%=Encode.forHtml(country)%>
                                            <% } %>
                                        </div>
                                    </td>
                                </tr>
                                <% } %>
                            </table>
                        </td>
                    </tr>

                    <tr>
                        <td bgcolor="white" colspan="2">
                            <table width="100%" border="0" cellpadding="0" cellspacing="0" bordercolor="#CCCCCC">
                                <tr>
                                    <%-- <td bgcolor="white">
                            <div class="FieldData">
                                <strong><fmt:setBundle basename="oscarResources"/><fmt:message key="oscarMDS.segmentDisplay.formReportToClient"/>: </strong>
                                    <%=Encode.forHtml(String.valueOf(No admitting Doctor for CML messages))%>
                            </div>
                        </td> --%>
                                    <td bgcolor="white" align="right" colspan="2">
                                        <div class="FieldData">
                                            <strong><fmt:setBundle basename="oscarResources"/><fmt:message key="oscarMDS.segmentDisplay.formCCClient"/>: </strong>
                                            <%=Encode.forHtml(handler.getCCDocs())%>

                                        </div>
                                    </td>
                                </tr>
                            </table>
                        </td>
                    </tr>
                    <tr>
                        <td align="center" bgcolor="white" colspan="2">
                            <%
                                String[] multiID = multiLabId.split(",");
                                ReportStatus report;
                                boolean startFlag = false;
                                for (int j = multiID.length - 1; j >= 0; j--) {
                                    ackList = AcknowledgementData.getAcknowledgements(multiID[j]);
                                    if (multiID[j].equals(segmentID))
                                        startFlag = true;
                                    if (startFlag)
                                        if (ackList.size() > 0) {
                                            {
                            %>
                            <table width="100%" height="20" cellpadding="2" cellspacing="2">
                                <tr>
                                    <% if (multiID.length > 1) { %>
                                    <td align="center" bgcolor="white" width="20%" valign="top">
                                        <div class="FieldData">
                                            <b>Version:</b> v<%=Encode.forHtml(String.valueOf(j + 1))%>
                                        </div>
                                    </td>
                                    <td align="left" bgcolor="white" width="80%" valign="top">
                                            <% }else{ %>
                                    <td align="center" bgcolor="white">
                                        <% } %>
                                        <div class="FieldData">
                                            <!--center-->
                                            <% for (int i = 0; i < ackList.size(); i++) {
                                                report = (ReportStatus) ackList.get(i); %>
                                            <%=Encode.forHtml(String.valueOf(report.getProviderName()))%> :

                                            <% String ackStatus = report.getStatus();
                                                if (ackStatus.equals("A")) {
                                                    ackStatus = "Acknowledged";
                                                } else if (ackStatus.equals("F")) {
                                                    ackStatus = "Filed but not Acknowledged";
                                                } else {
                                                    ackStatus = "Not Acknowledged";
                                                }
                                            %>
                                            <font color="red"><%=Encode.forHtml(String.valueOf(ackStatus))%>
                                            </font>
                                            <% if (ackStatus.equals("Acknowledged")) { %>
                                            <%=Encode.forHtml(String.valueOf(report.getTimestamp()))%>,
                                            <% if (report.getComment() != null) {
                                                if (report.getComment().equals("")) {
                                                    out.print("no comment");
                                                } else {
                                                    out.print("comment : " + HtmlEncodingUtils.encodeCleanTextWithBreaks(report.getComment()));
                                                }
                                            } else {
                                                out.print("no comment");

                                            }

                                            %>
                                            <% } %>
                                            <br>
                                            <% }
                                                if (ackList.size() == 0) {
                                            %><font color="red">N/A</font><%
                                            }
                                        %>
                                            <!--/center-->
                                        </div>
                                    </td>
                                </tr>
                            </table>

                            <%
                                            }
                                        }
                                }
                            %>
                        </td>
                    </tr>
                    <tr>
                        <td bgcolor="white" colspan="2">
                            <table width="100%" border="0" cellpadding="0" cellspacing="0" bordercolor="#CCCCCC">
                                <tr>
                                    <td bgcolor="white">
                                        <div class="FieldData">
                                            <% if (handler.isReportBlocked()) { %>
                                            <%
                                                boolean hasBlockedTest = false;
                                                for (int i = 0; i < handler.getHeaders().size(); i++) {
                                                    int obr = handler.getMappedOBR(i);
                                                    if (handler.isOBRBlocked(obr)) {
                                                        hasBlockedTest = true;
                                                        break;
                                                    }
                                                }
                                                if (hasBlockedTest) {
                                            %>
                                            <span style="color:red; font-weight:bold">Do Not Disclose Without Explicit Patient Consent</span>
                                            <br/>
                                            <% }
                                            } %>

                                            <strong>Comments: </strong>
                                        </div>
                                    </td>
                                </tr>
                                <tr>
                                    <td bgcolor="white" align="left">
                                        <div class="FieldData" style="width:700px;">

                                            <% for (int i = 0, j = handler.getReportCommentCount(); i < j; i++) { %>
                                            <span style="margin-left:15px; width: 700px; word-wrap: break-word; font-family:'Courier New',Courier,monospace; white-space:pre-wrap;">
                                                    <%=i > 0 ? "<br/>" : ""%><%=HtmlEncodingUtils.encodeTextWithNewlineBreaks(handler.getReportComment(i))%>
                                                    </span>
                                            <span style="margin-left:15px; font-size:8px; color:#333333;">
                                                    <%=Encode.forHtml(String.valueOf(handler.getReportSourceOrganization(i)))%>
                                                    </span>
                                            <% } %>
                                        </div>
                                    </td>
                                </tr>
                            </table>
                        </td>
                    </tr>
                </table>


                <% int i = 0;

                    int obx = 0;
                    int l = 0;
                    int linenum = 0;
                    String highlight = "#E0E0FF";
                    ArrayList headers = handler.getHeaders();
                    int OBRCount = handler.getOBRCount();
                    String category = "";
                    String newCategory = "";

                    int obr;

                    for (i = 0; i < headers.size(); i++) {
                        obr = handler.getMappedOBR(i);
                        linenum = obr + 1;
                        if (handler.isChildOBR(linenum)) {
                            continue;
                        }
                %>
                <table style="page-break-inside:avoid;" bgcolor="#003399" border="0" cellpadding="0" cellspacing="0"
                       width="100%">
                    <%
                        newCategory = handler.getOBRCategory(obr);
                        if (!category.equals(newCategory)) {
                            if (i > 0) {
                    %>
                    <tr>
                        <td colspan="4" height="7">&nbsp;</td>
                    </tr>
                    <%
                        }
                    %>

                    <tr>
                        <td colspan="7" align="center" bgcolor="#FFCC00"><span
                                style="font-size: large;"><%=Encode.forHtml(String.valueOf(newCategory))%></span>
                        <td>
                    </tr>
                    <%
                        }
                        category = newCategory;
                    %>
                    <tr>
                        <td colspan="4" height="7">&nbsp;</td>
                    </tr>
                    <tr>
                        <td bgcolor="#FFCC00" width="300" valign="top">
                            <div class="Title2">
                                <%=Encode.forHtml(String.valueOf(headers.get(obr)))%><% if (!handler.getObrStatusRedText(obr).equals("")) { %><span style="color:#CC0000;">&nbsp;<%=Encode.forHtml(String.valueOf(handler.getObrStatusRedText(obr)))%></span><% } %><% if (handler.isTestRequestReplaced(obr)) { %><span style="color:#CC0000;">&nbsp;(amended)</span><br/><span style="color:#CC0000; font-size:8px;">This test request and associated results are a replacement of previously reported results.</span><% } %>
                                <%
                                    String poc = handler.getPointOfCare(obr);
                                    if (!stringIsNullOrEmpty(poc)) {
                                %>
                                <br/>
                                <span style="font-size:8px; color:#333333;">(test performed at point of care)</span>
                                <% } %>
                                <%
                                    boolean blocked = handler.isOBRBlocked(obr);
                                    if (blocked) {
                                %>
                                <span style="font-size:8px; color:red;">(Do Not Disclose Without Explicit Patient Consent)</span>
                                <% } %>
                            </div>
                        </td>
                        <%--<td align="right" bgcolor="#FFCC00" width="100">&nbsp;</td>--%>
                        <td bgcolor="#FFCC00" width="500">
                            <div class="Title2">
                                <table>
                                    <% if (!handler.getObrSpecimenSource(obr).equals("")) { %>
                                    <tr>
                                        <td> Specimen Type:</td>
                                        <td><%=Encode.forHtml(String.valueOf(handler.getObrSpecimenSource(obr)))%>
                                        </td>
                                    </tr>
                                    <% } %>
                                    <% if (!handler.getSiteModifier(obr).equals("")) { %>
                                    <tr>
                                        <td> Site Modifier:</td>
                                        <td><%=Encode.forHtml(String.valueOf(handler.getSiteModifier(obr)))%>
                                        </td>
                                    </tr>
                                    <% } %>
                                    <tr>
                                        <td> Request Status:</td>
                                        <td><%=Encode.forHtml(String.valueOf(handler.getObrStatus(obr)))%>
                                        </td>
                                    </tr>
                                </table>

                            </div>
                        </td>
                        <td width="9">&nbsp;</td>
                        <td width="*">&nbsp;</td>
                    </tr>
                    <tr>
                        <%--

                          Collection Date/Time
                          Specimen Collected By
                          Collection Volume
                          No. of Sample Containers


                         --%>
                        <%
                            HashMap<String, String> parameters = new HashMap<String, String>();

                            String collectionDateTime = handler.getCollectionDateTime(obr);
                            String specimenCollectedBy = handler.getSpecimenCollectedBy(obr);
                            String collectionVolume = handler.getCollectionVolume(obr);
                            String noOfSampleContainers = handler.getNoOfSampleContainers(obr);

                            if (!stringIsNullOrEmpty(collectionDateTime)) {
                                parameters.put("Collection Date/Time", collectionDateTime);
                            }

                            if (!stringIsNullOrEmpty(specimenCollectedBy)) {
                                parameters.put("Specimen Collected By", specimenCollectedBy);
                            }

                            if (!stringIsNullOrEmpty(collectionVolume)) {
                                parameters.put("Collection Volume", collectionVolume);
                            }

                            if (!stringIsNullOrEmpty(noOfSampleContainers)) {
                                parameters.put("No. of Sample Containers", noOfSampleContainers);
                            }

                            for (String key : parameters.keySet()) {

                            }
                        %>
                        <td bgcolor="#FFCC00" colspan="2">
                            <table width="100%">
                                <tr><% if (!stringIsNullOrEmpty(collectionDateTime)) { %>
                                    <th width="50%"> Collection Date/Time</th>
                                    <% } %><% if (!stringIsNullOrEmpty(specimenCollectedBy)) { %>
                                    <th width="50%">Specimen Collected By</th>
                                    <% } %></tr>
                                <tr><% if (!stringIsNullOrEmpty(collectionDateTime)) { %>
                                    <td align="center"><%=Encode.forHtml(String.valueOf(collectionDateTime))%>
                                    </td>
                                    <% } %><% if (!stringIsNullOrEmpty(specimenCollectedBy)) { %>
                                    <td align="center"><%=Encode.forHtml(String.valueOf(specimenCollectedBy))%>
                                    </td>
                                    <% } %></tr>
                                <tr><% if (!stringIsNullOrEmpty(collectionVolume)) { %>
                                    <th> Collection Volume</th>
                                    <% } %><% if (!stringIsNullOrEmpty(noOfSampleContainers)) { %>
                                    <th>No. of Sample Containers</th>
                                    <% } %></tr>
                                <tr><% if (!stringIsNullOrEmpty(collectionVolume)) { %>
                                    <td align="center"><%=Encode.forHtml(String.valueOf(collectionVolume))%>
                                    </td>
                                    <% } %><% if (!stringIsNullOrEmpty(noOfSampleContainers)) { %>
                                    <td align="center"><%=Encode.forHtml(String.valueOf(noOfSampleContainers))%>
                                    </td>
                                    <% } %></tr>
                            </table>

                        </td>
                        <td width="9">&nbsp;</td>
                        <td width="*">&nbsp;</td>
                    </tr>
                    <%
                        // CT "Sequence of Data Display" 2.0: the collector's comment is the last
                        // item of the specimen block — render it here (in the specimen header
                        // table) rather than at the top of the results table below.
                        String collectorsComment = handler.getCollectorsComment(obr);
                        if (collectorsComment != null && !collectorsComment.equals("")) {
                    %>
                    <tr>
                        <td bgcolor="#FFCC00" colspan="2">
                            <div class="FieldData">
                                <strong>Collector's Comment:</strong> <span style="font-family:'Courier New',Courier,monospace; white-space:pre-wrap;"><%=Hl7FormattedText.toHtml(collectorsComment)%></span>
                                <span style="margin-left:15px;font-size:8px; color:#333333;"><%=HtmlEncodingUtils.encodeCleanTextWithBreaks(String.valueOf(handler.getCollectorsCommentSourceOrganization(obr)))%></span>
                            </div>
                        </td>
                    </tr>
                    <%
                        }
                        // Diagnosis (CT seq 5.0) and the Performing Lab exception (8.0) used to
                        // render here in the specimen header table; they now render in the results
                        // table immediately before the result rows, to follow the spec sequence.
                    %>
                </table>

                <table width="100%" border="0" cellspacing="0" cellpadding="2" bgcolor="#CCCCFF" bordercolor="#9966FF"
                       bordercolordark="#bfcbe3" name="tblDiscs" id="tblDiscs">
                    <tr class="Field2">
                        <td width="25%" align="middle" valign="bottom" class="Cell"><fmt:setBundle basename="oscarResources"/><fmt:message key="oscarMDS.segmentDisplay.formTestName"/></td>
                        <td width="15%" align="middle" valign="bottom" class="Cell"><fmt:setBundle basename="oscarResources"/><fmt:message key="oscarMDS.segmentDisplay.formResult"/></td>
                        <td width="5%" align="middle" valign="bottom" class="Cell"><fmt:setBundle basename="oscarResources"/><fmt:message key="oscarMDS.segmentDisplay.formAbn"/></td>
                        <td width="15%" align="middle" valign="bottom" class="Cell"><fmt:setBundle basename="oscarResources"/><fmt:message key="oscarMDS.segmentDisplay.formReferenceRange"/></td>
                        <td width="10%" align="middle" valign="bottom" class="Cell"><fmt:setBundle basename="oscarResources"/><fmt:message key="oscarMDS.segmentDisplay.formUnits"/></td>
                        <td width="15%" align="middle" valign="bottom" class="Cell">
                            <%--
                            <fmt:setBundle basename="oscarResources"/><fmt:message key="oscarMDS.segmentDisplay.formDateTimeCompleted"/>
                            --%>
                        </td>
                        <td width="6%" align="middle" valign="bottom" class="Cell"><fmt:setBundle basename="oscarResources"/><fmt:message key="oscarMDS.segmentDisplay.formNew"/></td>
                    </tr>

                    <%


                        boolean obrFlag = false;
                        int obxCount = handler.getOBXCount(obr);

                        if (handler.getObservationHeader(obr, 0).equals(headers.get(obr))) {
                            int cc = handler.getOBRCommentCount(obr);
                            for (int comment = 0; comment < cc; comment++) {
                                // the obrName should only be set if it has not been
                                // set already which will only have occured if the
                                // obx name is "" or if it is the same as the obr name
                                String obxNN = handler.getOBXName(obr, 0);
                                if (!obrFlag && obxNN.equals("")) {%>
                    <tr bgcolor="<%=Encode.forHtmlAttribute(String.valueOf((linenum % 2 == 1 ? highlight : "")))%>">
                        <td valign="top" align="left"><%=Encode.forHtml(String.valueOf(handler.getOBRName(comment)))%>
                        </td>
                        <td valign="top" align="left"><%=Encode.forHtml(String.valueOf(handler.getObrSpecimenSource(comment)))%>
                        </td>
                        <td colspan="5">&nbsp;</td>
                    </tr>
                    <%
                            obrFlag = true;
                        }

                        String obrComment = handler.getOBRComment(obr, comment);
                        String sourceOrg = handler.getOBRSourceOrganization(obr, comment);
                    %>
                    <tr bgcolor="<%=Encode.forHtmlAttribute(String.valueOf((linenum % 2 == 1 ? highlight : "")))%>" class="NormalRes">
                        <td valign="top" align="left" colspan="7">
                            <div style="margin-left:15px;width: 700px;">
                                <span style="font-family:'Courier New',Courier,monospace; white-space:pre-wrap;"><%=HtmlEncodingUtils.encodeTextWithNewlineBreaks(String.valueOf(obrComment))%></span>
                                <span style="margin-left:15px;font-size:8px; color:#333333;"><%=Encode.forHtml(String.valueOf(sourceOrg))%></span>
                            </div>
                        </td>
                    </tr>
                    <%

                            }//end for k=0
                        }//end if handler.getObservation..

                        // CT "Sequence of Data Display": Diagnosis (5.0) then the Performing Lab
                        // exception (8.0) render here — after the test-request name/notes and
                        // immediately before the result rows — to follow the spec display sequence.
                        String seqDiagnosis = handler.getDiagnosis(obr);
                        if (!stringIsNullOrEmpty(seqDiagnosis)) {
                    %>
                    <tr bgcolor="<%=Encode.forHtmlAttribute(String.valueOf((linenum % 2 == 1 ? highlight : "")))%>" class="NormalRes">
                        <td colspan="7">
                            <div class="FieldData"><strong>Diagnosis:</strong><br/><%=Encode.forHtml(String.valueOf(seqDiagnosis))%></div>
                        </td>
                    </tr>
                    <%
                        }
                        String seqPerformingFacility = handler.getOBRPerformingFacilityName(obr);
                        if (!primaryFacility.equals(seqPerformingFacility) && !stringIsNullOrEmpty(seqPerformingFacility)) {
                            HashMap<String, String> seqPlAddress = handler.getPerformingFacilityAddress(obr);
                            StringBuilder seqPlAddr = new StringBuilder();
                            if (seqPlAddress != null && seqPlAddress.size() > 0) {
                                String[] seqParts = {
                                        getAddressField(seqPlAddress, "Street Address"),
                                        getAddressField(seqPlAddress, "Other Designation"),
                                        getAddressField(seqPlAddress, "City"),
                                        getAddressField(seqPlAddress, "Province"),
                                        getAddressField(seqPlAddress, "Postal Code"),
                                        getAddressField(seqPlAddress, "Country")
                                };
                                for (String seqP : seqParts) {
                                    if (!seqP.isEmpty()) {
                                        if (seqPlAddr.length() > 0) seqPlAddr.append(", ");
                                        seqPlAddr.append(seqP);
                                    }
                                }
                            }
                    %>
                    <tr bgcolor="<%=Encode.forHtmlAttribute(String.valueOf((linenum % 2 == 1 ? highlight : "")))%>" class="NormalRes">
                        <td colspan="7">
                            <div class="FieldData"><strong>Performing Lab:</strong> <%=Encode.forHtml(String.valueOf(seqPerformingFacility))%><%=seqPlAddr.length() == 0 ? "" : " - "%><%=Encode.forHtml(seqPlAddr.toString())%></div>
                        </td>
                    </tr>
                    <%
                        }
                        for (int k = 0; k < obxCount; k++) {
                            obx = handler.getMappedOBX(obr, k);
                            String obxName = handler.getOBXName(obr, obx);
                            boolean b1 = false, b2 = false, b3 = false;

                            boolean fail = true;
                            try {
                                b1 = !handler.getOBXResultStatus(obr, obx).equals("DNS");
                                b2 = !obxName.equals("");
                                String currheader = (String) headers.get(obr);
                                String obsHeader = handler.getObservationHeader(obr, obx);
                                b3 = handler.getObservationHeader(obr, obx).equals(headers.get(obr));
                                fail = false;


                            } catch (Exception e) {
                                //logger.info("ERROR :"+e);
                            }


                            if (!fail && b1 && b2 && b3) { // <<--  DNS only needed for MDS messages
                                String obrName = handler.getOBRName(obr);
                                b1 = !obrFlag && !obrName.equals("");
                                b2 = !(obxName.contains(obrName));
                                b3 = obxCount < 2;
                                if (b1 && b2 && b3) {
                    %>
                    <%--
                    <tr bgcolor="<%=Encode.forHtmlAttribute(String.valueOf((linenum % 2 == 1 ? highlight : "")))%>" >
                        <td valign="top" align="left"><%=Encode.forHtml(String.valueOf(obrName))%></td>
                        <td colspan="6">&nbsp;</td>
                    </tr>
                     --%>
                    <%
                            obrFlag = true;

                        }

                        String status = handler.getOBXResultStatus(obr, obx).trim();
                        // statusMsg is built as a pre-encoded HTML fragment: non-final result
                        // statuses (invalid/amended/preliminary/could-not-obtain/not-performed)
                        // display in red per CT 12.8.x. Final ('F') and ancillary ('Z') stay plain.
                        String statusMsg = "";
                        try {
                            char st = handler.getOBXResultStatus(obr, obx).charAt(0);
                            String statusText = handler.getTestResultStatusMessage(st);
                            if (!statusText.isEmpty() && st != 'F' && st != 'Z') {
                                statusMsg = "<span style=\"color:#CC0000\">" + Encode.forHtml(statusText) + "</span>";
                            } else {
                                statusMsg = Encode.forHtml(statusText);
                            }
                        } catch (Exception e) {
                            statusMsg = "";
                        }
                        boolean strikeout = status != null && status.startsWith("W");
                        // obxDisplayHtml is a pre-encoded safe HTML
                        // fragment from buildObxDisplayHtml. The u/s styling tags are
                        // template literals (browser interprets them); the obxName and
                        // abnormalNature values are HTML-encoded inside the helper.
                        // Render sites emit it raw with no Encode wrap.
                        String abnormalNatureRaw = handler.getNatureOfAbnormalTest(obr, obx);
                        String obxDisplayHtml = buildObxDisplayHtml(strikeout, obxName, abnormalNatureRaw);
                        // CT 12.8.x [R,P]: red parenthetical (e.g. "(preliminary)") adjacent to the
                        // result name for non-final statuses. obxDisplayHtml flows to every value-type
                        // render branch, so appending here covers them all.
                        String obxStatusRedText = handler.getTestResultStatusRedText(status.isEmpty() ? ' ' : status.charAt(0));
                        if (!obxStatusRedText.isEmpty()) {
                            obxDisplayHtml = obxDisplayHtml + " <span style=\"color:#CC0000\">" + Encode.forHtml(obxStatusRedText) + "</span>";
                        }

                        String lineClass = "NormalRes";
                        String abnormal = handler.getOBXAbnormalFlag(obr, obx);
                        if (abnormal != null && abnormal.startsWith("L")) {
                            lineClass = "HiLoRes";
                        } else if (abnormal != null && (abnormal.equals("A") || abnormal.startsWith("H") || handler.isOBXAbnormal(obr, obx))) {
                            lineClass = "AbnormalRes";
                        }
                        String obxValueType = handler.getOBXValueType(obr, obx).trim();

                        if (obxValueType.equals("ST") && handler.renderAsFT(obr, obx)) {
                            obxValueType = "FT";
                        } else if (obxValueType.equals("TX") && handler.renderAsNM(obr, obx)) {
                            obxValueType = "NM";
                        } else if (obxValueType.equals("FT") && handler.renderAsNM(obr, obx)) {
                            obxValueType = "NM";
                        }

                        if (obxValueType.equals("NM")        // Numeric
                                || obxValueType.equals("ST")) { // String Data
                            if (handler.isAncillary(obr, obx)) {
                    %>
                    <%-- CT 11.5-11.9: ancillary order information (OBX.11="Z") rendered as
                         labelled fields rather than in the tabular result columns. --%>
                    <tr bgcolor="<%=Encode.forHtmlAttribute(String.valueOf((linenum % 2 == 1 ? highlight : "")))%>" class="<%=Encode.forHtmlAttribute(String.valueOf(lineClass))%>">
                        <td colspan="7" style="padding-left:15px;">
                            <strong>Patient Observation:</strong> <%=obxDisplayHtml%><br/>
                            <strong>Result:</strong> <%=strikeOutInvalidContent(handler.getOBXResult(obr, obx), status)%>
                            <% if (!handler.getOBXAbnormalFlag(obr, obx).trim().isEmpty()) { %> &nbsp; <strong>Flag:</strong> <%=strikeOutInvalidContent(handler.getOBXAbnormalFlag(obr, obx), status)%><% } %>
                            <% if (!handler.getOBXReferenceRange(obr, obx).trim().isEmpty()) { %> &nbsp; <strong>Reference Range:</strong> <%=strikeOutInvalidContent(handler.getOBXReferenceRange(obr, obx), status)%><% } %>
                            <% if (!Hl7FormattedText.toPlainText(handler.getOBXUnits(obr, obx)).trim().isEmpty()) { %> &nbsp; <strong>Units:</strong> <%=strikeOutInvalidContent(Hl7FormattedText.toPlainText(handler.getOBXUnits(obr, obx)), status)%><% } %>
                            &nbsp; <%=statusMsg%>
                        </td>
                    </tr>
                    <% } else { %>
                    <tr bgcolor="<%=Encode.forHtmlAttribute(String.valueOf((linenum % 2 == 1 ? highlight : "")))%>" class="<%=Encode.forHtmlAttribute(String.valueOf(lineClass))%>">
                        <td valign="top" align="leftZOR"><%= obrFlag ? "&nbsp; &nbsp; &nbsp;" : "&nbsp;" %><a
                                href="javascript:popupStart('660','900','${pageContext.request.contextPath}/lab/CA/ON/labValues.jsp?testName=<%=Encode.forUriComponent(String.valueOf(obxName))%>&demo=<%=Encode.forUriComponent(String.valueOf(demographicID))%>&labType=HL7&identifier=<%=Encode.forUriComponent(String.valueOf(handler.getOBXIdentifier(obr, obx)))%>')"><%=obxDisplayHtml%>
                        </a></td>
                        <td align="right"><%=strikeOutInvalidContent(handler.getOBXResult(obr, obx), status)%>
                        </td>
                        <td align="center">
                            <%=strikeOutInvalidContent(handler.getOBXAbnormalFlag(obr, obx), status)%>
                        </td>
                        <td align="left"><%=strikeOutInvalidContent(handler.getOBXReferenceRange(obr, obx), status)%>
                        </td>
                        <td align="left"><%=strikeOutInvalidContent(Hl7FormattedText.toPlainText(handler.getOBXUnits(obr, obx)), status)%>
                        </td>
                        <td align="center">
                            <%-- strikeOutInvalidContent(handler.getTimeStamp(obr, obx), status) --%>
                        </td>
                        <td align="center"><%=statusMsg%>
                        </td>
                    </tr>
                    <% } %>
                    <%
                    } else if (obxValueType.equals("SN")) { // or Structured Numeric
                    %>
                    <tr bgcolor="<%=Encode.forHtmlAttribute(String.valueOf((linenum % 2 == 1 ? highlight : "")))%>" class="<%=Encode.forHtmlAttribute(String.valueOf(lineClass))%>">
                        <td valign="top" align="leftZOR"><%= obrFlag ? "&nbsp; &nbsp; &nbsp;" : "&nbsp;" %><a
                                href="javascript:popupStart('660','900','${pageContext.request.contextPath}/lab/CA/ON/labValues.jsp?testName=<%=Encode.forUriComponent(String.valueOf(obxName))%>&demo=<%=Encode.forUriComponent(String.valueOf(demographicID))%>&labType=HL7&identifier=<%=Encode.forUriComponent(String.valueOf(handler.getOBXIdentifier(obr, obx)))%>')"><%=obxDisplayHtml%>
                        </a></td>
                        <td align="right"><%=strikeOutInvalidContent(handler.getOBXSNResult(obr, obx), status)%>
                        </td>
                        <td align="center">
                            <%=strikeOutInvalidContent(handler.getOBXAbnormalFlag(obr, obx), status)%>
                        </td>
                        <td align="left"><%=strikeOutInvalidContent(handler.getOBXReferenceRange(obr, obx), status)%>
                        </td>
                        <td align="left"><%=strikeOutInvalidContent(handler.getOBXUnits(obr, obx), status)%>
                        </td>
                        <td align="center"><%-- strikeOutInvalidContent(handler.getTimeStamp(obr, obx), status) --%></td>
                        <td align="center"><%=statusMsg%>
                        </td>
                    </tr>
                    <%
                    } else if (obxValueType.equals("TX") // Text Data (Display)
                            || obxValueType.equals("FT")) {  // Formatted Text (Display)
                    %>
                    <tr bgcolor="<%=Encode.forHtmlAttribute(String.valueOf((linenum % 2 == 1 ? highlight : "")))%>" class="<%=Encode.forHtmlAttribute(String.valueOf(lineClass))%>">
                        <td align="left" colspan="7"><b><%=obxDisplayHtml%>
                        </b></td>
                    </tr>
                    <tr bgcolor="<%=Encode.forHtmlAttribute(String.valueOf((linenum % 2 == 1 ? highlight : "")))%>" class="<%=Encode.forHtmlAttribute(String.valueOf(lineClass))%>">
                        <%-- CT 13.3.3: full-width text rendered in a fixed-width font with
                             whitespace preserved so the lab's interpretive layout survives. --%>
                        <td align="left" colspan="6" style="font-family:'Courier New',Courier,monospace; white-space:pre-wrap;">
                            <%-- CT 13.3.x: interpret FT/TX formatting tags (highlight \H\, centre \.ce\)
                                 as safe HTML rather than flattening them to plain text. --%>
                            <%=strikeOutInvalidHtml(Hl7FormattedText.toHtml(handler.getOBXResult(obr, obx)), status)%>
                            </td>
                        <td align="center"><%=statusMsg%>
                        </td>
                    </tr>
                    <%

                    } else if (obxValueType.equals("TM")) { // Time
                    %>
                    <tr bgcolor="<%=Encode.forHtmlAttribute(String.valueOf((linenum % 2 == 1 ? highlight : "")))%>" class="<%=Encode.forHtmlAttribute(String.valueOf(lineClass))%>">
                        <td valign="top" align="leftZOR"><%= obrFlag ? "&nbsp; &nbsp; &nbsp;" : "&nbsp;" %><a
                                href="javascript:popupStart('660','900','${pageContext.request.contextPath}/lab/CA/ON/labValues.jsp?testName=<%=Encode.forUriComponent(String.valueOf(obxName))%>&demo=<%=Encode.forUriComponent(String.valueOf(demographicID))%>&labType=HL7&identifier=<%=Encode.forUriComponent(String.valueOf(handler.getOBXIdentifier(obr, obx)))%>')"><%=obxDisplayHtml%>
                        </a></td>
                        <td align="right"><%=strikeOutInvalidContent(handler.getOBXTMResult(obr, obx), status)%>
                        </td>
                        <td align="center" colspan="4"></td>
                        <td align="center"><%=statusMsg%>
                        </td>
                    </tr>
                    <%
                    } else if (obxValueType.equals("DT")) { // Date
                    %>
                    <tr bgcolor="<%=Encode.forHtmlAttribute(String.valueOf((linenum % 2 == 1 ? highlight : "")))%>" class="<%=Encode.forHtmlAttribute(String.valueOf(lineClass))%>">
                        <td valign="top" align="leftZOR"><%= obrFlag ? "&nbsp; &nbsp; &nbsp;" : "&nbsp;" %><a
                                href="javascript:popupStart('660','900','${pageContext.request.contextPath}/lab/CA/ON/labValues.jsp?testName=<%=Encode.forUriComponent(String.valueOf(obxName))%>&demo=<%=Encode.forUriComponent(String.valueOf(demographicID))%>&labType=HL7&identifier=<%=Encode.forUriComponent(String.valueOf(handler.getOBXIdentifier(obr, obx)))%>')"><%=obxDisplayHtml%>
                        </a></td>
                        <td align="right"><%=strikeOutInvalidContent(handler.getOBXDTResult(obr, obx), status)%>
                        </td>
                        <td align="center" colspan="4"></td>
                        <td align="center"><%=statusMsg%>
                        </td>
                    </tr>
                    <%
                    } else if (obxValueType.equals("TS")) { // Time Stamp (Date & Time)
                    %>
                    <tr bgcolor="<%=Encode.forHtmlAttribute(String.valueOf((linenum % 2 == 1 ? highlight : "")))%>" class="<%=Encode.forHtmlAttribute(String.valueOf(lineClass))%>">
                        <td valign="top" align="leftZOR"><%= obrFlag ? "&nbsp; &nbsp; &nbsp;" : "&nbsp;" %><a
                                href="javascript:popupStart('660','900','${pageContext.request.contextPath}/lab/CA/ON/labValues.jsp?testName=<%=Encode.forUriComponent(String.valueOf(obxName))%>&demo=<%=Encode.forUriComponent(String.valueOf(demographicID))%>&labType=HL7&identifier=<%=Encode.forUriComponent(String.valueOf(handler.getOBXIdentifier(obr, obx)))%>')"><%=obxDisplayHtml%>
                        </a></td>
                        <td align="right"><%=strikeOutInvalidContent(handler.getOBXTSResult(obr, obx), status)%>
                        </td>
                        <td align="center" colspan="4"></td>
                        <td align="center"><%=statusMsg%>
                        </td>
                    </tr>
                    <%
                    } else if (obxValueType.equals("ED")) { // Encapsulated Data
                    %>
                    <tr bgcolor="<%=Encode.forHtmlAttribute(String.valueOf((linenum % 2 == 1 ? highlight : "")))%>" class="<%=Encode.forHtmlAttribute(String.valueOf(lineClass))%>">
                        <td colspan="7" valign="top"
                            align="leftZOR"><%= obrFlag ? "&nbsp; &nbsp; &nbsp;" : "&nbsp;" %><a
                                href="javascript:popupStart('660','900','${pageContext.request.contextPath}/lab/CA/ON/labValues.jsp?testName=<%=Encode.forUriComponent(String.valueOf(obxName))%>&demo=<%=Encode.forUriComponent(String.valueOf(demographicID))%>&labType=HL7&identifier=<%=Encode.forUriComponent(String.valueOf(handler.getOBXIdentifier(obr, obx)))%>')"><%=obxDisplayHtml%>
                        </a></td>
                    </tr>
                    <tr bgcolor="<%=Encode.forHtmlAttribute(String.valueOf((linenum % 2 == 1 ? highlight : "")))%>" class="<%=Encode.forHtmlAttribute(String.valueOf(lineClass))%>">
                        <%if (!preview) { %>
                        <td colspan="4" valign="left"><a
                                href="PrintOLIS.do?segmentID=<%=Encode.forUriComponent(String.valueOf(segmentID))%>&obr=<%=Encode.forUriComponent(String.valueOf(obr))%>&obx=<%=Encode.forUriComponent(String.valueOf(obx))%>"
                                style="margin-left: 30px;">Click to view attachment.</a>
                                <% } else { %>
                        <td colspan="4" valign="left"><a
                                href="PrintOLIS.do?uuid=<%=Encode.forUriComponent(Misc.getStr(request.getParameter("uuid"), ""))%>&obr=<%=Encode.forUriComponent(String.valueOf(obr))%>&obx=<%=Encode.forUriComponent(String.valueOf(obx))%>"
                                style="margin-left: 30px;">Click to view attachment.</a>
                            <% } %>
                        </td>
                        <td align="left"
                            colspan="2"><%=strikeOutInvalidContent(handler.getOBXUnits(obr, obx), status)%>
                        </td>
                        <td align="center"><%=statusMsg%>
                        </td>
                    </tr>
                    <%
                    } else if (obxValueType.equals("CE")) { // Coded Entry

                    %>
                    <tr bgcolor="<%=Encode.forHtmlAttribute(String.valueOf((linenum % 2 == 1 ? highlight : "")))%>" class="<%=Encode.forHtmlAttribute(String.valueOf(lineClass))%>">
                        <td colspan="7" valign="top"
                            align="leftZOR"><%= obrFlag ? "&nbsp; &nbsp; &nbsp;" : "&nbsp;" %><a
                                href="javascript:popupStart('660','900','${pageContext.request.contextPath}/lab/CA/ON/labValues.jsp?testName=<%=Encode.forUriComponent(String.valueOf(obxName))%>&demo=<%=Encode.forUriComponent(String.valueOf(demographicID))%>&labType=HL7&identifier=<%=Encode.forUriComponent(String.valueOf(handler.getOBXIdentifier(obr, obx)))%>')"><%=obxDisplayHtml%>
                        </a></td>
                    </tr>
                    <tr bgcolor="<%=Encode.forHtmlAttribute(String.valueOf((linenum % 2 == 1 ? highlight : "")))%>" class="<%=Encode.forHtmlAttribute(String.valueOf(lineClass))%>">
                        <td colspan="6" valign="left"><span
                                style="margin-left:15px;"><%=Encode.forHtml(String.valueOf(handler.getOBXCEName(obr, obx)))%></span></td>
                        <td align="center"><%=statusMsg%>
                        </td>
                    </tr>
                    <%
                        if (handler.isStatusFinal(handler.getOBXResultStatus(obr, obx).charAt(0))) {
                            String parentId = handler.getOBXCEParentId(obr, obx);
                            if (!stringIsNullOrEmpty(parentId)) {
                    %>
                    <tr bgcolor="<%=Encode.forHtmlAttribute(String.valueOf((linenum % 2 == 1 ? highlight : "")))%>" class="<%=Encode.forHtmlAttribute(String.valueOf(lineClass))%>">
                        <td colspan="7" align="center">
                            <table style="border: 1px solid black; margin-left 30px;">
                                <tr>
                                    <th>Agent</th>
                                    <th>Susceptibility</th>
                                </tr>
                                <%

                                    int childOBR = handler.getChildOBR(parentId) - 1;
                                    if (childOBR != -1) {
                                        // Iterate the child results in the OLIS-mandated sort order (CV06)
                                        // rather than raw message order.
                                        for (ca.openosp.openo.olis.model.OlisLabChildResultSortable child : handler.getChildObrResults(childOBR)) {
                                            String ceStatus = child.getStatus() != null ? child.getStatus().trim() : "";
                                            String ceName = child.getName();
                                            String ceSense = child.getSensitivity();
                                %>
                                <tr>
                                    <td><%=strikeOutInvalidContent(ceName, ceStatus)%>
                                    </td>
                                    <td align="center"><%=strikeOutInvalidContent(ceSense, ceStatus)%>
                                    </td>
                                </tr>
                                <%
                                        }
                                    }
                                %>
                            </table>
                        </td>
                    </tr>
                    <% if (category.toUpperCase().trim().equals("MICROBIOLOGY")) {%>
                    <tr bgcolor="<%=Encode.forHtmlAttribute(String.valueOf((linenum % 2 == 1 ? highlight : "")))%>" class="<%=Encode.forHtmlAttribute(String.valueOf(lineClass))%>">
                        <td align="center" colspan="7">
                            S=Susceptible &nbsp; R=Resistant &nbsp; I=Intermediate &nbsp; MS=Moderately Susceptible &nbsp; NI=No Interpretation &nbsp; NS=Non Susceptible &nbsp; S-DD=Susceptible Dose Dependent &nbsp; VS=Very Susceptible

                        </td>
                    </tr>
                    <%
                                }
                            }
                        }
                    } else {
                    %>
                    <tr bgcolor="<%=Encode.forHtmlAttribute(String.valueOf((linenum % 2 == 1 ? highlight : "")))%>" class="<%=Encode.forHtmlAttribute(String.valueOf(lineClass))%>">
                        <td valign="top" align="leftZOR"><%= obrFlag ? "&nbsp; &nbsp; &nbsp;" : "&nbsp;" %><a
                                href="javascript:popupStart('660','900','${pageContext.request.contextPath}/lab/CA/ON/labValues.jsp?testName=<%=Encode.forUriComponent(String.valueOf(obxName))%>&demo=<%=Encode.forUriComponent(String.valueOf(demographicID))%>&labType=HL7&identifier=<%=Encode.forUriComponent(String.valueOf(handler.getOBXIdentifier(obr, obx)))%>')"><%=obxDisplayHtml%>
                        </a></td>
                        <td align="right"><%=strikeOutInvalidContent(handler.getOBXResult(obr, obx), status)%>
                        </td>
                        <td align="center">
                            <%=strikeOutInvalidContent(handler.getOBXAbnormalFlag(obr, obx), status)%>
                        </td>
                        <td align="left"><%=strikeOutInvalidContent(handler.getOBXReferenceRange(obr, obx), status)%>
                        </td>
                        <td align="left"><%=strikeOutInvalidContent(handler.getOBXUnits(obr, obx), status)%>
                        </td>
                        <td align="center"><%-- strikeOutInvalidContent(handler.getTimeStamp(obr, obx), status) --%></td>
                        <td align="center"><%=statusMsg%>
                        </td>
                        <%--
                        <td align="center"><%=Encode.forHtml(String.valueOf(handler.getOBXValueType(j, k)))%></td>
                         --%>
                    </tr>
                    <%
                        }
                        String obsMethod = handler.getOBXObservationMethod(obr, obx);
                        if (obsMethod != null && (obsMethod = obsMethod.trim()).length() > 0) {
                    %>
                    <tr bgcolor="<%=Encode.forHtmlAttribute(String.valueOf((linenum % 2 == 1 ? highlight : "")))%>" class="NormalRes">
                        <td valign="top" align="left" colspan="7"><span
                                style="margin-left:15px;">Observation Method: <%=Encode.forHtml(String.valueOf(obsMethod))%></span></td>
                    </tr>
                    <%
                        }
                        String obsDate = handler.getOBXObservationDate(obr, obx);
                        if (obsDate != null && (obsDate = obsDate.trim()).length() > 0) {
                    %>
                    <tr bgcolor="<%=Encode.forHtmlAttribute(String.valueOf((linenum % 2 == 1 ? highlight : "")))%>" class="NormalRes">
                        <td valign="top" align="left" colspan="7"><span
                                style="margin-left:15px;">Observation Date/Time: <%=Encode.forHtml(String.valueOf(obsDate))%></span></td>
                    </tr>
                    <%
                        }
                        for (l = 0; l < handler.getOBXCommentCount(obr, obx); l++) {%>
                    <tr bgcolor="<%=Encode.forHtmlAttribute(String.valueOf((linenum % 2 == 1 ? highlight : "")))%>" class="NormalRes">
                        <td valign="top" align="left" colspan="7" style="font-family:courier;">
                            <div style="width:700px">
                                <span style="white-space:pre-wrap;"><%=HtmlEncodingUtils.encodeTextWithNewlineBreaks(handler.getOBXComment(obr, obx, l))%></span><span
                                    style="margin-left:15px;font-size:8px; color:#333333;word-break:normal;"><%=Encode.forHtml(String.valueOf(handler.getOBXSourceOrganization(obr, obx, l)))%></span>
                            </div>
                        </td>
                    </tr>
                    <%
                                }
                            }
                        }
                        //}

                        String obsHeader = handler.getObservationHeader(obr, 0);
                        String headr = (String) headers.get(i);

                        //for ( j=0; j< OBRCount; j++){

                        //} //end for j=0; j<obrCount;
                    %>
                </table>
                <% // end for headers
                }  // for i=0... (headers) line 625 %>

                <table width="100%" border="0" cellspacing="0" cellpadding="3" class="MainTableBottomRowRightColumn"
                       bgcolor="#003399">
                    <tr>
                        <td align="left" width="50%">
                            <% if (providerNo != null /*&& ! mDSSegmentData.getAcknowledgedStatus(providerNo) */) { %>
                            <input type="submit" value="<fmt:setBundle basename="oscarResources"/><fmt:message key="oscarMDS.segmentDisplay.btnAcknowledge"/>"
                                   onclick="getComment()">
                            <% } %>
                            <input type="button" class="smallButton"
                                   value="<fmt:setBundle basename="oscarResources"/><fmt:message key="oscarMDS.index.btnForward"/>"
                                   onClick="ForwardSelectedRows('<%=Encode.forJavaScript(String.valueOf(segmentID))%>:HL7', '', '')">
                            <input type="button" value=" <fmt:setBundle basename="oscarResources"/><fmt:message key="global.btnClose"/> "
                                   onClick="window.close()">
                            <input type="button" value=" <fmt:setBundle basename="oscarResources"/><fmt:message key="global.btnPrint"/> " onClick="printPDF()">
                            <% if (searchProviderNo != null) { // we were called from e-chart %>
                            <input type="button" value=" <fmt:setBundle basename="oscarResources"/><fmt:message key="oscarMDS.segmentDisplay.btnEChart"/> "
                                   onClick="popupStart(360, 680, '${pageContext.request.contextPath}/oscarMDS/SearchPatient.do?labType=HL7&segmentID=<%=Encode.forUriComponent(String.valueOf(segmentID))%>&name=<%=Encode.forUriComponent(String.valueOf(handler.getLastName()+", "+handler.getFirstName()))%>', '<%=eChartWindow%>')">
                            <% } %>
                        </td>
                        <td width="50%" valign="center" align="left">
                            <span class="Field2"><i><fmt:setBundle basename="oscarResources"/><fmt:message key="oscarMDS.segmentDisplay.msgReportEnd"/></i></span>
                        </td>
                    </tr>
                </table>
            </td>
        </tr>
    </table>

    <%-- OLIS lab report footer (CT Tracker req 15.1): confidentiality notice at the bottom of the report. --%>
    <div style="text-align:center; margin-top:8px;">
        <span class="Field2"><i>CONFIDENTIAL - report contains Personal Health Information</i></span>
    </div>

</form>
</body>
</html>
