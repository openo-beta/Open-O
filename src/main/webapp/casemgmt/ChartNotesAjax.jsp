<%--

    Copyright (c) 2001-2002. Department of Family Medicine, McMaster University. All Rights Reserved.
    This software is published under the GPL GNU General Public License.
    This program is free software; you can redistribute it and/or
    modify it under the terms of the GNU General Public License
    as published by the Free Software Foundation; either version 2
    of the License, or (at your option) any later version.

    This program is distributed in the hope that it will be useful,
    but WITHOUT ANY WARRANTY; without even the implied warranty of
    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
    GNU General Public License for more details.

    You should have received a copy of the GNU General Public License
    along with this program; if not, write to the Free Software
    Foundation, Inc., 59 Temple Place - Suite 330, Boston, MA 02111-1307, USA.

    This software was written for the
    Department of Family Medicine
    McMaster University
    Hamilton
    Ontario, Canada

--%>

<%@page import="ca.openosp.openo.utility.LoggedInInfo" %>
<%@page import="ca.openosp.Misc" %>
<%@page import="ca.openosp.openo.util.UtilMisc" %>
<%@include file="/casemgmt/taglibs.jsp" %>
<%@taglib uri="/WEB-INF/caisi-tag.tld" prefix="caisi" %>
<%@ taglib uri="https://www.owasp.org/index.php/OWASP_Java_Encoder_Project" prefix="e" %>
<%@page import="java.util.Enumeration" %>
<%@page import="ca.openosp.openo.encounter.pageUtil.NavBarDisplayDAO" %>
<%@page import="java.util.Arrays,java.util.Properties,java.util.List,java.util.Set,java.util.ArrayList,java.util.Enumeration,java.util.HashSet,java.util.Iterator,java.text.SimpleDateFormat,java.util.Calendar,java.util.Date,java.text.ParseException" %>
<%@page import="ca.openosp.openo.commn.model.UserProperty,ca.openosp.openo.casemgmt.model.*,ca.openosp.openo.casemgmt.service.* " %>
<%@page import="ca.openosp.openo.casemgmt.web.formbeans.*" %>
<%@page import="ca.openosp.openo.PMmodule.model.*" %>
<%@page import="ca.openosp.openo.commn.model.*" %>
<%@page import="ca.openosp.openo.util.DateUtils" %>
<%@page import="ca.openosp.openo.documentManager.EDocUtil" %>
<%@page import="org.springframework.web.context.WebApplicationContext" %>
<%@page import="org.springframework.web.context.support.WebApplicationContextUtils" %>
<%@page import="ca.openosp.openo.casemgmt.common.Colour" %>
<%@page import="ca.openosp.openo.documentManager.EDoc" %>
<%@page import="org.springframework.web.context.support.WebApplicationContextUtils" %>
<%@page import="com.quatro.dao.security.*,ca.openosp.openo.model.security.Secrole" %>
<%@page import="ca.openosp.openo.utility.EncounterUtil" %>
<%@page import="org.apache.cxf.common.i18n.UncheckedException" %>
<%@page import="ca.openosp.openo.casemgmt.web.NoteDisplay" %>
<%@page import="ca.openosp.openo.casemgmt.web.CaseManagementViewAction" %>
<%@page import="ca.openosp.openo.utility.SpringUtils" %>
<%@page import="ca.openosp.openo.prescript.data.RxPrescriptionData" %>
<%@page import="ca.openosp.openo.casemgmt.dao.CaseManagementNoteLinkDAO" %>
<%@page import="ca.openosp.openo.commn.dao.ProfessionalSpecialistDao" %>
<%@page import="ca.openosp.OscarProperties" %>
<%@page import="ca.openosp.openo.utility.MiscUtils" %>
<%@page import="ca.openosp.openo.PMmodule.model.Program" %>
<%@page import="ca.openosp.openo.PMmodule.dao.ProgramDao" %>
<%@page import="ca.openosp.openo.utility.SpringUtils" %>
<%@page import="ca.openosp.openo.util.UtilDateUtilities" %>
<%@page import="ca.openosp.openo.casemgmt.web.NoteDisplayNonNote" %>
<%@page import="ca.openosp.openo.commn.dao.EncounterTemplateDao" %>
<%@page import="ca.openosp.openo.casemgmt.web.CheckBoxBean" %>
<%@page import="ca.openosp.openo.commn.model.CasemgmtNoteLock" %>
<%@page import="ca.openosp.openo.commn.model.EmailLog" %>
<%@page import="ca.openosp.openo.managers.EmailManager" %>
<%@page import="ca.openosp.openo.managers.EmailComposeManager"%>
<%@page import="ca.openosp.openo.managers.SecurityInfoManager"%>
<%@ page import="ca.openosp.openo.encounter.pageUtil.EctSessionBean" %>
<%@ page import="ca.openosp.openo.casemgmt.web.formbeans.CaseManagementEntryFormBean" %>
<%@ page import="ca.openosp.openo.casemgmt.model.CaseManagementNoteLink" %>
<%@ page import="ca.openosp.openo.util.StringUtils" %>
<%@ page import="ca.openosp.openo.commn.model.Facility" %>
<%@ page import="org.owasp.encoder.Encode" %>

<%
    String roleName2$ = (String) session.getAttribute("userrole") + "," + (String) session.getAttribute("user");
    boolean authed2 = true;
%>
<security:oscarSec roleName="<%=roleName2$%>" objectName="_casemgmt.notes" rights="r" reverse="<%=true%>">
    <%authed2 = false; %>
    <%response.sendRedirect(request.getContextPath() + "/securityError.jsp?type=_casemgmt.notes");%>
</security:oscarSec>
<%
    if (!authed2) {
        return;
    }
%>

<%
    String ctx = request.getContextPath();

    LoggedInInfo loggedInInfo = LoggedInInfo.getLoggedInInfoFromSession(request);
    Facility facility = loggedInInfo.getCurrentFacility();
    ProfessionalSpecialistDao professionalSpecialistDao = (ProfessionalSpecialistDao) SpringUtils.getBean(ProfessionalSpecialistDao.class);

    EmailManager emailManager = SpringUtils.getBean(EmailManager.class);
EmailComposeManager emailComposeManager = SpringUtils.getBean(EmailComposeManager.class);
    // A Fax Note's View reopens the fax window, so it shows only to users who can open that window
    SecurityInfoManager securityInfoManager = SpringUtils.getBean(SecurityInfoManager.class);
    boolean canOpenFaxWindow = securityInfoManager.hasPrivilege(loggedInInfo, "_fax", SecurityInfoManager.READ, null);

    String pId = (String) session.getAttribute("case_program_id");
    Program program = null;
    if (pId == null) {
        pId = "";
    } else {
        ProgramDao programDao = (ProgramDao) SpringUtils.getBean(ProgramDao.class);
        program = programDao.getProgram(Integer.valueOf(pId));
    }

    String demographicNo = request.getParameter("demographicNo");
    EctSessionBean bean;
    if ((bean = (EctSessionBean) request.getSession().getAttribute("EctSessionBean")) == null) {
        response.sendRedirect("error.jsp");
        return;
    }

    String provNo = bean.providerNo;

    String dateFormat = "dd-MMM-yyyy H:mm";
    String anotherDateFormat = "dd-MM-yyyy";
    long savedId = 0;
    boolean found = false;
    String bgColour;
    ArrayList<Integer> lockedNotes = new ArrayList<Integer>();
    ArrayList<Integer> unLockedNotes = new ArrayList<Integer>();
    ArrayList<Integer> unEditableNotes = new ArrayList<Integer>();

    @SuppressWarnings("unchecked")
    ArrayList<NoteDisplay> notesToDisplay = (ArrayList<NoteDisplay>) request.getAttribute("notesToDisplay");
    int noteSize = notesToDisplay.size();

    SimpleDateFormat jsfmt = new SimpleDateFormat("MMM dd, yyyy");
    Date dToday = new Date();
    String strToday = jsfmt.format(dToday);

    String frmName = "caseManagementEntryForm" + demographicNo;
    CaseManagementEntryFormBean cform = (CaseManagementEntryFormBean) session.getAttribute(frmName);

    if (cform == null) {
        cform = new CaseManagementEntryFormBean();
        session.setAttribute(frmName, cform);
    }

    if (request.getParameter("caseManagementEntryForm") == null) {
        if (cform != null) {
            request.setAttribute("caseManagementEntryForm", cform);
        }
    }

    Integer offset = Integer.parseInt(request.getParameter("offset"));
    int maxId = 0;

