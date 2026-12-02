package ca.openosp.openo.fax.action;

import ca.openosp.openo.commn.model.EmailLog;
import ca.openosp.openo.commn.model.FaxJob;
import ca.openosp.openo.documentManager.DocumentAttachmentManager;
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
import static org.mockito.Mockito.when;

/**
 * Tests for the Fax Note step of {@link Fax2Action#queue()}: the fax window's Send for an eForm or a document.
 *
 * <p>The contract: once the fax is queued, a Fax Note is charted unless staff chose "Do not add to patient chart".
 * The fax is already in the outgoing queue by then, so a failed chart note never makes the fax look failed, which
 * could lead staff to send it again. Instead the result page gets a separate {@code faxNoteFailed} flag and warns
 * that the note wasn't charted.</p>
 *
 * @since 2026-12-02
 */
@DisplayName("Fax2Action queue: the Fax Note")
@Tag("unit")
@Tag("fast")
@Tag("fax")
class Fax2ActionQueueFaxNoteUnitTest extends OpenOUnitTestBase {

    private static final int DOCUMENT_NO = 15;
    private static final int DEMOGRAPHIC_NO = 3001;

    private SecurityInfoManager securityInfoManager;
    private FaxManager faxManager;
    private FaxNoteManager faxNoteManager;
    private MockedStatic<ServletActionContext> servletActionContext;
    private MockHttpServletRequest request;
    private LoggedInInfo loggedInInfo;
    private List<FaxJob> faxJobs;

    @BeforeEach
    void setUp() {
        securityInfoManager = createAndRegisterMock(SecurityInfoManager.class);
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

        // A user who may fax and open the patient's record; the fax manager queues one fax
        when(securityInfoManager.hasPrivilege(eq(loggedInInfo), eq("_fax"), eq("w"), isNull(String.class))).thenReturn(true);
        when(securityInfoManager.isAllowedAccessToPatientRecord(loggedInInfo, DEMOGRAPHIC_NO)).thenReturn(true);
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

    // The fax window's Send for a document, with the given chart option
    private Fax2Action documentFax(String patientChartOption) {
        Fax2Action action = new Fax2Action();
        action.setTransactionType("DOCUMENT");
        action.setTransactionId(DOCUMENT_NO);
        action.setDemographicNo(DEMOGRAPHIC_NO);
        action.setFaxFilePath("/usr/local/tomcat/temp/tempPDF1/combinedPDF_1.pdf");
        action.setRecipientFaxNumber("5550100177");
        action.setSenderFaxNumber("5550100100");
        action.setCoverpage("false");
        action.setPatientChartOption(patientChartOption);
        action.setInternalComment("FAKE internal comment");
        return action;
    }

    @Test
    @DisplayName("should chart the Fax Note, with no warning, when the fax is queued")
    void shouldChartFaxNote_whenFaxQueued() {
        String result = documentFax(EmailLog.ChartDisplayOption.WITH_FULL_NOTE.getValue()).execute();

        assertThat(result).isEqualTo("preview");
        assertThat(request.getAttribute("faxSuccessful")).isEqualTo(true);
        assertThat(request.getAttribute("faxNoteFailed")).isNull();
        verify(faxNoteManager).addFaxNote(loggedInInfo, TransactionType.DOCUMENT, DOCUMENT_NO, DEMOGRAPHIC_NO, faxJobs,
                false, null, "FAKE internal comment");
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
