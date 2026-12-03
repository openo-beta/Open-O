package ca.openosp.openo.managers;

import ca.openosp.openo.casemgmt.dao.CaseManagementNoteLinkDAO;
import ca.openosp.openo.casemgmt.model.CaseManagementNote;
import ca.openosp.openo.casemgmt.model.CaseManagementNoteLink;
import ca.openosp.openo.casemgmt.service.CaseManagementManager;
import ca.openosp.openo.commn.dao.ConsultationRequestDao;
import ca.openosp.openo.commn.dao.FaxClientLogDao;
import ca.openosp.openo.commn.dao.FaxConfigDao;
import ca.openosp.openo.commn.dao.FaxJobDao;
import ca.openosp.openo.commn.model.ConsultationRequest;
import ca.openosp.openo.commn.model.Document;
import ca.openosp.openo.commn.model.EFormData;
import ca.openosp.openo.commn.model.FaxClientLog;
import ca.openosp.openo.commn.model.FaxConfig;
import ca.openosp.openo.commn.model.FaxJob;
import ca.openosp.openo.commn.model.Provider;
import ca.openosp.openo.documentManager.DocumentAttachmentManager;
import ca.openosp.openo.documentManager.SentAttachments;
import ca.openosp.openo.fax.core.FaxRecipient;
import ca.openosp.openo.managers.FaxManager.TransactionType;
import ca.openosp.openo.managers.FaxNoteManager.SentFax;
import ca.openosp.openo.test.unit.OpenOUnitTestBase;
import ca.openosp.openo.utility.LoggedInInfo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.GregorianCalendar;
import java.util.List;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Tests for {@link FaxNoteManagerImpl}: {@link FaxNoteManager#addFaxNote(LoggedInInfo, TransactionType, int, int, List, boolean, String, String)},
 * the Fax Note added when a consultation request, eForm or document is faxed from the OSCAR Fax window, and
 * {@link FaxNoteManager#getSentFax(LoggedInInfo, long)}, which reads the fax back for the note's View.
 *
 * <p>The contract: the note is saved as a signed note in the patient's chart through
 * {@link CaseManagementManager#saveSignedNote(LoggedInInfo, int, String)} and linked to each fax job, the recipient's
 * first, which makes it a Fax Note; it isn't linked to what was faxed, since OpenO reads the newest note linked to a
 * document as the annotation. Laid out like the Email Note, it names what was faxed and the cover page comments, lists
 * the consultation request's or eForm's attachments, then the technical information (the fax account it went from,
 * the recipient and each copy as typed, the cover page, when it was queued and each fax's ID), an internal comment
 * when one was typed, and says the fax was queued, not sent, by the sender's signature name. Only a user who may use
 * the fax window and open the patient's record can add it, and only for a consultation request, eForm or document
 * that still exists and is filed to that patient. The fax window adds it when at least one fax was queued, unless
 * staff chose "Do not add to patient chart" ({@link FaxNoteManager#isFaxNoteWanted(List, String)}); a fax that failed
 * won't go out, so the note neither lists nor links it.</p>
 *
 * <p>Reading it back needs the fax window's right, access to the patient's record and the right to read what was
 * faxed, and gives what was faxed, the fax account, the recipient and the copies in the order they were sent.</p>
 *
 * @since 2026-11-26
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("FaxNoteManager Fax Note")
@Tag("unit")
@Tag("fast")
@Tag("manager")
@Tag("fax")
class FaxNoteManagerUnitTest extends OpenOUnitTestBase {

    private static final int DOCUMENT_NO = 15;
    private static final int EFORM_DATA_ID = 55;
    private static final int CONSULTATION_ID = 12;
    private static final int DEMOGRAPHIC_NO = 3001;
    private static final int OTHER_DEMOGRAPHIC_NO = 3002;
    private static final long NOTE_ID = 900L;
    private static final String CLINIC_FAX = "5550100100";
    private static final String QUEUED_AT = "Queued: \\d{2}:\\d{2} .+ on \\d{4}\\.\\d{2}\\.\\d{2}\n";
    private static final String QUEUED_LINE = "\\[Queued for sending on \\d{2}-[A-Z][a-z]{2}-\\d{4} \\d{1,2}:\\d{2}";

    @Mock
    private SecurityInfoManager securityInfoManager;

    @Mock
    private DocumentManager documentManager;

    @Mock
    private EformDataManager eformDataManager;

    @Mock
    private CaseManagementManager caseManagementManager;

    @Mock
    private ConsultationRequestDao consultationRequestDao;

    @Mock
    private DocumentAttachmentManager documentAttachmentManager;

    @Mock
    private FaxConfigDao faxConfigDao;

    @Mock
    private FaxJobDao faxJobDao;

    @Mock
    private FaxClientLogDao faxClientLogDao;

    @InjectMocks
    private FaxNoteManagerImpl faxNoteManager;

    private LoggedInInfo loggedInInfo;

    private EFormData eForm;

    private ConsultationRequest consultation;

    private FaxConfig faxAccount;

    @BeforeEach
    void setUp() {
        // A new CaseManagementNote looks up its link DAO
        createAndRegisterMock(CaseManagementNoteLinkDAO.class);

        loggedInInfo = new LoggedInInfo();
        loggedInInfo.setLoggedInProvider(new Provider("999998"));

        // Only the fax read right, which is all a consultation fax needs
        when(securityInfoManager.hasPrivilege(any(), eq("_fax"), eq(SecurityInfoManager.READ), isNull(String.class))).thenReturn(true);
        when(securityInfoManager.isAllowedAccessToPatientRecord(any(), eq(DEMOGRAPHIC_NO))).thenReturn(true);
        Document document = new Document(DOCUMENT_NO);
        document.setDocdesc("FAKE MRI head report");
        when(documentManager.getDocument(any(LoggedInInfo.class), eq(DOCUMENT_NO))).thenReturn(document);
        when(documentManager.getLinkedDemographicNo(any(LoggedInInfo.class), eq(DOCUMENT_NO))).thenReturn(DEMOGRAPHIC_NO);
        eForm = new EFormData();
        eForm.setId(EFORM_DATA_ID);
        eForm.setFormName("FAKE Referral letter");
        eForm.setDemographicId(DEMOGRAPHIC_NO);
        when(eformDataManager.findByFdid(any(LoggedInInfo.class), eq(EFORM_DATA_ID))).thenReturn(eForm);
        consultation = new ConsultationRequest();
        consultation.setDemographicId(DEMOGRAPHIC_NO);
        when(consultationRequestDao.find(CONSULTATION_ID)).thenReturn(consultation);
        when(caseManagementManager.getSignatureName(any())).thenReturn("FAKE-Sam Example");
        when(caseManagementManager.saveSignedNote(any(), anyInt(), anyString())).thenReturn(NOTE_ID);
        faxAccount = new FaxConfig();
        faxAccount.setFaxNumber(CLINIC_FAX);
        faxAccount.setAccountName("FAKE Clinic Fax");
        when(faxConfigDao.getConfigByNumber(CLINIC_FAX)).thenReturn(faxAccount);
        when(documentAttachmentManager.listConsultationAttachments(any(), anyString(), anyString())).thenReturn(new SentAttachments());
        when(documentAttachmentManager.listEFormAttachments(any(), anyString(), anyString())).thenReturn(new SentAttachments());
    }

    private void assertRefusedWithoutSaving(TransactionType transactionType, int transactionId, String message) {
        assertThatThrownBy(() -> faxNoteManager.addFaxNote(loggedInInfo, transactionType, transactionId, DEMOGRAPHIC_NO,
                oneRecipient(), false, null, null))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining(message);
        verify(caseManagementManager, never()).saveSignedNote(any(), anyInt(), anyString());
        verify(caseManagementManager, never()).saveNoteLink(any());
    }

    private static FaxJob job(int id, String recipient, String fax) {
        FaxJob faxJob = new FaxJob();
        faxJob.setId(id);
        faxJob.setRecipient(recipient);
        faxJob.setDestination(fax);
        faxJob.setFax_line(CLINIC_FAX);
        faxJob.setDemographicNo(DEMOGRAPHIC_NO);
        return faxJob;
    }

    // A fax job that couldn't be queued, for example when its cover page couldn't be added
    private static FaxJob failed(FaxJob faxJob) {
        faxJob.setStatus(FaxJob.STATUS.ERROR);
        return faxJob;
    }

    private static List<FaxJob> oneRecipient() {
        return List.of(job(317, "Dr. FAKE Neuro", "5550100144"));
    }

    private String addFaxNote(TransactionType transactionType, int transactionId, List<FaxJob> faxJobs,
                              boolean coverPage, String coverPageComments, String internalComment) {
        faxNoteManager.addFaxNote(loggedInInfo, transactionType, transactionId, DEMOGRAPHIC_NO, faxJobs, coverPage,
                coverPageComments, internalComment);
        ArgumentCaptor<String> text = ArgumentCaptor.forClass(String.class);
        verify(caseManagementManager).saveSignedNote(eq(loggedInInfo), eq(DEMOGRAPHIC_NO), text.capture());
        return text.getValue();
    }

    private String addFaxNote(List<FaxJob> faxJobs, boolean coverPage, String coverPageComments, String internalComment) {
        return addFaxNote(TransactionType.DOCUMENT, DOCUMENT_NO, faxJobs, coverPage, coverPageComments, internalComment);
    }

    private String addFaxNote(boolean coverPage, String coverPageComments, String internalComment) {
        return addFaxNote(oneRecipient(), coverPage, coverPageComments, internalComment);
    }

    @Nested
    @DisplayName("saving")
    class Saving {

        @Test
        @DisplayName("should save a signed note linked to each fax job, the recipient's first, not to what was faxed")
        void shouldLinkNoteToEachFaxJob_whenFaxIsQueued() {
            addFaxNote(List.of(job(317, "Dr. FAKE Neuro", "5550100144"), job(318, "FAKE Clinic", "5550100155")), false, null, null);

            ArgumentCaptor<CaseManagementNoteLink> links = ArgumentCaptor.forClass(CaseManagementNoteLink.class);
            verify(caseManagementManager, times(2)).saveNoteLink(links.capture());
            assertThat(links.getAllValues())
                    .extracting(CaseManagementNoteLink::getTableName, CaseManagementNoteLink::getTableId, CaseManagementNoteLink::getNoteId)
                    .containsExactly(tuple(CaseManagementNoteLink.FAX, 317L, NOTE_ID), tuple(CaseManagementNoteLink.FAX, 318L, NOTE_ID));
        }

        @Test
        @DisplayName("should link only the queued fax jobs when a copy failed, so View reopens only what went out")
        void shouldLinkOnlyQueuedFaxJobs_whenCopyFailed() {
            addFaxNote(List.of(job(317, "Dr. FAKE Neuro", "5550100144"), failed(job(318, "FAKE Clinic", "5550100155"))), false, null, null);

            ArgumentCaptor<CaseManagementNoteLink> links = ArgumentCaptor.forClass(CaseManagementNoteLink.class);
            verify(caseManagementManager).saveNoteLink(links.capture());
            assertThat(links.getValue().getTableId()).isEqualTo(317L);
        }

        @Test
        @DisplayName("should refuse without saving when no fax was queued")
        void shouldRefuse_whenNoFaxQueued() {
            assertThatThrownBy(() -> faxNoteManager.addFaxNote(loggedInInfo, TransactionType.DOCUMENT, DOCUMENT_NO,
                    DEMOGRAPHIC_NO, List.of(failed(job(317, "Dr. FAKE Neuro", "5550100144"))), false, null, null))
                    .isInstanceOf(IllegalArgumentException.class);
            verify(caseManagementManager, never()).saveSignedNote(any(), anyInt(), anyString());
            verify(caseManagementManager, never()).saveNoteLink(any());
        }

        @Test
        @DisplayName("should refuse without saving when the user may not use the fax window")
        void shouldRefuse_whenUserCannotUseFaxWindow() {
            when(securityInfoManager.hasPrivilege(any(), eq("_fax"), eq(SecurityInfoManager.READ), isNull(String.class))).thenReturn(false);

            assertThatThrownBy(() -> faxNoteManager.addFaxNote(loggedInInfo, TransactionType.DOCUMENT, DOCUMENT_NO,
                    DEMOGRAPHIC_NO, oneRecipient(), false, null, null))
                    .isInstanceOf(RuntimeException.class)
                    .hasMessageContaining("_fax");
            verify(caseManagementManager, never()).saveSignedNote(any(), anyInt(), anyString());
        }

        @Test
        @DisplayName("should refuse without saving when the user may not open the patient's record")
        void shouldRefuse_whenUserCannotOpenPatient() {
            when(securityInfoManager.isAllowedAccessToPatientRecord(any(), eq(DEMOGRAPHIC_NO))).thenReturn(false);

            assertThatThrownBy(() -> faxNoteManager.addFaxNote(loggedInInfo, TransactionType.CONSULTATION, CONSULTATION_ID,
                    DEMOGRAPHIC_NO, oneRecipient(), false, null, null))
                    .isInstanceOf(SecurityException.class);
            verify(caseManagementManager, never()).saveSignedNote(any(), anyInt(), anyString());
        }

        @Test
        @DisplayName("should refuse without saving when the document no longer exists")
        void shouldRefuse_whenDocumentIsGone() {
            when(documentManager.getDocument(any(LoggedInInfo.class), eq(DOCUMENT_NO))).thenReturn(null);

            assertRefusedWithoutSaving(TransactionType.DOCUMENT, DOCUMENT_NO, "Document 15 no longer exists");
        }

        @Test
        @DisplayName("should refuse without saving when the document was re-linked to another patient")
        void shouldRefuse_whenDocumentIsFiledToAnotherPatient() {
            when(documentManager.getLinkedDemographicNo(any(LoggedInInfo.class), eq(DOCUMENT_NO))).thenReturn(OTHER_DEMOGRAPHIC_NO);

            assertRefusedWithoutSaving(TransactionType.DOCUMENT, DOCUMENT_NO, "Document 15 isn't filed to the patient");
        }

        @Test
        @DisplayName("should refuse without saving when the document is no longer filed to a patient")
        void shouldRefuse_whenDocumentIsUnlinked() {
            when(documentManager.getLinkedDemographicNo(any(LoggedInInfo.class), eq(DOCUMENT_NO))).thenReturn(null);

            assertRefusedWithoutSaving(TransactionType.DOCUMENT, DOCUMENT_NO, "Document 15 isn't filed to the patient");
        }

        @Test
        @DisplayName("should refuse without saving when the eForm no longer exists")
        void shouldRefuse_whenEFormIsGone() {
            when(eformDataManager.findByFdid(any(LoggedInInfo.class), eq(EFORM_DATA_ID))).thenReturn(null);

            assertRefusedWithoutSaving(TransactionType.EFORM, EFORM_DATA_ID, "eForm 55 no longer exists");
        }

        @Test
        @DisplayName("should refuse without saving when the eForm belongs to another patient")
        void shouldRefuse_whenEFormIsFiledToAnotherPatient() {
            eForm.setDemographicId(OTHER_DEMOGRAPHIC_NO);

            assertRefusedWithoutSaving(TransactionType.EFORM, EFORM_DATA_ID, "eForm 55 isn't filed to the patient");
        }

        @Test
        @DisplayName("should refuse without saving when the consultation request no longer exists")
        void shouldRefuse_whenConsultationIsGone() {
            when(consultationRequestDao.find(CONSULTATION_ID)).thenReturn(null);

            assertRefusedWithoutSaving(TransactionType.CONSULTATION, CONSULTATION_ID, "Consultation request 12 no longer exists");
        }

        @Test
        @DisplayName("should refuse without saving when the consultation request belongs to another patient")
        void shouldRefuse_whenConsultationIsFiledToAnotherPatient() {
            consultation.setDemographicId(OTHER_DEMOGRAPHIC_NO);

            assertRefusedWithoutSaving(TransactionType.CONSULTATION, CONSULTATION_ID, "Consultation request 12 isn't filed to the patient");
        }

        @ParameterizedTest
        @EnumSource(value = TransactionType.class, names = {"FORM", "RX"})
        @DisplayName("should refuse without saving a fax the fax window doesn't send")
        void shouldRefuse_whenFaxWindowDoesNotSendType(TransactionType transactionType) {
            assertThatThrownBy(() -> faxNoteManager.addFaxNote(loggedInInfo, transactionType, 1, DEMOGRAPHIC_NO,
                    oneRecipient(), false, null, null))
                    .isInstanceOf(IllegalArgumentException.class);
            verify(caseManagementManager, never()).saveSignedNote(any(), anyInt(), anyString());
        }
    }

    @Nested
    @DisplayName("when the fax window adds it")
    class WhenWanted {

        @Test
        @DisplayName("should add the note when every fax was queued and staff chose to chart it")
        void shouldAddNote_whenAllQueuedAndCharted() {
            assertThat(FaxNoteManager.isFaxNoteWanted(List.of(job(1, "A", "1"), job(2, "B", "2")), "addFullNote")).isTrue();
        }

        @Test
        @DisplayName("should add the note when no chart option was posted, as the window charts by default")
        void shouldAddNote_whenNoChartOptionPosted() {
            assertThat(FaxNoteManager.isFaxNoteWanted(oneRecipient(), null)).isTrue();
        }

        @Test
        @DisplayName("should not add the note when staff chose not to add it to the chart")
        void shouldNotAddNote_whenStaffChoseNotTo() {
            assertThat(FaxNoteManager.isFaxNoteWanted(oneRecipient(), "doNotAddAsNote")).isFalse();
        }

        @Test
        @DisplayName("should add the note when some faxes were queued and another failed, since the queued ones go out")
        void shouldAddNote_whenSomeFaxesQueued() {
            assertThat(FaxNoteManager.isFaxNoteWanted(List.of(job(1, "A", "1"), failed(job(2, "B", "2"))), "addFullNote")).isTrue();
        }

        @Test
        @DisplayName("should not add the note when every fax failed")
        void shouldNotAddNote_whenEveryFaxFailed() {
            assertThat(FaxNoteManager.isFaxNoteWanted(List.of(failed(job(1, "A", "1")), failed(job(2, "B", "2"))), "addFullNote")).isFalse();
        }

        @Test
        @DisplayName("should not add the note when nothing was queued")
        void shouldNotAddNote_whenNothingQueued() {
            assertThat(FaxNoteManager.isFaxNoteWanted(List.of(), "addFullNote")).isFalse();
        }
    }

    @Nested
    @DisplayName("note text")
    class NoteText {

        @Test
        @DisplayName("should name the document, then the account, recipient, each copy and their Fax IDs, queued by the sender")
        void shouldListAccountRecipientCopiesAndFaxIds_whenFaxHasCopies() {
            String text = addFaxNote(List.of(job(317, "Dr. FAKE Neuro", "5550100144"), job(318, "FAKE Clinic", "5550100155"),
                    job(319, "", "5550100166")), false, null, null);

            assertThat(text).matches(Pattern.quote("Faxed document: FAKE MRI head report (ID: 15)\n\n"
                    + "***Technical Information***\n\n"
                    + "From: FAKE Clinic Fax (5550100100)\n"
                    + "To: Dr. FAKE Neuro (5550100144)\n"
                    + "Copy to: FAKE Clinic (5550100155)\n"
                    + "Copy to: 5550100166\n"
                    + "Cover page: No\n") + QUEUED_AT
                    + Pattern.quote("Fax IDs: 317, 318, 319\n\n") + QUEUED_LINE + " by FAKE-Sam Example\\]");
        }

        @Test
        @DisplayName("should lay out a consultation fax with its comments, attachments and internal comment like the Email Note")
        void shouldLayOutLikeEmailNote_whenConsultationHasEverything() {
            EFormData requisition = new EFormData();
            requisition.setId(56);
            requisition.setFormName("FAKE Lab requisition");
            requisition.setFormDate(new GregorianCalendar(2026, 10, 18).getTime());
            SentAttachments attachments = new SentAttachments();
            attachments.addEForm(requisition);
            when(documentAttachmentManager.listConsultationAttachments(any(), eq("12"), eq("3001"))).thenReturn(attachments);

            String text = addFaxNote(TransactionType.CONSULTATION, CONSULTATION_ID, oneRecipient(), true,
                    " Please see attached. ", " Sent at the patient's request. ");

            assertThat(text).matches(Pattern.quote("Faxed consultation request (ID: 12)\n\n"
                    + "Cover page comments:\nPlease see attached.\n\n"
                    + "***Attached Files***\n\n"
                    + "eForm: FAKE Lab requisition 2026.11.18 (ID: 56) \n\n"
                    + "***Technical Information***\n\n"
                    + "From: FAKE Clinic Fax (5550100100)\n"
                    + "To: Dr. FAKE Neuro (5550100144)\n"
                    + "Cover page: Yes\n") + QUEUED_AT
                    + Pattern.quote("Fax ID: 317\n\n***Internal Comment***\n\nSent at the patient's request.\n\n")
                    + QUEUED_LINE + " by FAKE-Sam Example\\]");
        }

        @Test
        @DisplayName("should name the eForm by its form name and list the eForm's attachments")
        void shouldNameEFormAndListItsAttachments_whenEFormIsFaxed() {
            String text = addFaxNote(TransactionType.EFORM, EFORM_DATA_ID, oneRecipient(), false, null, null);

            assertThat(text).startsWith("Faxed eForm: FAKE Referral letter (ID: 55)\n\n***Technical Information***\n\n");
            verify(documentAttachmentManager).listEFormAttachments(loggedInInfo, "55", "3001");
        }

        @Test
        @DisplayName("should leave out Attached Files when the consultation request has none")
        void shouldLeaveOutAttachedFiles_whenNoAttachments() {
            assertThat(addFaxNote(TransactionType.CONSULTATION, CONSULTATION_ID, oneRecipient(), false, null, null))
                    .startsWith("Faxed consultation request (ID: 12)\n\n***Technical Information***\n\n")
                    .doesNotContain("Attached Files");
        }

        @Test
        @DisplayName("should not look for attachments when a document is faxed, since it goes on its own")
        void shouldNotLookForAttachments_whenDocumentIsFaxed() {
            addFaxNote(false, null, null);

            verifyNoInteractions(documentAttachmentManager);
        }

        @Test
        @DisplayName("should show the fax account's number alone when the account has no name")
        void shouldShowNumberAlone_whenAccountHasNoName() {
            faxAccount.setAccountName(" ");

            assertThat(addFaxNote(false, null, null)).contains("\nFrom: 5550100100\n");
        }

        @Test
        @DisplayName("should show the fax account's number alone when the account can't be found")
        void shouldShowNumberAlone_whenAccountIsMissing() {
            when(faxConfigDao.getConfigByNumber(CLINIC_FAX)).thenReturn(null);

            assertThat(addFaxNote(false, null, null)).contains("\nFrom: 5550100100\n");
        }

        @Test
        @DisplayName("should leave out a copy that failed, from the recipients and the Fax IDs")
        void shouldLeaveOutFailedCopy_whenCopyFailed() {
            String text = addFaxNote(List.of(job(317, "Dr. FAKE Neuro", "5550100144"), failed(job(318, "FAKE Clinic", "5550100155")),
                    job(319, "FAKE Lab", "5550100166")), false, null, null);

            assertThat(text).contains("To: Dr. FAKE Neuro (5550100144)\nCopy to: FAKE Lab (5550100166)\nCover page: No\n")
                    .contains("Fax IDs: 317, 319\n")
                    .doesNotContain("5550100155").doesNotContain("318");
        }

        @Test
        @DisplayName("should list a queued copy as a copy, with no recipient line, when the recipient's fax failed")
        void shouldListCopyAsCopy_whenRecipientFailed() {
            String text = addFaxNote(List.of(failed(job(317, "Dr. FAKE Neuro", "5550100144")), job(318, "FAKE Clinic", "5550100155")),
                    false, null, null);

            assertThat(text).contains("From: FAKE Clinic Fax (5550100100)\nCopy to: FAKE Clinic (5550100155)\nCover page: No\n")
                    .contains("Fax ID: 318\n")
                    .doesNotContain("To: ").doesNotContain("Dr. FAKE Neuro");
        }

        @Test
        @DisplayName("should show a recipient name as typed, since queue stores it HTML-encoded")
        void shouldShowNameAsTyped_whenStoredHtmlEncoded() {
            assertThat(addFaxNote(List.of(job(317, "Dr. O&#39;FAKE &amp; Partners", "5550100144")), false, null, null))
                    .contains("To: Dr. O'FAKE & Partners (5550100144)");
        }

        @Test
        @DisplayName("should put the cover page comments under what was faxed when a cover page went")
        void shouldIncludeCoverPageComments_whenCoverPageWent() {
            assertThat(addFaxNote(true, "  Please call the patient.  ", null))
                    .startsWith("Faxed document: FAKE MRI head report (ID: 15)\n\nCover page comments:\nPlease call the patient.\n\n")
                    .contains("Cover page: Yes\n");
        }

        @Test
        @DisplayName("should leave out the comments when no cover page went")
        void shouldLeaveOutComments_whenNoCoverPage() {
            assertThat(addFaxNote(false, "Please call the patient.", null))
                    .contains("Cover page: No\n").doesNotContain("Please call");
        }

        @Test
        @DisplayName("should leave out blank cover page comments")
        void shouldLeaveOutComments_whenBlank() {
            assertThat(addFaxNote(true, "   ", null)).contains("Cover page: Yes\n").doesNotContain("Cover page comments");
        }

        @Test
        @DisplayName("should leave out a blank internal comment")
        void shouldLeaveOutInternalComment_whenBlank() {
            assertThat(addFaxNote(false, null, "  ")).doesNotContain("Internal Comment");
        }

        @Test
        @DisplayName("should leave out 'by' when the sender has no name")
        void shouldLeaveOutBy_whenSenderHasNoName() {
            when(caseManagementManager.getSignatureName(any())).thenReturn("");

            assertThat(addFaxNote(false, null, null)).matches("(?s).*\n" + QUEUED_LINE + "\\]");
        }
    }

    @Nested
    @DisplayName("reading it back for View")
    class ReadingBack {

        private CaseManagementNote note;

        private FaxClientLog faxClientLog;

        private FaxJob sent;

        private FaxJob copy;

        private CaseManagementNoteLink link(Integer tableName, long tableId) {
            return new CaseManagementNoteLink(tableName, tableId, NOTE_ID);
        }

        @BeforeEach
        void setUp() {
            note = new CaseManagementNote();
            note.setDemographic_no(String.valueOf(DEMOGRAPHIC_NO));
            when(caseManagementManager.getNote(String.valueOf(NOTE_ID))).thenReturn(note);
            when(caseManagementManager.getLinkByNote(NOTE_ID))
                    .thenReturn(List.of(link(CaseManagementNoteLink.FAX, 317), link(CaseManagementNoteLink.FAX, 318)));
            sent = job(317, "Dr. O&#39;FAKE", "5550100144");
            copy = job(318, "FAKE Clinic", "5550100155");
            // In no particular order, as the DAO may give them
            when(faxJobDao.findByIds(List.of(317, 318))).thenReturn(List.of(copy, sent));
            faxClientLog = new FaxClientLog();
            faxClientLog.setTransactionType("EFORM");
            faxClientLog.setRequestId(EFORM_DATA_ID);
            when(faxClientLogDao.findClientLogbyFaxId(317)).thenReturn(faxClientLog);
            when(securityInfoManager.hasPrivilege(any(), eq("_eform"), eq(SecurityInfoManager.READ), eq(DEMOGRAPHIC_NO))).thenReturn(true);
        }

        @Test
        @DisplayName("should give what was faxed, the fax account, the recipient as typed and the copies in order")
        void shouldReadBackFax_whenNoteIsFaxNote() {
            SentFax sentFax = faxNoteManager.getSentFax(loggedInInfo, NOTE_ID);

            assertThat(sentFax.transactionType()).isEqualTo(TransactionType.EFORM);
            assertThat(sentFax.transactionId()).isEqualTo(EFORM_DATA_ID);
            assertThat(sentFax.demographicNo()).isEqualTo(DEMOGRAPHIC_NO);
            assertThat(sentFax.senderFaxNumber()).isEqualTo(CLINIC_FAX);
            assertThat(sentFax.recipient()).extracting(FaxRecipient::getName, FaxRecipient::getFax)
                    .containsExactly("Dr. O'FAKE", "5550100144");
            assertThat(sentFax.copyToRecipients()).extracting(FaxRecipient::getName, FaxRecipient::getFax)
                    .containsExactly(tuple("FAKE Clinic", "5550100155"));
        }

        @Test
        @DisplayName("should need the consultation read right to reopen a consultation fax")
        void shouldCheckConsultationRight_whenConsultationWasFaxed() {
            faxClientLog.setTransactionType("CONSULTATION");
            faxClientLog.setRequestId(CONSULTATION_ID);

            assertThatThrownBy(() -> faxNoteManager.getSentFax(loggedInInfo, NOTE_ID))
                    .isInstanceOf(SecurityException.class)
                    .hasMessageContaining("_con");

            when(securityInfoManager.hasPrivilege(any(), eq("_con"), eq(SecurityInfoManager.READ), eq(DEMOGRAPHIC_NO))).thenReturn(true);
            assertThat(faxNoteManager.getSentFax(loggedInInfo, NOTE_ID).transactionType()).isEqualTo(TransactionType.CONSULTATION);
        }

        @Test
        @DisplayName("should refuse when the user may not use the fax window")
        void shouldRefuse_whenUserCannotUseFaxWindow() {
            when(securityInfoManager.hasPrivilege(any(), eq("_fax"), eq(SecurityInfoManager.READ), isNull(String.class))).thenReturn(false);

            assertThatThrownBy(() -> faxNoteManager.getSentFax(loggedInInfo, NOTE_ID))
                    .isInstanceOf(SecurityException.class)
                    .hasMessageContaining("_fax");
        }

        @Test
        @DisplayName("should refuse when the user may not open the patient's record")
        void shouldRefuse_whenUserCannotOpenPatient() {
            when(securityInfoManager.isAllowedAccessToPatientRecord(any(), eq(DEMOGRAPHIC_NO))).thenReturn(false);

            assertThatThrownBy(() -> faxNoteManager.getSentFax(loggedInInfo, NOTE_ID)).isInstanceOf(SecurityException.class);
        }

        @Test
        @DisplayName("should refuse when the user may not read what was faxed")
        void shouldRefuse_whenUserCannotReadFaxedItem() {
            when(securityInfoManager.hasPrivilege(any(), eq("_eform"), eq(SecurityInfoManager.READ), eq(DEMOGRAPHIC_NO))).thenReturn(false);

            assertThatThrownBy(() -> faxNoteManager.getSentFax(loggedInInfo, NOTE_ID))
                    .isInstanceOf(SecurityException.class)
                    .hasMessageContaining("_eform");
        }

        @Test
        @DisplayName("should refuse when the note doesn't exist")
        void shouldRefuse_whenNoteIsMissing() {
            when(caseManagementManager.getNote(String.valueOf(NOTE_ID))).thenReturn(null);

            assertThatThrownBy(() -> faxNoteManager.getSentFax(loggedInInfo, NOTE_ID)).isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        @DisplayName("should refuse when the note isn't a Fax Note")
        void shouldRefuse_whenNoteIsNotFaxNote() {
            when(caseManagementManager.getLinkByNote(NOTE_ID)).thenReturn(List.of(link(CaseManagementNoteLink.EMAIL, 236)));

            assertThatThrownBy(() -> faxNoteManager.getSentFax(loggedInInfo, NOTE_ID))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("isn't a Fax Note");
        }

        @Test
        @DisplayName("should refuse when a fax job no longer exists")
        void shouldRefuse_whenFaxJobIsMissing() {
            when(faxJobDao.findByIds(List.of(317, 318))).thenReturn(List.of(sent));

            assertThatThrownBy(() -> faxNoteManager.getSentFax(loggedInInfo, NOTE_ID))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("Fax 318 no longer exists");
        }

        @Test
        @DisplayName("should refuse when a fax job was for another patient")
        void shouldRefuse_whenFaxJobIsForAnotherPatient() {
            copy.setDemographicNo(OTHER_DEMOGRAPHIC_NO);

            assertThatThrownBy(() -> faxNoteManager.getSentFax(loggedInInfo, NOTE_ID))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("Fax 318 isn't filed to the patient");
        }

        @Test
        @DisplayName("should refuse when what was faxed has moved to another patient")
        void shouldRefuse_whenFaxedItemIsFiledToAnotherPatient() {
            eForm.setDemographicId(OTHER_DEMOGRAPHIC_NO);

            assertThatThrownBy(() -> faxNoteManager.getSentFax(loggedInInfo, NOTE_ID))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("eForm 55 isn't filed to the patient");
        }

        @Test
        @DisplayName("should refuse when there is no record of what was faxed")
        void shouldRefuse_whenFaxLogIsMissing() {
            when(faxClientLogDao.findClientLogbyFaxId(317)).thenReturn(null);

            assertThatThrownBy(() -> faxNoteManager.getSentFax(loggedInInfo, NOTE_ID))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("no record of what was faxed");
        }
    }
}