//We determine the lock status of the note
    CasemgmtNoteLock casemgmtNoteLock = (CasemgmtNoteLock) session.getAttribute("casemgmtNoteLock" + demographicNo);
%>

<c:if test="${not empty notesToDisplay}">
    <%
        int idx = 0;

        //Notes list will contain all notes including most recently saved
        //we need to skip this one when displaying

        //if we're editing a note, check to see if it is locked
        //
        if (cform.getCaseNote().getId() != null) {
            savedId = cform.getCaseNote().getId();
        }

        //Check user property for stale date and show appropriately
        UserProperty uProp = (UserProperty) request.getAttribute(UserProperty.STALE_NOTEDATE);

        Date dStaleDate = null;
        int numToDisplay = Integer.MAX_VALUE;
        int numDisplayed = 0;
        Calendar cal = Calendar.getInstance();
        if (uProp != null) {
            String strStaleDate = uProp.getValue();
            if (strStaleDate.equalsIgnoreCase("A")) {
                cal.set(0, 1, 1);
            } else if (strStaleDate.equalsIgnoreCase("0")) {
                cal.add(Calendar.MONTH, 1);
            } else {
                int pastMths = Integer.parseInt(strStaleDate);
                cal.add(Calendar.MONTH, pastMths);
            }

        } else {
            cal.add(Calendar.YEAR, -1);
        }

        dStaleDate = cal.getTime();

        String noteStr;
        int length;

        /*
         *  Cycle through notes starting from the most recent and marking them for full inclusion or one line display
         *  Need to do this now as we only count face to face encounters against limit of how many to fully display
         *  If no user preference, show at most five face to face encounter notes
         *  Else show all notes withing the user preference
         */
        ArrayList<Boolean> fullTxtFormat = new ArrayList<Boolean>(noteSize);
        int pos;
        idx = 0;

        for (pos = noteSize - 1; pos >= 0; --pos) {
            NoteDisplay cmNote = notesToDisplay.get(pos);

            if (cmNote.isCpp()) {
                fullTxtFormat.add(Boolean.FALSE);
                continue;
            }

			if (cmNote.isEmailNote() || cmNote.isFaxNote())
			{
				fullTxtFormat.add(Boolean.TRUE);
                continue;
            }

            if (cmNote.getObservationDate() == null) {
                fullTxtFormat.add(Boolean.FALSE);
                continue;
            }

            if (noteSize > numToDisplay) {
                if (uProp == null) {
                    if (numDisplayed < numToDisplay && cmNote.getObservationDate().compareTo(dStaleDate) >= 0) {
                        fullTxtFormat.add(Boolean.TRUE);

                        if (EncounterUtil.EncounterType.FACE_TO_FACE_WITH_CLIENT.getOldDbValue().equalsIgnoreCase(cmNote.getEncounterType())) {
                            ++numDisplayed;
                        }
                    } else {
                        fullTxtFormat.add(Boolean.FALSE);
                    }
                } else {
                    if (cmNote.getObservationDate().compareTo(dStaleDate) >= 0) {
                        fullTxtFormat.add(Boolean.TRUE);
                    } else {
                        fullTxtFormat.add(Boolean.FALSE);
                    }
                }
            } else {
                if (cmNote.getObservationDate().compareTo(dStaleDate) >= 0) {
                    fullTxtFormat.add(Boolean.TRUE);
                } else {
                    fullTxtFormat.add(Boolean.FALSE);
                }
            }
        } //end of for loop

        boolean fulltxt;
        pos = noteSize - 1;

        String issuesToHide = OscarProperties.getInstance().getProperty("encounter.hide_notes_with_issue", "");
        String[] is = issuesToHide.split(",");

        boolean remoteCapableProfessionalSpecialists = professionalSpecialistDao.hasRemoteCapableProfessionalSpecialists();

        int currentNcId = 0;
        String strCurrentNcId = null;
        // begin for loop for rendering notes
        for (idx = 0; idx < noteSize; ++idx) {

            NoteDisplay note = notesToDisplay.get(idx);
            noteStr = note.getNote();
            Integer noteId = note.getNoteId();
            EDoc doc = new EDoc();
            String dispDocNo = "";
            String dispFilename = "";
            String dispStatus = " ";
            String globalNoteId = "";

            if (note.getRemoteFacilityId() != null) {
                globalNoteId = "UUID" + note.getUuid();
            }

            if (noteId != null) {
                globalNoteId = note.getNoteId().toString();

                if (note.isDocument()) {

                    globalNoteId = "DOC" + note.getNoteId();
                    doc = EDocUtil.getDocFromNote((long) noteId.intValue());

                    if (doc != null) {
                        dispDocNo = doc.getDocId();
                        dispFilename = doc.getFileName();
                        Character status = doc.getStatus();

                        if (status == 'A') {
                            dispStatus = "active";
                        }
                        //find docname, docno and docstatus
                    }
                } else if (note.isEformData()) {
                    globalNoteId = "EFORM" + note.getNoteId();
                } else if (note.isInvoice()) {
                    globalNoteId = "INV" + note.getNoteId();
                } else if (note.isEmailNote()) {
					if (!emailComposeManager.hasEmailPrivilege(loggedInInfo, SecurityInfoManager.READ)) { continue; }
                    EmailLog emailLog = emailManager.getEmailLogByCaseManagementNoteId(loggedInInfo, Long.valueOf(noteId));
                    if (emailLog == null) {
                        continue;
                    }
                    dispDocNo = String.valueOf(emailLog.getId());
                }
            }

            noteStr = Encode.forHtml(noteStr);
            // for remote notes, the full text is always shown.
            fulltxt = fullTxtFormat.get(pos) || note.getRemoteFacilityId() != null;
            --pos;
            bgColour = CaseManagementViewAction.getNoteColour(note);
            if (fulltxt) {
                noteStr = noteStr.replaceAll("\n", "<br>");
            } else {
                length = noteStr.length() > 50 ? 50 : noteStr.length();
                noteStr = noteStr.substring(0, length);
            }

            boolean editWarn = !note.isSigned() && !note.getProviderNo().equals(provNo);
            boolean hideCppNotes = OscarProperties.getInstance().isPropertyActive("encounter.hide_cpp_notes");
            boolean hideDocumentNotes = OscarProperties.getInstance().isPropertyActive("encounter.hide_document_notes");
            boolean hideEformNotes = OscarProperties.getInstance().isPropertyActive("encounter.hide_eform_notes");
            //boolean hideMetaData = OscarProperties.getInstance().isPropertyActive("encounter.hide_metadata");
            boolean hideInvoices = OscarProperties.getInstance().isPropertyActive("encounter.hide_invoices");

            String noteDisplay = "block";
            if (note.isCpp() && hideCppNotes) {
                noteDisplay = "none";
            }
            if (note.isDocument() && hideDocumentNotes) {
                noteDisplay = "none";
            }
            if (note.isEformData() && hideEformNotes) {
                noteDisplay = "none";
            }

            if (note.isInvoice() && hideInvoices) {
                noteDisplay = "none";
            }

            if (!noteDisplay.equals("none") && issuesToHide.length() > 0) {
                for (String i : is) {
                    if (note.containsIssue(i)) {
                        noteDisplay = "none";
                        break;
                    }
                }
            }

            strCurrentNcId = offset.toString() + String.valueOf(idx + 1);
            currentNcId = Integer.parseInt(strCurrentNcId);

            if (currentNcId > maxId) {
                maxId = currentNcId;
            }

            //String metaDisplay = (hideMetaData)?"none":"block";

            String noteIdAttribute = new StringBuilder("nc").append(offset > 0 ? offset : "").append(idx + 1).toString();
			boolean isMagicNote = note.isDocument() || note.isCpp() || note.isEformData() || note.isEncounterForm() || note.isInvoice();
            String noteClassAttribute = new StringBuilder("note").append(isMagicNote ? "" : " noteRounded encounter-note").toString();
    %>

		<%
			String cursorStyle = (note.isCpp()) ? "cursor: pointer;" : "";
		%>
    <div id="<%=Encode.forHtmlAttribute(String.valueOf(noteIdAttribute))%>"
			 style="display: <%=Encode.forHtmlAttribute(String.valueOf(noteDisplay))%>; <%=Encode.forHtmlAttribute(String.valueOf(cursorStyle))%>"
         class="<%=Encode.forHtmlAttribute(String.valueOf(noteClassAttribute))%>">

        <input type="hidden" id="signed<%=Encode.forHtmlAttribute(String.valueOf(globalNoteId))%>" value="<%=Encode.forHtmlAttribute(String.valueOf(note.isSigned()))%>"/>
        <input type="hidden" id="full<%=Encode.forHtmlAttribute(String.valueOf(globalNoteId))%>"
               value="<%=Encode.forHtmlAttribute(String.valueOf(fulltxt || (note.getNoteId() !=null && note.getNoteId().equals(savedId))))%>"/>
        <input type="hidden" id="bgColour<%=Encode.forHtmlAttribute(String.valueOf(globalNoteId))%>" value="<%=Encode.forHtmlAttribute(String.valueOf(bgColour))%>"/>
        <input type="hidden" id="editWarn<%=Encode.forHtmlAttribute(String.valueOf(globalNoteId))%>" value="<%=Encode.forHtmlAttribute(String.valueOf(editWarn))%>"/>
			<%
			if (note.isEmailNote()) {
			%>
				<input type="hidden" id="emailNote<%=Encode.forHtmlAttribute(String.valueOf(globalNoteId))%>" value="true" />
			<%
			}
			%>

        <div id="n<%=Encode.forHtmlAttribute(String.valueOf(globalNoteId))%>" class="note-contents">
            <%
                //display last saved note for editing
                if (note.getNoteId() != null && !"".equals(note.getNoteId()) && note.getNoteId().intValue() == savedId) {
                    found = true;
            %>
            <script>
                savedNoteId = "<%=Encode.forJavaScript(String.valueOf(note.getNoteId()))%>";
            </script>
            <%
                if (OscarProperties.getInstance().getBooleanProperty("note_program_ui_enabled", "true")) {
            %>
            <script>
                _setupNewNote();
            </script>
            <% } %>

            <div class="note-control-panel">
                <div class="note-controls">
                    <div class="note-control" title="<fmt:setBundle basename="oscarResources"/><fmt:message key="oscarEncounter.print.title"/>" id='print<%=Encode.forHtmlAttribute(String.valueOf(globalNoteId))%>'
                         onclick="togglePrint(<%=Encode.forJavaScript(String.valueOf(globalNoteId))%>, event)"><%=ICON_PRINT%></div>
                </div>
            </div>
            <textarea tabindex="7" cols="84" rows="10"
                      class="txtArea boxsizingBorder <%= note.isSigned() ? "" : "unsigned-textarea"%>" wrap="soft"
                      style="line-height: 1.1em;" name="caseNote_note"
                      id="caseNote_note<%=Encode.forHtmlAttribute(String.valueOf(savedId))%>"><%=Encode.forHtml(String.valueOf(cform.getCaseNote_note()))%></textarea>

            <div class="sig <%= note.isSigned() ? "" : "note-unsigned"%>" id="sig<%=Encode.forHtmlAttribute(String.valueOf(globalNoteId))%>">
                <%@ include file="noteIssueList.jsp" %>
            </div>


            <%
            } else //else display contents of note for viewing
            {
                if (false) {
            %>
            <div id="txt<%=Encode.forHtmlAttribute(String.valueOf(globalNoteId))%>">
                <fmt:setBundle basename="oscarResources"/><fmt:message key="oscarEncounter.Index.msgLocked"/> <%=Encode.forHtml(String.valueOf(DateUtils.getDate(note.getUpdateDate(), dateFormat, request.getLocale()) + " " + note.getProviderName()))%>
            </div>
            <%
            } else {
                String rev = note.getRevision();
            %>
            <div class="note-control-panel">
            <div class="note-controls">
            <%
                if (note.getRemoteFacilityId() == null) // always display full note for remote notes
                {
                    if (note.isDocument() || note.isCpp() || note.isEformData() || note.isEncounterForm() || note.isInvoice() || note.isEmailNote() || note.isFaxNote()) {
                        // blank if so it never displays min/max icon for documents
                    } else if (fulltxt) {
            %>
            <div class="note-control" title="<fmt:setBundle basename="oscarResources"/><fmt:message key="oscarEncounter.MinDisplay.title"/>" id='quitImg<%=Encode.forHtmlAttribute(String.valueOf(globalNoteId))%>'
                 name="collapseViewTrigger" onclick="minNonEditableNoteView(<%=Encode.forJavaScript(String.valueOf(globalNoteId))%>)"><%=ICON_COLLAPSE%></div>
            <%
            } else {
            %>
            <div class="note-control" title="<fmt:setBundle basename="oscarResources"/><fmt:message key="oscarEncounter.MaxDisplay.title"/>" id='quitImg<%=Encode.forHtmlAttribute(String.valueOf(globalNoteId))%>'
                 name="fullViewTrigger" onclick="fullView(event)"><%=ICON_EXPAND%></div>
            <%
                    }
                }

                if (note.getRemoteFacilityId() != null) // if it's a remote note, say where if came from on the top of the note
                {
            %>
            <div class="note-label">
                <fmt:setBundle basename="oscarResources"/><fmt:message key="oscarEncounter.noteFrom.label"/>&nbsp;<%=Encode.forHtml(String.valueOf(note.getLocation()))%>
                ,<%=Encode.forHtml(String.valueOf(note.getProviderName()))%>
            </div>
            <%
                }

                if (note.isGroupNote()) // if it's a remote note, say where if came from on the top of the note
                {
            %>
            <div class="note-label">
                Group Note - Editable note in this <a href="javascript:void(0)"
                                                      onClick="popupPage(700,1000,'Master1','<%=request.getContextPath()%>/demographic/demographiccontrol.jsp?demographic_no=<%=Encode.forUriComponent(String.valueOf(note.getLocation()))%>&displaymode=edit&dboperation=search_detail');return false;">client</a>
            </div>
            <%
                }

                if (!note.isDocument() && !note.isCpp() && !note.isEformData() && !note.isEncounterForm() && !note.isInvoice() && !note.isEmailNote() && !note.isFaxNote()) {

            %>
            <div class="note-control" title="<fmt:setBundle basename="oscarResources"/><fmt:message key="oscarEncounter.print.title"/>" id='print<%=Encode.forHtmlAttribute(String.valueOf(globalNoteId))%>'
                 onclick="togglePrint('<%=Encode.forJavaScript(String.valueOf(globalNoteId))%>', event)"><%=ICON_PRINT%></div>
            <%
                }

                if (!note.isDocument() && !note.isRxAnnotation()) {
                    // only allow editing for local notes
                    // also disallow editing of cpp's inline (can be edited in the cpp area)
                    if (note.getRemoteFacilityId() == null && !note.isCpp() && !note.isEformData() && !note.isEncounterForm() && !note.isInvoice() && !note.isEmailNote() && !note.isFaxNote()) {
                        if (!note.isReadOnly()) {
            %>
            <div class="note-control" title="<fmt:setBundle basename="oscarResources"/><fmt:message key="oscarEncounter.edit.msgEdit"/>" id="edit<%=Encode.forHtmlAttribute(String.valueOf(globalNoteId))%>"
                 onclick="<%=editWarn?"noPrivs(event)":"editNote(event)"%>;return false;"><%=ICON_EDIT%></div>
            <%
                }

                if (remoteCapableProfessionalSpecialists) {
            %>
            <a href="javascript:void(0)" class="note-control"
               onclick="window.open('<%=request.getContextPath()+"/lab/CA/ALL/sendOruR01.jsp?noteId="+globalNoteId%>', 'eSend');return(false);"
               title="<fmt:setBundle basename="oscarResources"/><fmt:message key="oscarEncounter.eSendTitle"/>"
               style="float: right; margin-right: 5px;"><fmt:setBundle basename="oscarResources"/><fmt:message key="oscarEncounter.eSend"/></a>
            <%
                    }
                }
            } else if (note.isRxAnnotation())//prescription note
            {
                String winName = "dummie";
                int hash = Math.abs(winName.hashCode());
                //get drug from note id.
                RxPrescriptionData.Prescription rx = note.getRxFromAnnotation(note.getNoteLink());

                if (note.getRemoteFacilityId() == null) // only allow editing for local notes
                {
                    if (!note.isReadOnly()) {
            %>
            <div class="note-control" title="<fmt:setBundle basename="oscarResources"/><fmt:message key="oscarEncounter.edit.msgEdit"/>" id="edit<%=Encode.forHtmlAttribute(String.valueOf(globalNoteId))%>"
                 onclick="<%=editWarn?"noPrivs(event);":"editNote(event);"%> return false;"><%=ICON_EDIT%></div>
            <%
                    }
                }

                if (rx != null) {
                    String url = "popupPage(700,800,'" + hash + "', '" + request.getContextPath() + "/oscarRx/StaticScript2.jsp?demographicNo=" + Encode.forUriComponent(String.valueOf(rx.getDemographicNo())) + "&regionalIdentifier=" + Encode.forUriComponent(String.valueOf(rx.getRegionalIdentifier())) + "&cn=" + Encode.forUriComponent(String.valueOf(rx.getCustomName())) + "');";
            %>
            <div class="view-links"
                 style="<%=Encode.forHtmlAttribute(String.valueOf((note.isDocument()||note.isCpp()||note.isEformData()||note.isEncounterForm()||note.isInvoice())?(bgColour):""))%>">
                <a class="links" title="<%=Encode.forHtmlAttribute(String.valueOf(rx.getSpecial()))%>" id="view<%=Encode.forHtmlAttribute(String.valueOf(globalNoteId))%>" href="javascript:void(0);"
                   onclick="<%=url%>" style="float: right; margin-right: 5px; "> <fmt:setBundle basename="oscarResources"/><fmt:message key="oscarEncounter.view.rxView"/> </a>
            </div>
            <%
                }
            } else if (note.isDocument() && !note.getProviderNo().equals("-1")) {
                //document annotation
                String url;

                Enumeration em = request.getAttributeNames();

                String winName = "docs" + demographicNo;
                int hash = Math.abs(winName.hashCode());

                String encodedDispDocNo = Encode.forUriComponent(dispDocNo);
                String encodedDemographicNo = Encode.forUriComponent(String.valueOf(demographicNo));
                url = "popupPage(700,800,'" + hash + "', '" + request.getContextPath() + "/documentManager/showDocument.jsp?inWindow=true&segmentID=" + encodedDispDocNo +"');";
                url = url + "return false;";

							String editUrl = "window.open('" + request.getContextPath() + "/annotation/annotation.jsp?display=Documents&amp;table_id=" + encodedDispDocNo + "&amp;demo=" + encodedDemographicNo + "','anwin','width=400,height=500');";

                if (note.getRemoteFacilityId() == null) // only allow editing for local notes
                {
                    if (!note.isReadOnly()) {
            %>
                <a title="<fmt:setBundle basename="oscarResources"/><fmt:message key="oscarEncounter.edit.msgEdit"/>" id="edit<%=Encode.forHtmlAttribute(String.valueOf(globalNoteId))%>"
                   href="javascript:void(0);" onclick="<%=editUrl%> return false;" style="<%=Encode.forHtmlAttribute(String.valueOf(bgColour))%> order: 1; padding: 2px 5px;">
                    <fmt:setBundle basename="oscarResources"/><fmt:message key="oscarEncounter.edit.msgEdit"/>
                </a>
            <%
                    }
                }
            %>
            <div class="view-links"
                 style="<%=Encode.forHtmlAttribute(String.valueOf((note.isDocument()||note.isCpp()||note.isEformData()||note.isEncounterForm()||note.isInvoice())?(bgColour):""))%>">
                <a class="links" title="<fmt:setBundle basename="oscarResources"/><fmt:message key="oscarEncounter.view.docView"/>" id="view<%=Encode.forHtmlAttribute(String.valueOf(globalNoteId))%>"
                   href="javascript:void(0)" onclick="<%=url%>" style="float: right; "> <fmt:setBundle basename="oscarResources"/><fmt:message key="oscarEncounter.view"/> </a>
            </div>
            <%
            } else { //document note
                String url;

                Enumeration em = request.getAttributeNames();
                String winName = "docs" + demographicNo;
                int hash = Math.abs(winName.hashCode());

                String encodedDispDocNo = Encode.forUriComponent(dispDocNo);
                url = "popupPage(700,800,'" + hash + "', '" + request.getContextPath() + "/documentManager/showDocument.jsp?inWindow=true&segmentID=" + encodedDispDocNo +"');";
                url = url + "return false;";
            %>
            <div class="view-links"
                 style="<%=Encode.forHtmlAttribute(String.valueOf((note.isDocument()||note.isCpp()||note.isEformData()||note.isEncounterForm()||note.isInvoice())?(bgColour):""))%>">
                <a class="links" title="<fmt:setBundle basename="oscarResources"/><fmt:message key="oscarEncounter.view.docView"/>" id="view<%=Encode.forHtmlAttribute(String.valueOf(globalNoteId))%>"
                   href="javascript:void(0);" onclick="<%=url%>">
                    <fmt:setBundle basename="oscarResources"/><fmt:message key="oscarEncounter.view"/>
                </a>
            </div>
            <%
                }

                if (note.isEformData()) {
                    String winName = "eforms" + demographicNo;
                    int hash = Math.abs(winName.hashCode());
                    String url = "popupPage(700,800,'" + hash + "','" + request.getContextPath() + "/eform/efmshowform_data.jsp?appointment=' + appointmentNo + '&fdid=";

                    CaseManagementNoteLink noteLink = note.getNoteLink();
                    if (noteLink != null) url += Encode.forUriComponent(String.valueOf(noteLink.getTableId()));
                    else url += Encode.forUriComponent(String.valueOf(note.getNoteId()));

                    url += "'); return false;";
            %>
            <div class="view-links"
                 style="<%=Encode.forHtmlAttribute(String.valueOf((note.isDocument()||note.isCpp()||note.isEformData()||note.isEncounterForm()||note.isInvoice())?(bgColour):""))%>">
                <a class="links" title="<fmt:setBundle basename="oscarResources"/><fmt:message key="oscarEncounter.view.eformView"/>" id="view<%=Encode.forHtmlAttribute(String.valueOf(globalNoteId))%>"
                   href="javascript:void(0)" onclick="<%=url%>"> <fmt:setBundle basename="oscarResources"/><fmt:message key="oscarEncounter.view"/> </a>
            </div>
            <%
            } else if (note.isInvoice()) {
                String winName = "invoice" + demographicNo;
                int hash = Math.abs(winName.hashCode());
                String url = "popupPage(700,800,'" + hash + "','" + request.getContextPath() + Encode.forJavaScript(((NoteDisplayNonNote) note).getLinkInfo()) + "'); return false;";
            %>
            <div class="view-links"
                 style="<%=Encode.forHtmlAttribute(String.valueOf((note.isDocument()||note.isCpp()||note.isEformData()||note.isEncounterForm()||note.isInvoice())?(bgColour):""))%>">
                <a class="links" title="<fmt:setBundle basename="oscarResources"/><fmt:message key="oscarEncounter.view.eformView"/>" id="view<%=Encode.forHtmlAttribute(String.valueOf(globalNoteId))%>"
                   href="javascript:void(0)" onclick="<%=url%>"> <fmt:setBundle basename="oscarResources"/><fmt:message key="oscarEncounter.view"/> </a>
            </div>
            <%
            } else if (note.isEncounterForm()) {
                NoteDisplayNonNote formEntry = (NoteDisplayNonNote) note;
                SimpleDateFormat simpleDateFormat = new SimpleDateFormat(anotherDateFormat);
                String createdDate = "";
                if (formEntry.getCreated() != null) {
                    createdDate = simpleDateFormat.format(formEntry.getCreated());
                }
                String winName = formEntry.getNote().trim() + demographicNo + createdDate;
                int hash = Math.abs(winName.hashCode());
                String url = "popupPage(700,800,'"
                        + hash + "started" + "','"
                        + request.getContextPath()
                        + "/form/forwardshortcutname.do?formname=" + Encode.forUriComponent(String.valueOf(formEntry.getNote()))
                        + "&demographic_no=" + Encode.forUriComponent(String.valueOf(demographicNo))
                        + "&formId=" + Encode.forUriComponent(String.valueOf(formEntry.getNoteId()))
                        + "'); return false;";
            %>
            <div class="view-links"
                 style="<%=Encode.forHtmlAttribute(String.valueOf((note.isDocument()||note.isCpp()||note.isEformData()||note.isEncounterForm()||note.isInvoice())?(bgColour):""))%>">
                <a class="links" title="<fmt:setBundle basename="oscarResources"/><fmt:message key="oscarEncounter.view.eformView"/>" id="view<%=Encode.forHtmlAttribute(String.valueOf(globalNoteId))%>"
                   href="javascript:void(0)" onclick="<%=url%>"><fmt:setBundle basename="oscarResources"/><fmt:message key="oscarEncounter.view"/></a>
            </div>
            <%
            } else if (note.isEmailNote() || note.isFaxNote()) {
                // View reopens the email or fax window as it was sent, ready to send again
                String url = null;
                if (note.isEmailNote()) {
                    url = "viewEmailByLogId(1100,1000,'" + request.getContextPath() + "/admin/ManageEmails.do?method=resendEmail&logId=" + Encode.forUriComponent(String.valueOf(dispDocNo)) + "');" + "return false;";
                } else if (canOpenFaxWindow) {
                    url = "reopenFaxWindow('" + request.getContextPath() + "/fax/faxAction.do?method=reopenFax&noteId=" + Encode.forUriComponent(String.valueOf(noteId)) + "');" + "return false;";
                }
							// email and fax notes get their collapse/expand button here, in the bar like the other notes
							if (fulltxt) {
								%>
            <div class="note-control" title="<fmt:setBundle basename="oscarResources"/><fmt:message key="oscarEncounter.MinDisplay.title"/>" id='quitImg<%=Encode.forHtmlAttribute(String.valueOf(globalNoteId))%>'
                 name="collapseViewTrigger" onclick="minNonEditableNoteView(<%=Encode.forJavaScript(String.valueOf(globalNoteId))%>)"><%=ICON_COLLAPSE%></div>
								<%
							} else {
                                // STRUTS2 TODO - below image MaxDisplay.title might need further setup to be available to the fmt bundle below
                                // moved over from commit by Italiya 2025-02-10 as part of merging changes during STRUTS2 migration
                               %>
            <div class="note-control" title="<fmt:setBundle basename="oscarResources"/><fmt:message key="oscarEncounter.MaxDisplay.title"/>" id='quitImg<%=Encode.forHtmlAttribute(String.valueOf(globalNoteId))%>'
                 name="fullViewTrigger" onclick="fullView(event)"><%=ICON_EXPAND%></div>
                               <%
                            }
                            if (url != null) {
                            %>
            <div class="view-links" style="<%=Encode.forHtmlAttribute(String.valueOf((isMagicNote)?(bgColour):""))%>">
                <a class="links" title="<fmt:setBundle basename="oscarResources"/><fmt:message key="oscarEncounter.view.docView"/>" id="view<%=Encode.forHtmlAttribute(String.valueOf(globalNoteId))%>"
                   href="javascript:void(0);" onclick="<%=url%>"><fmt:setBundle basename="oscarResources"/><fmt:message key="oscarEncounter.view"/> </a>
            </div>
            <%
                            }
                }
                if (!note.isDocument() && !note.isCpp() && !note.isEformData() && !note.isEncounterForm() && !note.isInvoice() && !note.isEmailNote() && !note.isFaxNote()) {
                    String atbname = "anno" + String.valueOf(new Date().getTime());
                    String addr = request.getContextPath() + "/annotation/annotation.jsp?atbname=" + atbname + "&table_id=" + String.valueOf(note.getNoteId()) + "&display=EChartNote&demo=" + demographicNo;
            %>
            <div class="note-control" id="anno<%=Encode.forHtmlAttribute(String.valueOf(globalNoteId))%>"
                 title='<fmt:setBundle basename="oscarResources"/><fmt:message key="oscarEncounter.Index.btnAnnotation"/>'
                 onclick="window.open('<%=Encode.forJavaScript(String.valueOf(addr))%>','anwin','width=400,height=500');$('annotation_attribname').value='<%=Encode.forJavaScript(String.valueOf(atbname))%>'; return false;"><%=ICON_ANNOTATION%></div>
            <%
                }
            %>
            </div>
            </div> <!-- end of note-control-panel -->

							<div id="wrapper<%=Encode.forHtmlAttribute(String.valueOf(globalNoteId))%>" style="<%=Encode.forHtmlAttribute(String.valueOf((note.isDocument()||note.isCpp()||note.isEformData()||note.isEncounterForm()||note.isInvoice())?(bgColour):""))%>">
                    <%-- render the note contents here --%>
			  				<div id="txt<%=Encode.forHtmlAttribute(String.valueOf(globalNoteId))%>" name="<%=(note.isCpp()||note.isEmailNote()||note.isFaxNote())?"expandableReadonlyNoteText":""%>">

                    <%=noteStr%>
                </div> <!-- end of txt<%=Encode.forHtml(String.valueOf(globalNoteId))%> -->
                <%
		  							if (note.isCpp()||note.isEformData()||note.isEncounterForm()||note.isInvoice())
		  							{
                %>
                <div id="observation<%=Encode.forHtmlAttribute(String.valueOf(globalNoteId))%>" style="display:ruby;">
                    <label for="obs<%=Encode.forHtmlAttribute(String.valueOf(globalNoteId))%>"><fmt:setBundle basename="oscarResources"/><fmt:message key="oscarEncounter.encounterDate.title"/>:&nbsp;</label>
                    <span id="obs<%=Encode.forHtmlAttribute(String.valueOf(globalNoteId))%>"><%=Encode.forHtml(String.valueOf(note.getObservationDate() != null ? DateUtils.getDate(note.getObservationDate(), dateFormat, request.getLocale()) : "N/A"))%></span>
                    <%
                        if (note.isCpp()) {
                    %>
                    &nbsp;
                    <fmt:setBundle basename="oscarResources"/><fmt:message key="oscarEncounter.noteRev.title"/>
                    <%

                        if (rev != null) {
                            if (globalNoteId.contains("EFORM")) {
                    %>
                    <a href="javascript:void(0)"
                       onclick="return showHistory('<%=Encode.forJavaScript(String.valueOf(globalNoteId.replace("EFORM","")))%>', event);"><%=Encode.forHtml(String.valueOf(rev))%>
                    </a>
                    <%
                    } else {
                    %>
                    <a href="javascript:void(0)"
                       onclick="return showHistory('<%=Encode.forJavaScript(String.valueOf(globalNoteId))%>', event);"><%=Encode.forHtml(String.valueOf(rev))%>
                    </a>
                    <%
                        }
                    } else {
                    %>
                    N/A
                    <%
                            }
                        }
                    %>
                </div> <!-- end of observation<%=Encode.forHtml(String.valueOf(globalNoteId))%> -->
                <%
                    }
                %>
            </div> <!-- end of wrapper<%=Encode.forHtml(String.valueOf(globalNoteId))%> -->
<%--            <%--%>

<%--                if (!note.isEmailNote() && largeNote(noteStr)) {--%>
<%--            %>--%>
<%--            <img title="<fmt:setBundle basename="oscarResources"/><fmt:message key="oscarEncounter.MinDisplay.title"/>" id='bottomQuitImg<%=Encode.forHtmlAttribute(String.valueOf(globalNoteId))%>'--%>
<%--                 alt="<fmt:setBundle basename="oscarResources"/><fmt:message key="oscarEncounter.MinDisplay.title"/>" onclick="minView(event)"--%>
<%--                 style='float: right; margin-right: 5px; margin-bottom: 3px;'--%>
<%--                 src='<%=Encode.forHtmlAttribute(String.valueOf(ctx))%>/oscarEncounter/graphics/triangle_up.gif'/>--%>
<%--            <%--%>
<%--                }--%>
            <%

						if (!note.isDocument() && !note.isCpp() && !note.isEformData() && !note.isEncounterForm() && !note.isInvoice())
						{

                    if (OscarProperties.getInstance().getBooleanProperty("note_program_ui_enabled", "true")) {
            %>
            <div class="_program" noteId="<%=Encode.forHtmlAttribute(String.valueOf(globalNoteId))%>" programName="<%=Encode.forHtmlAttribute(String.valueOf(note.getProgramName()))%>"
                 roleName="<%=Encode.forHtmlAttribute(String.valueOf(note.getRoleName()))%>">
                <span class="program"><%=Encode.forHtml(String.valueOf(note.getProgramName()))%> (<%=Encode.forHtml(String.valueOf(note.getRoleName()))%>)</span>
            </div>
            <%
                }
            %>
							<div id="sig<%=Encode.forHtmlAttribute(String.valueOf(globalNoteId))%>" class="sig" style="<%=Encode.forHtmlAttribute(String.valueOf(note.isEmailNote() || note.isFaxNote() || note.isRxAnnotation()?(bgColour):""))%>">
								<div id="sumary<%=Encode.forHtmlAttribute(String.valueOf(globalNoteId))%>" style="<%=note.isEmailNote() || note.isFaxNote() || note.isRxAnnotation()?"color: #FFF !important":""%>">
                    <div id="observation<%=Encode.forHtmlAttribute(String.valueOf(globalNoteId))%>" style="float: right; margin-right: 3px;">
                        <label for="obs<%=Encode.forHtmlAttribute(String.valueOf(globalNoteId))%>"><fmt:setBundle basename="oscarResources"/><fmt:message key="oscarEncounter.encounterDate.title"/>:&nbsp;</label>
                        <span id="obs<%=Encode.forHtmlAttribute(String.valueOf(globalNoteId))%>"><%=Encode.forHtml(String.valueOf(DateUtils.getDate(note.getObservationDate(), dateFormat, request.getLocale())))%></span>&nbsp;
                        <%if (!note.isEmailNote() && !note.isFaxNote()) {%>
                            <label for="history<%=Encode.forHtmlAttribute(String.valueOf(globalNoteId))%>"><fmt:setBundle basename="oscarResources"/><fmt:message key="oscarEncounter.noteRev.title"/></label>
                        <%
                            if (rev != null) {
                        %>
                        <a href="javascript:void(0)" id="history<%=Encode.forHtmlAttribute(String.valueOf(globalNoteId))%>" onclick="return showHistory('<%=Encode.forJavaScript(String.valueOf(globalNoteId))%>', event);"><%=Encode.forHtml(String.valueOf(rev))%>
                        </a>
                        <%
                        } else {
                        %>
                        <span>N/A</span>
                        <%
                            }
                        %>
											<%}%>
                    </div>



									<%if (!note.isEmailNote() && !note.isFaxNote()) {%>
                    <div>
                        <span style="float: left;"><fmt:setBundle basename="oscarResources"/><fmt:message key="oscarEncounter.editors.title"/>:</span>
                        <ul style="list-style: none inside none; margin: 0;">
                            <%
                                ArrayList<String> editorNames = note.getEditorNames();
                                Iterator<String> it = editorNames.iterator();
                                int count = 0;
                                int MAXLINE = 2;
                                while (it.hasNext()) {
                                    String providerName = it.next();

                                    if (count % MAXLINE == 0) {
                                        out.print("<li>" + providerName + "; ");
                                    } else {
                                        out.print(providerName + "</li>");
                                    }
                                    if (it.hasNext()) ++count;
                                }
                                if (count % MAXLINE == 0) out.print("</li>");
                            %>
                        </ul>
                    </div>
									<%}%>


                    <%
                        if (facility.isEnableEncounterTime() || (program != null && program.isEnableEncounterTime())) {
                    %>
                    <div style="clear: right; margin-right: 3px; float: right;">
                        <fmt:setBundle basename="oscarResources"/><fmt:message key="oscarEncounter.encounterTime.title"/>:&nbsp;<span
                            id="encTime<%=Encode.forHtmlAttribute(String.valueOf(globalNoteId))%>"><%=Encode.forHtml(String.valueOf(note.getEncounterTime()))%></span>
                    </div>
                    <% } %>
                    <%
                        if (facility.isEnableEncounterTransportationTime() || (program != null && program.isEnableEncounterTransportationTime())) {
                    %>
                    <div style="clear: right; margin-right: 3px; float: right;">
                        <fmt:setBundle basename="oscarResources"/><fmt:message key="oscarEncounter.encounterTransportation.title"/>:&nbsp;<span
                            id="encTransTime<%=Encode.forHtmlAttribute(String.valueOf(globalNoteId))%>"><%=Encode.forHtml(String.valueOf(note.getEncounterTransportationTime()))%></span>
                    </div>
                    <% } %>

									<%if (!note.isEmailNote() && !note.isFaxNote()) {%>
                    <div style="clear: right; margin-right: 3px; float: right;">
                        <fmt:setBundle basename="oscarResources"/><fmt:message key="oscarEncounter.encType.title"/>:&nbsp;
                        <span id="encType<%=Encode.forHtmlAttribute(String.valueOf(globalNoteId))%>"><%=note.getEncounterType().equals("") ? "" : "\"" + Encode.forHtml(note.getEncounterType()) + "\""%></span>
                    </div>

                    <div>
                        <span style="float: left;"><fmt:setBundle basename="oscarResources"/><fmt:message key="oscarEncounter.assignedIssues.title"/></span>
                        <%
                            ArrayList<String> issueDescriptions = note.getIssueDescriptions();

                            if (issueDescriptions.size() > 0) {
                        %>
                        <ul style="float: left; list-style:none; margin: 0;">
                            <%
                                for (String issueDescription : issueDescriptions) {
                            %>
                            <li><%=Encode.forHtml(String.valueOf(issueDescription.trim()))%>
                            </li>
                            <%
                                }
                            %>
                        </ul>
                        <%
                            }
                        %>
                        <br style="clear: both;"/>
                    </div> <!-- end of assigned title -->
									<%}%>

									<%if (note.isEmailNote()) {%>
									<div>
										Email Note
									</div>
									<%} else if (note.isFaxNote()) {%>
									<div>
										Fax Note
									</div>
									<%}%>
                </div> <!-- end of div summary<%=Encode.forHtml(String.valueOf(globalNoteId))%> -->
            </div> <!-- end of div sig<%=Encode.forHtml(String.valueOf(globalNoteId))%> -->
            <%
                        } // end of if (!note.isDocument() && !note.isCpp() && !note.isEformData() && !note.isEncounterForm() && !note.isInvoice())
                    }
                }
            %>
        </div><!-- end of div n<%=Encode.forHtml(String.valueOf(globalNoteId))%> -->
    </div>
    <!-- end of div <%=Encode.forHtml(String.valueOf(noteIdAttribute))%> -->

    <%--		<% if (request.getAttribute("moreNotes") != null && ((Boolean) request.getAttribute("moreNotes"))) { %>--%>
    <%--		<script type="text/javascript">--%>
    <%--		setupOneNote('<%=offset%><%=Encode.forJavaScript(String.valueOf(idx+1))%>');--%>
    <%--		</script>--%>
    <%--		<% } %>--%>

    <%
        //if we are not editing note, remember note ids for setting event listeners
        //Internet Explorer does not play nice with inserting javascript between divs
        //so we store the ids here and list the event listeners at the end of this script
        if (note.getNoteId() != null && note.getNoteId() != savedId) {
            if (false) {
                lockedNotes.add(note.getNoteId());
			}
			else if (!fulltxt && !note.isDocument() && !note.isEformData() && !note.isEncounterForm() && !note.isRxAnnotation() && !note.isInvoice() && !note.isEmailNote() && !note.isFaxNote())
			{
				%><script> Element.observe('n<%=Encode.forJavaScript(String.valueOf(note.getNoteId()))%>', 'click', fullView); </script><%
                    unLockedNotes.add(note.getNoteId());
                }
            }

        } //end for */
    %>
