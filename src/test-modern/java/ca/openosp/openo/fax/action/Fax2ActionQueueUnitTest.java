package ca.openosp.openo.fax.action;

import ca.openosp.openo.commn.exception.DocumentNotSendableException;
import ca.openosp.openo.commn.model.Document;
import ca.openosp.openo.commn.model.EmailLog;
import ca.openosp.openo.commn.model.FaxJob;
import ca.openosp.openo.documentManager.DocumentAttachmentManager;
import ca.openosp.openo.managers.DocumentManager;
import ca.openosp.openo.managers.FaxManager;
import ca.openosp.openo.managers.FaxManager.TransactionType;
import ca.openosp.openo.managers.FaxNoteManager;
import ca.openosp.openo.managers.SecurityInfoManager;
import ca.openosp.openo.test.unit.OpenOUnitTestBase;
import ca.openosp.openo.utility.LoggedInInfo;
import org.apache.struts2.ServletActionContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Tests for {@link Fax2Action#queue()}: the fax window's Send for an eForm or a document.
 *
 * <p>The contract: a document is checked again with the document manager's rule for sending a document, since it
 * may have been deleted or moved to another patient's chart after the window opened. When it no longer passes,
 * nothing is queued or charted, the window's pages are removed as on Cancel, and the window shows the fixed reason
 * and closes. An eForm isn't checked this way.</p>
 *
 * <p>Once the fax is queued, a Fax Note is charted unless staff chose "Do not add to patient chart". The fax is
 * already in the outgoing queue by then, so a failed chart note never makes the fax look failed, which could lead
 * staff to send it again. Instead the result page gets a separate {@code faxNoteFailed} flag and warns that the
 * note wasn't charted. When some faxes were queued and others failed, the note records only the queued ones, and
 * the result page gets a {@code faxNoteListsQueuedOnly} flag to say so.</p>
 *
 * @since 2026-12-02
 */
@DisplayName("Fax2Action queue")
@Tag("unit")
@Tag("fast")
@Tag("fax")
class Fax2ActionQueueUnitTest extends OpenOUnitTestBase {

    private static final int DOCUMENT_NO = 15;
    private static final int EFORM_FDID = 412;
    private static final int DEMOGRAPHIC_NO = 3001;
    private static final String FAX_FILE_PATH = "/usr/local/tomcat/temp/tempPDF1/combinedPDF_1.pdf";

    private SecurityInfoManager securityInfoManager;
    private DocumentManager documentManager;
    private FaxManager faxManager;
    private FaxNoteManager faxNoteManager;
    private MockedStatic<ServletActionContext> servletActionContext;
    private MockHttpServletRequest request;
    private LoggedInInfo loggedInInfo;
    private Document document;
    private List<FaxJob> faxJobs;

    @BeforeEach
    void setUp() {
        securityInfoManager = createAndRegisterMock(SecurityInfoManager.class);
        documentManager = createAndRegisterMock(DocumentManager.class);
        faxManager = createAndRegisterMock(FaxManager.class);
        createAndRegisterMock(DocumentAttachmentManager.class);
        faxNoteManager = createAndRegisterMock(FaxNoteManager.class);

        loggedInInfo = new LoggedInInfo();
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(loggedInInfo.LOGGED_IN_INFO_KEY, loggedInInfo);
        request = new MockHttpServletRequest();
        request.setSession(session);
        request.setParameter("method", "queue");
        servletActionContext = mockStatic(ServletActionContext.class);
        servletActionContext.when(ServletActionContext::getRequest).thenReturn(request);
        servletActionContext.when(ServletActionContext::getResponse).thenReturn(new MockHttpServletResponse());

        // A user who may fax and open the patient's record; the document passes the send rule (the mocked
        // checkSendable does nothing), and the fax manager queues one fax
        when(securityInfoManager.hasPrivilege(eq(loggedInInfo), eq("_fax"), eq("w"), isNull(String.class))).thenReturn(true);
        when(securityInfoManager.isAllowedAccessToPatientRecord(loggedInInfo, DEMOGRAPHIC_NO)).thenReturn(true);
        document = new Document(DOCUMENT_NO);
        when(documentManager.getDocument(loggedInInfo, DOCUMENT_NO)).thenReturn(document);
        FaxJob faxJob = new FaxJob();
        faxJob.setId(341);
        faxJob.setStatus(FaxJob.STATUS.WAITING);
        faxJobs = List.of(faxJob);
        when(faxManager.createAndSaveFaxJob(eq(loggedInInfo), any())).thenReturn(faxJobs);
    }

    @AfterEach
    void tearDown() {
        servletActionContext.close();
    }

    // The fax window's Send, with the given chart option
    private Fax2Action fax(TransactionType transactionType, int transactionId, String patientChartOption) {
        Fax2Action action = new Fax2Action();
        action.setTransactionType(transactionType.name());
        action.setTransactionId(transactionId);
        action.setDemographicNo(DEMOGRAPHIC_NO);
        action.setFaxFilePath(FAX_FILE_PATH);
        action.setRecipientFaxNumber("5550100177");
        action.setSenderFaxNumber("5550100100");
        action.setCoverpage("false");
        action.setPatientChartOption(patientChartOption);
        action.setInternalComment("FAKE internal comment");
        return action;
    }

    // A copy whose fax couldn't be queued, for example when its cover page couldn't be added
    private static FaxJob failedCopy() {
        FaxJob faxJob = new FaxJob();
        faxJob.setId(342);
        faxJob.setStatus(FaxJob.STATUS.ERROR);
        return faxJob;
    }

    private Fax2Action documentFax(String patientChartOption) {
        return fax(TransactionType.DOCUMENT, DOCUMENT_NO, patientChartOption);
    }

    @Nested
    @DisplayName("the document check at Send")
    class DocumentCheck {

        @Test
        @DisplayName("should check the document again for the window's patient, and queue the fax when it passes")
        void shouldCheckDocumentAgainAndQueue_whenDocumentStillSendable() throws Exception {
            String result = documentFax(EmailLog.ChartDisplayOption.WITHOUT_NOTE.getValue()).execute();

            assertThat(result).isEqualTo("preview");
            verify(documentManager).checkSendable(loggedInInfo, document, DEMOGRAPHIC_NO);
            verify(faxManager).createAndSaveFaxJob(eq(loggedInInfo), any());
        }

        @Test
        @DisplayName("should queue and chart nothing, remove the window's pages, and show the reason when the document can't be sent")
        void shouldRefuseAndQueueNothing_whenDocumentNoLongerSendable() throws Exception {
            doThrow(new DocumentNotSendableException("It isn't linked to this patient."))
                    .when(documentManager).checkSendable(loggedInInfo, document, DEMOGRAPHIC_NO);

            String result = documentFax(EmailLog.ChartDisplayOption.WITH_FULL_NOTE.getValue()).execute();

            assertThat(result).isEqualTo("popupError");
            assertThat(request.getAttribute("errorMessage"))
                    .isEqualTo("This document cannot be faxed.\n\nIt isn't linked to this patient.");
            verify(faxManager).flush(loggedInInfo, FAX_FILE_PATH);
            verify(faxManager, never()).createAndSaveFaxJob(any(), any());
            verifyNoInteractions(faxNoteManager);
        }

        @Test
        @DisplayName("should not check a document when an eForm is faxed")
        void shouldNotCheckDocument_whenEFormFaxed() {
            String result = fax(TransactionType.EFORM, EFORM_FDID, EmailLog.ChartDisplayOption.WITHOUT_NOTE.getValue()).execute();

            assertThat(result).isEqualTo("preview");
            verifyNoInteractions(documentManager);
        }
    }

    @Nested
    @DisplayName("the Fax Note")
    class FaxNote {

        @Test
        @DisplayName("should chart the Fax Note, with no warning, when the fax is queued")
        void shouldChartFaxNote_whenFaxQueued() {
            String result = documentFax(EmailLog.ChartDisplayOption.WITH_FULL_NOTE.getValue()).execute();

            assertThat(result).isEqualTo("preview");
            assertThat(request.getAttribute("faxSuccessful")).isEqualTo(true);
            assertThat(request.getAttribute("faxNoteFailed")).isNull();
            assertThat(request.getAttribute("faxNoteListsQueuedOnly")).isNull();
            verify(faxNoteManager).addFaxNote(loggedInInfo, TransactionType.DOCUMENT, DOCUMENT_NO, DEMOGRAPHIC_NO, faxJobs,
                    false, null, "FAKE internal comment");
        }

        @Test
        @DisplayName("should chart the Fax Note and say it lists only the queued faxes when a copy failed")
        void shouldSayNoteListsQueuedOnly_whenCopyFailed() {
            List<FaxJob> someFailed = List.of(faxJobs.get(0), failedCopy());
            when(faxManager.createAndSaveFaxJob(eq(loggedInInfo), any())).thenReturn(someFailed);

            documentFax(EmailLog.ChartDisplayOption.WITH_FULL_NOTE.getValue()).execute();

            assertThat(request.getAttribute("faxSuccessful")).isEqualTo(false);
            assertThat(request.getAttribute("faxNoteListsQueuedOnly")).isEqualTo(true);
            verify(faxNoteManager).addFaxNote(loggedInInfo, TransactionType.DOCUMENT, DOCUMENT_NO, DEMOGRAPHIC_NO, someFailed,
                    false, null, "FAKE internal comment");
        }

        @Test
        @DisplayName("should warn only that the note wasn't charted when a copy failed and the Fax Note fails")
        void shouldOnlyWarnNoteFailed_whenCopyFailedAndFaxNoteFails() {
            when(faxManager.createAndSaveFaxJob(eq(loggedInInfo), any())).thenReturn(List.of(faxJobs.get(0), failedCopy()));
            doThrow(new IllegalStateException("FAKE database error")).when(faxNoteManager)
                    .addFaxNote(any(), any(), anyInt(), anyInt(), any(), anyBoolean(), any(), any());

            documentFax(EmailLog.ChartDisplayOption.WITH_FULL_NOTE.getValue()).execute();

            assertThat(request.getAttribute("faxNoteFailed")).isEqualTo(true);
            assertThat(request.getAttribute("faxNoteListsQueuedOnly")).isNull();
        }

        @Test
        @DisplayName("should chart nothing when every fax failed")
        void shouldChartNothing_whenEveryFaxFailed() {
            when(faxManager.createAndSaveFaxJob(eq(loggedInInfo), any())).thenReturn(List.of(failedCopy()));

            documentFax(EmailLog.ChartDisplayOption.WITH_FULL_NOTE.getValue()).execute();

            assertThat(request.getAttribute("faxSuccessful")).isEqualTo(false);
            assertThat(request.getAttribute("faxNoteListsQueuedOnly")).isNull();
            verify(faxNoteManager, never()).addFaxNote(any(), any(), anyInt(), anyInt(), any(), anyBoolean(), any(), any());
        }

        @Test
        @DisplayName("should still report the fax as queued, and warn that the note wasn't charted, when the Fax Note fails")
        void shouldWarnButReportFaxQueued_whenFaxNoteFails() {
            doThrow(new IllegalStateException("FAKE database error")).when(faxNoteManager)
                    .addFaxNote(any(), any(), anyInt(), anyInt(), any(), anyBoolean(), any(), any());

            String result = documentFax(EmailLog.ChartDisplayOption.WITH_FULL_NOTE.getValue()).execute();

            assertThat(result).isEqualTo("preview");
            assertThat(request.getAttribute("faxSuccessful")).isEqualTo(true);
            assertThat(request.getAttribute("faxJobList")).isEqualTo(faxJobs);
            assertThat(request.getAttribute("faxNoteFailed")).isEqualTo(true);
        }

        @Test
        @DisplayName("should chart nothing, with no warning, when staff chose not to add it to the chart")
        void shouldChartNothing_whenStaffChoseNoNote() {
            documentFax(EmailLog.ChartDisplayOption.WITHOUT_NOTE.getValue()).execute();

            assertThat(request.getAttribute("faxSuccessful")).isEqualTo(true);
            assertThat(request.getAttribute("faxNoteFailed")).isNull();
            verify(faxNoteManager, never()).addFaxNote(any(), any(), anyInt(), anyInt(), any(), anyBoolean(), any(), any());
        }
    }
}
