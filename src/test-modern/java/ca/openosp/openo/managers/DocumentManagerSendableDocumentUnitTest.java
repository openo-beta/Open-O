package ca.openosp.openo.managers;

import ca.openosp.openo.commn.dao.CtlDocumentDao;
import ca.openosp.openo.commn.dao.OscarLogDao;
import ca.openosp.openo.commn.exception.DocumentNotSendableException;
import ca.openosp.openo.commn.model.CtlDocument;
import ca.openosp.openo.commn.model.CtlDocumentPK;
import ca.openosp.openo.commn.model.Document;
import ca.openosp.openo.commn.model.Provider;
import ca.openosp.openo.log.LogAction;
import ca.openosp.openo.test.unit.OpenOUnitTestBase;
import ca.openosp.openo.utility.LoggedInInfo;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Tests for the document manager's rule for sending a document from the document view:
 * {@link DocumentManagerImpl#getLinkedDemographicNo(LoggedInInfo, Integer)} and
 * {@link DocumentManagerImpl#checkSendable(LoggedInInfo, Document, int)}.
 *
 * <p>The contract: a document has one {@code ctl_document} link, and counts as filed to a patient only when
 * that link is a demographic link to a real patient. An uploaded document is linked to patient -1 until staff
 * save a patient, and a document in a provider's inbox is linked to that provider. A document can be faxed or
 * emailed only by a user with the eChart documents right that rendering it needs, who may read the linked
 * patient's documents and open the patient's record; only when it isn't deleted; and only for the patient the
 * document view showed, so a document moved to another chart since isn't sent. The deleted and other-patient
 * checks come after the access checks.</p>
 *
 * @since 2026-11-25
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("DocumentManager rule for sending a document")
@Tag("unit")
@Tag("fast")
@Tag("manager")
@Tag("document")
class DocumentManagerSendableDocumentUnitTest extends OpenOUnitTestBase {

    private static final int DOCUMENT_NO = 15;
    private static final int DEMOGRAPHIC_NO = 3001;
    private static final int OTHER_DEMOGRAPHIC_NO = 3002;

    @Mock
    private SecurityInfoManager securityInfoManager;

    @Mock
    private CtlDocumentDao ctlDocumentDao;

    @InjectMocks
    private DocumentManagerImpl documentManager;

    private LoggedInInfo loggedInInfo;

    private MockedStatic<LogAction> logActionMock;

    @BeforeEach
    void setUp() {
        // LogAction's static initializer gets OscarLogDao from SpringUtils, so register it before mocking LogAction
        registerMock(OscarLogDao.class, mock(OscarLogDao.class));
        logActionMock = mockStatic(LogAction.class);
        loggedInInfo = new LoggedInInfo();
        loggedInInfo.setLoggedInProvider(new Provider("999998"));
        when(securityInfoManager.hasPrivilege(any(), eq("_edoc"), eq("r"), anyString())).thenReturn(true);
        when(securityInfoManager.hasPrivilege(any(), eq("_edoc"), eq(SecurityInfoManager.READ), anyInt())).thenReturn(true);
        when(securityInfoManager.isAllowedAccessToPatientRecord(any(), eq(DEMOGRAPHIC_NO))).thenReturn(true);
        givenEchartDocumentsRight(true);
    }

    // The right DocumentManager.renderDocument needs, which sending a document needs too
    private void givenEchartDocumentsRight(boolean granted) {
        when(securityInfoManager.hasPrivilege(any(), eq("_newCasemgmt.documents"), eq(SecurityInfoManager.READ),
                isNull(String.class))).thenReturn(granted);
    }

    @AfterEach
    void tearDown() {
        logActionMock.close();
    }

    private void givenLink(String module, int moduleId) {
        CtlDocument link = new CtlDocument();
        link.setId(new CtlDocumentPK(module, moduleId, DOCUMENT_NO));
        when(ctlDocumentDao.getCtrlDocument(DOCUMENT_NO)).thenReturn(link);
    }

    private static Document document(char status) {
        Document document = new Document(DOCUMENT_NO);
        document.setStatus(status);
        return document;
    }

    @Nested
    @DisplayName("getLinkedDemographicNo")
    class GetLinkedDemographicNo {

        @Test
        @DisplayName("should return the patient when the document is filed to a patient")
        void shouldReturnPatient_whenDocumentIsFiledToPatient() {
            givenLink("demographic", DEMOGRAPHIC_NO);

            assertThat(documentManager.getLinkedDemographicNo(loggedInInfo, DOCUMENT_NO)).isEqualTo(DEMOGRAPHIC_NO);
        }

        @Test
        @DisplayName("should return null when an uploaded document has no patient saved yet")
        void shouldReturnNull_whenDocumentIsLinkedToNoPatient() {
            givenLink("demographic", -1);

            assertThat(documentManager.getLinkedDemographicNo(loggedInInfo, DOCUMENT_NO)).isNull();
        }

        @Test
        @DisplayName("should return null when the document is in a provider's inbox")
        void shouldReturnNull_whenDocumentIsInProviderInbox() {
            givenLink("providers", 999998);

            assertThat(documentManager.getLinkedDemographicNo(loggedInInfo, DOCUMENT_NO)).isNull();
        }

        @Test
        @DisplayName("should return null when the document has no link")
        void shouldReturnNull_whenDocumentHasNoLink() {
            when(ctlDocumentDao.getCtrlDocument(DOCUMENT_NO)).thenReturn(null);

            assertThat(documentManager.getLinkedDemographicNo(loggedInInfo, DOCUMENT_NO)).isNull();
        }

        @Test
        @DisplayName("should refuse when the user can't read documents")
        void shouldThrow_whenUserCannotReadDocuments() {
            when(securityInfoManager.hasPrivilege(any(), eq("_edoc"), eq("r"), anyString())).thenReturn(false);
            givenLink("demographic", DEMOGRAPHIC_NO);

            assertThatThrownBy(() -> documentManager.getLinkedDemographicNo(loggedInInfo, DOCUMENT_NO))
                    .isInstanceOf(RuntimeException.class)
                    .hasMessageContaining("_edoc");
        }

        @Test
        @DisplayName("should not write an audit row, since the document view looks the link up on every load")
        void shouldNotWriteAuditRow_whenLookingUpLink() {
            givenLink("demographic", DEMOGRAPHIC_NO);

            documentManager.getLinkedDemographicNo(loggedInInfo, DOCUMENT_NO);

            logActionMock.verifyNoInteractions();
        }
    }

    @Nested
    @DisplayName("checkSendable")
    class CheckSendable {

        @Test
        @DisplayName("should accept an active document filed to the patient the view showed, whom the user may open")
        void shouldAccept_whenDocumentIsSendable() {
            givenLink("demographic", DEMOGRAPHIC_NO);

            assertThatCode(() -> documentManager.checkSendable(loggedInInfo, document('A'), DEMOGRAPHIC_NO))
                    .doesNotThrowAnyException();
        }

        @Test
        @DisplayName("should refuse when the document is now filed to another patient than the view showed")
        void shouldRefuse_whenDocumentIsFiledToAnotherPatient() {
            givenLink("demographic", OTHER_DEMOGRAPHIC_NO);
            when(securityInfoManager.isAllowedAccessToPatientRecord(any(), eq(OTHER_DEMOGRAPHIC_NO))).thenReturn(true);

            assertThatThrownBy(() -> documentManager.checkSendable(loggedInInfo, document('A'), DEMOGRAPHIC_NO))
                    .isInstanceOf(DocumentNotSendableException.class)
                    .hasMessage("It isn't linked to this patient.");
        }

        @Test
        @DisplayName("should not say the document moved to a user who can't open the patient it moved to")
        void shouldThrowSecurityException_beforeSayingFiledToAnotherPatient() {
            givenLink("demographic", OTHER_DEMOGRAPHIC_NO);
            when(securityInfoManager.isAllowedAccessToPatientRecord(any(), eq(OTHER_DEMOGRAPHIC_NO))).thenReturn(false);

            assertThatThrownBy(() -> documentManager.checkSendable(loggedInInfo, document('A'), DEMOGRAPHIC_NO))
                    .isInstanceOf(SecurityException.class);
        }

        @Test
        @DisplayName("should refuse as deleted when the document wasn't found")
        void shouldRefuseAsDeleted_whenDocumentIsMissing() {
            assertThatThrownBy(() -> documentManager.checkSendable(loggedInInfo, null, DEMOGRAPHIC_NO))
                    .isInstanceOf(DocumentNotSendableException.class)
                    .hasMessage("It has been deleted.");
        }

        @Test
        @DisplayName("should refuse as deleted when the document is deleted")
        void shouldRefuseAsDeleted_whenDocumentIsDeleted() {
            givenLink("demographic", DEMOGRAPHIC_NO);

            assertThatThrownBy(() -> documentManager.checkSendable(loggedInInfo, document('D'), DEMOGRAPHIC_NO))
                    .isInstanceOf(DocumentNotSendableException.class)
                    .hasMessage("It has been deleted.");
        }

        @Test
        @DisplayName("should refuse as unlinked when an uploaded document has no patient saved yet")
        void shouldRefuseAsUnlinked_whenDocumentIsLinkedToNoPatient() {
            givenLink("demographic", -1);

            assertThatThrownBy(() -> documentManager.checkSendable(loggedInInfo, document('A'), DEMOGRAPHIC_NO))
                    .isInstanceOf(DocumentNotSendableException.class)
                    .hasMessage("It isn't linked to a patient.");
        }

        @Test
        @DisplayName("should refuse as unlinked when the document is in a provider's inbox")
        void shouldRefuseAsUnlinked_whenDocumentIsInProviderInbox() {
            givenLink("providers", 999998);

            assertThatThrownBy(() -> documentManager.checkSendable(loggedInInfo, document('A'), DEMOGRAPHIC_NO))
                    .isInstanceOf(DocumentNotSendableException.class)
                    .hasMessage("It isn't linked to a patient.");
        }

        @Test
        @DisplayName("should refuse when the user can't read this patient's documents")
        void shouldThrowSecurityException_whenUserCannotReadPatientDocuments() {
            givenLink("demographic", DEMOGRAPHIC_NO);
            when(securityInfoManager.hasPrivilege(any(), eq("_edoc"), eq(SecurityInfoManager.READ), anyInt())).thenReturn(false);

            assertThatThrownBy(() -> documentManager.checkSendable(loggedInInfo, document('A'), DEMOGRAPHIC_NO))
                    .isInstanceOf(SecurityException.class)
                    .hasMessageContaining("_edoc");
        }

        @Test
        @DisplayName("should refuse when the user can't open the patient's record")
        void shouldThrowSecurityException_whenUserCannotOpenPatientRecord() {
            givenLink("demographic", DEMOGRAPHIC_NO);
            when(securityInfoManager.isAllowedAccessToPatientRecord(any(), eq(DEMOGRAPHIC_NO))).thenReturn(false);

            assertThatThrownBy(() -> documentManager.checkSendable(loggedInInfo, document('A'), DEMOGRAPHIC_NO))
                    .isInstanceOf(SecurityException.class);
        }

        @Test
        @DisplayName("should not say a document is deleted to a user who can't open its patient")
        void shouldThrowSecurityException_beforeSayingDeleted() {
            givenLink("demographic", DEMOGRAPHIC_NO);
            when(securityInfoManager.isAllowedAccessToPatientRecord(any(), eq(DEMOGRAPHIC_NO))).thenReturn(false);

            assertThatThrownBy(() -> documentManager.checkSendable(loggedInInfo, document('D'), DEMOGRAPHIC_NO))
                    .isInstanceOf(SecurityException.class);
        }

        @Test
        @DisplayName("should refuse, before looking up the patient, when the user may not read eChart documents")
        void shouldThrowSecurityException_whenUserCannotReadEchartDocuments() {
            givenLink("demographic", DEMOGRAPHIC_NO);
            givenEchartDocumentsRight(false);

            assertThatThrownBy(() -> documentManager.checkSendable(loggedInInfo, document('A'), DEMOGRAPHIC_NO))
                    .isInstanceOf(SecurityException.class)
                    .hasMessageContaining("_newCasemgmt.documents");
            verify(ctlDocumentDao, never()).getCtrlDocument(anyInt());
        }
    }
}