</c:if> <%-- END OF "not empty notesToDisplay" --%>


<%
    if (!found && request.getAttribute("moreNotes") == null) {
        //if we didn't find note but savedId is > 0 then we have a note to edit which is not part of the quick chart
        if (savedId > 0) {
            found = true;
        }

        //savedId = 0;
%>
<div id="nc<%=offset%><%=Encode.forHtmlAttribute(String.valueOf(savedId))%>" class="note noteRounded encounter-note">
    <input type="hidden" id="signed<%=Encode.forHtmlAttribute(String.valueOf(savedId))%>" value="false"/>
    <input type="hidden" id="full<%=Encode.forHtmlAttribute(String.valueOf(savedId))%>" value="true"/>
    <input type="hidden" id="bgColour<%=Encode.forHtmlAttribute(String.valueOf(savedId))%>" value="color:#000000;background-color:#CCCCFF;"/>
    <input type="hidden" id="editWarn<%=Encode.forHtmlAttribute(String.valueOf(savedId))%>" value="false"/>
    <div id="n<%=Encode.forHtmlAttribute(String.valueOf(savedId))%>" class="note-contents">
        <textarea tabindex="7" cols="84" rows="10" class="txtArea boxsizingBorder" wrap="soft"
                  style="line-height: 1.1em;" name="caseNote_note"
                  id="caseNote_note<%=Encode.forHtmlAttribute(String.valueOf(savedId))%>"><%=Encode.forHtml(String.valueOf(cform.getCaseNote_note()))%></textarea>
        <div class="sig" id="sig<%=Encode.forHtmlAttribute(String.valueOf(savedId))%>">
            <%@ include file="noteIssueList.jsp" %>
        </div> <!-- end of div sig<%=Encode.forHtml(String.valueOf(savedId))%> -->


    </div> <!-- end of div n<%=Encode.forHtml(String.valueOf(savedId))%>  -->
</div>
<!-- end of div nc<%=offset%><%=Encode.forHtml(String.valueOf(savedId))%> -->

<% if (OscarProperties.getInstance().getBooleanProperty("note_program_ui_enabled", "true")) { %>
<script>
    _setupNewNote();
</script>
<% } %>

<%
    }
