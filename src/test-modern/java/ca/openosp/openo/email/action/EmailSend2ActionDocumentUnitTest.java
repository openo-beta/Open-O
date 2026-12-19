package ca.openosp.openo.email.action;

import ca.openosp.openo.commn.exception.DocumentNotSendableException;
import ca.openosp.openo.commn.model.Document;
import ca.openosp.openo.commn.model.EmailAttachment;
import ca.openosp.openo.commn.model.EmailLog;
import ca.openosp.openo.commn.model.EmailLog.EmailStatus;
import ca.openosp.openo.commn.model.enumerator.DocumentType;
import ca.openosp.openo.email.core.EmailComposeStore;
import ca.openosp.openo.managers.DocumentManager;
import ca.openosp.openo.managers.EformDataManager;
import ca.openosp.openo.managers.EmailManager;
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
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Tests for the document check at Send in {@link EmailSend2Action}: the OSCAR Email window's Send for a document
 * emailed from the document view.
 *
 * <p>The contract: the document is checked again with the document manager's rule for sending a document, for the
 * patient stored with the compose page, since it may have been deleted or moved to another patient's chart after
 * the page opened. When it no longer passes, nothing is sent and the page shows the fixed reason and closes. This
 * holds whichever Send the page's key reaches. Other emails, such as a resend from Manage Emails, aren't checked
 * this way.</p>
 *
 * @since 2026-12-02
 */
@DisplayName("EmailSend2Action document email")
@Tag("unit")
@Tag("fast")
@Tag("email")
class EmailSend2ActionDocumentUnitTest extends OpenOUnitTestBase {

    private static final int DOCUMENT_NO = 15;
    private static final int DEMOGRAPHIC_NO = 3001;

    private DocumentManager documentManager;
    private EmailManager emailManager;
    private MockedStatic<ServletActionContext> servletActionContext;
    private MockHttpServletRequest request;
    private MockHttpSession session;
    private LoggedInInfo loggedInInfo;
    private Document document;
    private List<EmailAttachment> attachments;

    @BeforeEach
    void setUp() {
        documentManager = createAndRegisterMock(DocumentManager.class);
        emailManager = createAndRegisterMock(EmailManager.class);
        createAndRegisterMock(EformDataManager.class);

        loggedInInfo = new LoggedInInfo();
        session = new MockHttpSession();
        session.setAttribute(loggedInInfo.LOGGED_IN_INFO_KEY, loggedInInfo);
        request = new MockHttpServletRequest();
        request.setSession(session);
        servletActionContext = mockStatic(ServletActionContext.class);
        servletActionContext.when(ServletActionContext::getRequest).thenReturn(request);
        servletActionContext.when(ServletActionContext::getResponse).thenReturn(new MockHttpServletResponse());

        // The document passes the send rule (the mocked checkSendable does nothing), and the email goes out
        document = new Document(DOCUMENT_NO);
        when(documentManager.getDocument(loggedInInfo, DOCUMENT_NO)).thenReturn(document);
        attachments = List.of(new EmailAttachment("fake_mri_head.pdf", "/var/lib/OscarDocument/oscar/document/fake_mri_head.pdf",
                DocumentType.DOC, DOCUMENT_NO, 1024L));
        EmailLog sent = new EmailLog();
        sent.setStatus(EmailStatus.SUCCESS);
        when(emailManager.sendEmail(eq(loggedInInfo), any())).thenReturn(sent);
    }

    @AfterEach
    void tearDown() {
        servletActionContext.close();
    }

    // The compose page's Send, for the email stored under the given key
    private String send(String method, String composeKey) {
        request.setParameter("method", method);
        request.setParameter("composeKey", composeKey);
        return new EmailSend2Action().execute();
    }

    private String documentEmailKey() {
        return EmailComposeStore.putDocument(session, DEMOGRAPHIC_NO, attachments);
    }

    private void documentNoLongerSendable() throws DocumentNotSendableException {
        doThrow(new DocumentNotSendableException("It has been deleted."))
                .when(documentManager).checkSendable(loggedInInfo, document, DEMOGRAPHIC_NO);
    }

    @Test
    @DisplayName("should check the document again for the page's patient, and send it when it passes")
    void shouldCheckDocumentAgainAndSend_whenDocumentStillSendable() throws Exception {
        String result = send("sendDirectEmail", documentEmailKey());

        assertThat(result).isEqualTo("success");
        assertThat(request.getAttribute("isEmailSuccessful")).isEqualTo(true);
        verify(documentManager).checkSendable(loggedInInfo, document, DEMOGRAPHIC_NO);
        verify(emailManager).sendEmail(eq(loggedInInfo), any());
    }

    @Test
    @DisplayName("should send nothing, and show the reason, when the document can't be sent")
    void shouldSendNothingAndShowReason_whenDocumentNoLongerSendable() throws Exception {
        documentNoLongerSendable();

        String result = send("sendDirectEmail", documentEmailKey());

        assertThat(result).isEqualTo("success");
        assertThat(request.getAttribute("isEmailError")).isEqualTo(true);
        assertThat(request.getAttribute("emailErrorMessage")).isEqualTo("This document cannot be emailed.\\n\\nIt has been deleted.");
        verifyNoInteractions(emailManager);
    }

    @Test
    @DisplayName("should send nothing when the document can't be sent and its key reaches the eForm Send")
    void shouldSendNothing_whenDocumentKeyReachesEFormSend() throws Exception {
        documentNoLongerSendable();

        send("sendEFormEmail", documentEmailKey());

        assertThat(request.getAttribute("isEmailError")).isEqualTo(true);
        verifyNoInteractions(emailManager);
    }

    @Test
    @DisplayName("should not check documents when a Manage Emails resend is sent")
    void shouldNotCheckDocuments_whenResendSent() {
        String result = send("sendDirectEmail", EmailComposeStore.putDirect(session, DEMOGRAPHIC_NO, attachments));

        assertThat(result).isEqualTo("success");
        verifyNoInteractions(documentManager);
        verify(emailManager).sendEmail(eq(loggedInInfo), any());
    }
}