%>

<script type="text/javascript">
    maxNcId = "<%=Encode.forJavaScript(String.valueOf(maxId))%>";
</script>


<% if (request.getAttribute("moreNotes") == null) { %>
<script type="text/javascript">
    caseNote = "caseNote_note" + "<%=Encode.forJavaScript(String.valueOf(savedId))%>";
    //save initial note to determine whether save is necessary
	if (document.getElementById(caseNote)) {
		origCaseNote = document.getElementById(caseNote).value;
	}
    <%

        if( casemgmtNoteLock.isLocked() ) {
        //note is locked so display message
    %>
    alert("Another user is currently editing this note.  Please try again later.");
    <%
        }
        else if( casemgmtNoteLock.isLockedBySameUser() && !casemgmtNoteLock.getSessionId().equals(request.getRequestedSessionId()) ) {
            //note is locked by same user so offer to unlock note and view locked note in progress
    %>
    var viewEditedNote = confirm("You have started to edit this note in another window at <%=Encode.forJavaScript(String.valueOf(casemgmtNoteLock.getIpAddress()))%>.\nDo you wish to continue?");
    if (viewEditedNote) {
        doscroll();
        var params = "method=updateNoteLock&demographicNo=" + demographicNo;
        jQuery.ajax({
            type: "POST",
            url: "<%=Encode.forJavaScript(String.valueOf(ctx))%>/CaseManagementEntry.do",
            data: params,
            success: function () {
                //force save when exiting chart in case we loaded edited note in other chart
                origCaseNote += ".";
                tmpSaveNeeded = true;
            }
        });
    } else {
        window.close();
    }
    <%
        }
    %>

    jQuery(document).ready(function () {

        <%
        String singleLineFormat="false";
        UserProperty slProp = (UserProperty)request.getAttribute(UserProperty.STALE_FORMAT);
        if (slProp != null && slProp.getValue().equals("yes")) {
            singleLineFormat="true";
        }
        %>
        if ('<%=Encode.forJavaScript(String.valueOf(singleLineFormat))%>' == 'true') {
            // expand buttons of shortened notes in the note bar (one click each: the button becomes the
            // collapse button once clicked, so a second click would collapse the note again)
            jQuery("div.note-control[name='fullViewTrigger']").each(function () {
                jQuery(this).trigger('click');
            });
        }

    });

    document.forms["caseManagementEntryForm"].noteId.value = "<%=Encode.forJavaScript(String.valueOf(savedId))%>";

    //are we editing existing note?  if not init newNoteIdx as we are dealing with a new note

    <%if (!bean.oscarMsg.equals(""))
             {%>
    $(caseNote).value += "\n\n<%=Encode.forJavaScript(bean.oscarMsg)%>";
    <%bean.reason = "";
                 bean.oscarMsg = "";
             }

             if (request.getParameter("noteBody") != null)
             {
                 String noteBody = request.getParameter("noteBody");
                 noteBody = noteBody.replaceAll("<br>|<BR>", "\n");%>
    $(caseNote).value += "\n\n<%=Encode.forJavaScript(noteBody)%>";
    <%}

             if (found != true)
             {%>
    document.forms["caseManagementEntryForm"].newNoteIdx.value = "<%=Encode.forJavaScript(String.valueOf(savedId))%>";
    <%}
             else
             {%>
    document.forms["caseManagementEntryForm"].note_edit.value = "existing";
    <%}%>
    setupNotes();
	jQuery('#' + caseNote).on('keyup', monitorCaseNote);
	jQuery('#' + caseNote).on('paste', function(e) {
		// Let the paste happen first, then resize
		setTimeout(adjustCaseNote, 0);
	});

    Element.observe(caseNote, 'click', getActiveText);
    <%Integer num;
			Iterator<Integer> iterator = lockedNotes.iterator();
			while (iterator.hasNext())
			{
				num = iterator.next();%>
    Element.observe('n<%=num%>', 'click', unlockNote);
    <%}

			iterator = unLockedNotes.iterator();
			while (iterator.hasNext())
			{
				num = iterator.next();%>
    Element.observe('n<%=num%>', 'click', fullView);
    <%}%>

    //flag for determining if we want to submit case management entry form with enter key pressed in auto completer text box
    var submitIssues = false;
    //AutoCompleter for Issues
    <%--    <c:url value="/CaseManagementEntry.do?method=issueList&demographicNo=${e:forJavaScript(param.demographicNo)}&providerNo=${e:forJavaScript(param.providerNo)}" var="issueURL" />--%>
    <%--    let issueAutoCompleter = new Ajax.Autocompleter("issueAutocomplete", "issueAutocompleteList", "<c:out value="${issueURL}"/>", {minChars: 3, indicator: 'busy', afterUpdateElement: saveIssueId, onShow: autoCompleteShowMenu, onHide: autoCompleteHideMenu});--%>

    <%int MaxLen = 20;
			int TruncLen = 17;
			String ellipses = "...";
			for (int j = 0; j < bean.templateNames.size(); j++)
			{
				String encounterTmp = bean.templateNames.get(j);
				encounterTmp = StringUtils.maxLenString(encounterTmp, MaxLen, TruncLen, ellipses);
				encounterTmp = Encode.forJavaScript(encounterTmp);%>
    autoCompleted["<%=Encode.forJavaScript(String.valueOf(encounterTmp))%>"] = "ajaxInsertTemplate('<%=Encode.forJavaScript(String.valueOf(encounterTmp))%>')";
    autoCompList.push("<%=Encode.forJavaScript(String.valueOf(encounterTmp))%>");
    itemColours["<%=Encode.forJavaScript(String.valueOf(encounterTmp))%>"] = "99CCCC";
    <%}%>
    //set default event for assigning issues
    //we do this here so we can change event listener when changing diagnosis
    var obj = {};
    makeIssue = "makeIssue";
    defaultDiv = "sig<%=Encode.forJavaScript(String.valueOf(savedId))%>";
    changeIssueFunc;  //set in changeDiagnosis function above
    addIssueFunc = updateIssues.bindAsEventListener(obj, makeIssue, defaultDiv);
    Element.observe('asgnIssues', 'click', addIssueFunc);
    try {
         new Autocompleter.Local('enTemplate', 'enTemplate_list', autoCompList, {
             colours: itemColours,
             afterUpdateElement: menuAction
         });
    } catch (error) {
        console.error("Failed to initialize Autocompleter.Local:", error);
    }

    //start timer for autosave
    setTimer();

    reason = "<%=Encode.forJavaScript(String.valueOf(insertReason(request)))%>";    //function defined bottom of file

    if (typeof messagesLoaded == 'function') {
        messagesLoaded('<%=Encode.forJavaScript(String.valueOf(savedId))%>');
    }
    <%
	if (OscarProperties.getInstance().getBooleanProperty("note_program_ui_enabled", "true")) {
	%>
    _setupProgramList();
    <% } %>

</script>

<%
    if (OscarProperties.getInstance().getBooleanProperty("note_program_ui_enabled", "true")) {
%>
<script type="text/javascript">
    jQuery("._program .program").unbind("click");
    jQuery("._program .program").click(_noteProgramClick);
</script>
<% } %>


<% } %>

<%!
    // icons of the note bar (Bootstrap Icons); the same markup is built in newCaseManagementView.js.jsp
    private static final String ICON_COLLAPSE = "<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"16\" height=\"16\" fill=\"currentColor\" class=\"bi bi-chevron-bar-contract\" viewBox=\"0 0 16 16\"><path fill-rule=\"evenodd\" d=\"M3.646 14.854a.5.5 0 0 0 .708 0L8 11.207l3.646 3.647a.5.5 0 0 0 .708-.708l-4-4a.5.5 0 0 0-.708 0l-4 4a.5.5 0 0 0 0 .708m0-13.708a.5.5 0 0 1 .708 0L8 4.793l3.646-3.647a.5.5 0 0 1 .708.708l-4 4a.5.5 0 0 1-.708 0l-4-4a.5.5 0 0 1 0-.708M1 8a.5.5 0 0 1 .5-.5h13a.5.5 0 0 1 0 1h-13A.5.5 0 0 1 1 8\"/></svg>";
    private static final String ICON_EXPAND = "<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"16\" height=\"16\" fill=\"currentColor\" class=\"bi bi-chevron-bar-expand\" viewBox=\"0 0 16 16\"><path fill-rule=\"evenodd\" d=\"M3.646 10.146a.5.5 0 0 1 .708 0L8 13.793l3.646-3.647a.5.5 0 0 1 .708.708l-4 4a.5.5 0 0 1-.708 0l-4-4a.5.5 0 0 1 0-.708m0-4.292a.5.5 0 0 0 .708 0L8 2.207l3.646 3.647a.5.5 0 0 0 .708-.708l-4-4a.5.5 0 0 0-.708 0l-4 4a.5.5 0 0 0 0 .708M1 8a.5.5 0 0 1 .5-.5h13a.5.5 0 0 1 0 1h-13A.5.5 0 0 1 1 8\"/></svg>";
    private static final String ICON_PRINT = "<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"16\" height=\"16\" fill=\"currentColor\" class=\"bi bi-printer\" viewBox=\"0 0 16 16\"><path d=\"M2.5 8a.5.5 0 1 0 0-1 .5.5 0 0 0 0 1\"/><path d=\"M5 1a2 2 0 0 0-2 2v2H2a2 2 0 0 0-2 2v3a2 2 0 0 0 2 2h1v1a2 2 0 0 0 2 2h6a2 2 0 0 0 2-2v-1h1a2 2 0 0 0 2-2V7a2 2 0 0 0-2-2h-1V3a2 2 0 0 0-2-2zM4 3a1 1 0 0 1 1-1h6a1 1 0 0 1 1 1v2H4zm1 5a2 2 0 0 0-2 2v1H2a1 1 0 0 1-1-1V7a1 1 0 0 1 1-1h12a1 1 0 0 1 1 1v3a1 1 0 0 1-1 1h-1v-1a2 2 0 0 0-2-2zm7 2v3a1 1 0 0 1-1 1H5a1 1 0 0 1-1-1v-3a1 1 0 0 1 1-1h6a1 1 0 0 1 1 1\"/></svg>";
    private static final String ICON_EDIT = "<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"16\" height=\"16\" fill=\"currentColor\" class=\"bi bi-pencil-square\" viewBox=\"0 0 16 16\"><path d=\"M15.502 1.94a.5.5 0 0 1 0 .706L14.459 3.69l-2-2L13.502.646a.5.5 0 0 1 .707 0l1.293 1.293zm-1.75 2.456-2-2L4.939 9.21a.5.5 0 0 0-.121.196l-.805 2.414a.25.25 0 0 0 .316.316l2.414-.805a.5.5 0 0 0 .196-.12l6.813-6.814z\"/><path fill-rule=\"evenodd\" d=\"M1 13.5A1.5 1.5 0 0 0 2.5 15h11a1.5 1.5 0 0 0 1.5-1.5v-6a.5.5 0 0 0-1 0v6a.5.5 0 0 1-.5.5h-11a.5.5 0 0 1-.5-.5v-11a.5.5 0 0 1 .5-.5H9a.5.5 0 0 0 0-1H2.5A1.5 1.5 0 0 0 1 2.5z\"/></svg>";
    private static final String ICON_ANNOTATION = "<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"16\" height=\"16\" fill=\"currentColor\" class=\"bi bi-chat-right-text\" viewBox=\"0 0 16 16\"><path d=\"M2 1a1 1 0 0 0-1 1v8a1 1 0 0 0 1 1h9.586a2 2 0 0 1 1.414.586l2 2V2a1 1 0 0 0-1-1zm12-1a2 2 0 0 1 2 2v12.793a.5.5 0 0 1-.854.353l-2.853-2.853a1 1 0 0 0-.707-.293H2a2 2 0 0 1-2-2V2a2 2 0 0 1 2-2z\"/><path d=\"M3 3.5a.5.5 0 0 1 .5-.5h9a.5.5 0 0 1 0 1h-9a.5.5 0 0 1-.5-.5M3 6a.5.5 0 0 1 .5-.5h9a.5.5 0 0 1 0 1h-9A.5.5 0 0 1 3 6m0 2.5a.5.5 0 0 1 .5-.5h5a.5.5 0 0 1 0 1h-5a.5.5 0 0 1-.5-.5\"/></svg>";

    /*
     *Insert encounter reason for new note
     */

    protected String insertReason(HttpServletRequest request) {
        if (OscarProperties.getInstance().isPropertyActive("encounter.empty_new_note")) {
            return new String();
        }
        String encounterText = "";
        String apptDate = request.getParameter("appointmentDate");
        String reason = request.getParameter("reason");

        if (reason == null) {
            reason = "";
        }

        if (apptDate == null || apptDate.equals("") || apptDate.equalsIgnoreCase("null")) {
            encounterText = "\n[" + UtilDateUtilities.DateToString(new java.util.Date(), "dd-MMM-yyyy", request.getLocale()) + " .: " + reason + "] \n";
        } else {
            apptDate = convertDateFmt(apptDate);
            encounterText = "\n[" + apptDate + " .: " + reason + "]\n";
        }

        // Return raw; the sole caller JS-encodes at the output point.
        return encounterText;
    }

    protected String convertDateFmt(String strOldDate) {
        String strNewDate = "";
        if (strOldDate != null && strOldDate.length() > 0) {
            SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd");
            try {

                Date tempDate = fmt.parse(strOldDate);
                strNewDate = new SimpleDateFormat("dd-MMM-yyyy").format(tempDate);

            } catch (ParseException ex) {
                MiscUtils.getLogger().error("Error", ex);
            }
        }

        return strNewDate;
    }

    protected boolean largeNote(String note) {
        final int THRESHOLD = 10;
        boolean isLarge = false;
        int pos = -1;

        for (int count = 0; (pos = note.indexOf("\n", pos + 1)) != -1; ++count) {
            if (count == THRESHOLD) {
                isLarge = true;
                break;
            }
        }

        return isLarge;
    }
%>
