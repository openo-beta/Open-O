package ca.openosp.openo.managers;

import ca.openosp.openo.commn.exception.DocumentNotSendableException;
import ca.openosp.openo.commn.model.Document;
import ca.openosp.openo.commn.model.Provider;
import ca.openosp.openo.documentManager.DocumentAttachmentManager;
import ca.openosp.openo.test.unit.OpenOUnitTestBase;
import ca.openosp.openo.utility.LoggedInInfo;
import ca.openosp.openo.utility.PDFGenerationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Tests for {@link FaxManagerImpl#renderDocument(LoggedInInfo, int, int)}: faxing a patient document
 * from the document view.
 *
 * <p>The contract: {@link DocumentManager#checkSendable(LoggedInInfo, Document, int)} decides whether the
 * document can be sent for the patient the document view showed, and its refusals pass through unchanged, before
 * anything is rendered. The document manager renders an image into a new temp PDF but hands back the
 * stored file for a PDF, so anything outside the temp folders is copied through
 * {@link DocumentAttachmentManager#concatPDF(List)} and the stored file never reaches the fax job, whatever the
 * document's content type says. Fax rights are checked when the fax is sent.</p>
 *
 * @since 2026-11-24
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("FaxManager renderDocument")
@Tag("unit")
@Tag("fast")
@Tag("manager")
@Tag("fax")
class FaxManagerRenderDocumentUnitTest extends OpenOUnitTestBase {

    private static final int DOCUMENT_NO = 15;
    private static final int DEMOGRAPHIC_NO = 3001;
    private static final Path STORED_PATH = Paths.get("/var/lib/OscarDocument/oscar/document/fake_mri_head.pdf");
    // Rendered files land in the JVM's temp folder, one of the allowed temp folders
    private static final Path IMAGE_PDF = Paths.get(System.getProperty("java.io.tmpdir"), "tempPDF1", "temporaryPDF1.pdf");
    private static final Path TEMP_COPY = Paths.get(System.getProperty("java.io.tmpdir"), "tempPDF2", "combinedPDF_2.pdf");

    @Mock
    private DocumentManager documentManager;

    @Mock
    private DocumentAttachmentManager documentAttachmentManager;

    @InjectMocks
    private FaxManagerImpl faxManager;

    private LoggedInInfo loggedInInfo;

    @BeforeEach
    void setUp() throws Exception {
        loggedInInfo = new LoggedInInfo();
        loggedInInfo.setLoggedInProvider(new Provider("999998"));

        // The send rule passes: the mocked checkSendable does nothing
        givenDocument("application/pdf", STORED_PATH);
        when(documentAttachmentManager.concatPDF(anyList())).thenReturn(TEMP_COPY);
    }

    private void givenDocument(String contentType, Path rendered) throws PDFGenerationException {
        Document document = new Document(DOCUMENT_NO);
        document.setStatus('A');
        document.setContenttype(contentType);
        when(documentManager.getDocument(any(LoggedInInfo.class), eq(DOCUMENT_NO))).thenReturn(document);
        when(documentManager.renderDocument(any(LoggedInInfo.class), eq(String.valueOf(DOCUMENT_NO)))).thenReturn(rendered);
    }

    @Nested
    @DisplayName("when the document can be faxed")
    class WhenFaxable {

        @Test
        @DisplayName("should check the document against the patient the document view showed")
        void shouldCheckDocument_againstPatientTheViewShowed() throws Exception {
            faxManager.renderDocument(loggedInInfo, DOCUMENT_NO, DEMOGRAPHIC_NO);

            verify(documentManager).checkSendable(eq(loggedInInfo), any(Document.class), eq(DEMOGRAPHIC_NO));
        }

        @Test
        @DisplayName("should return a temporary copy, not the stored file, when the document is a PDF")
        void shouldReturnTempCopy_whenDocumentIsPdf() throws Exception {
            Path result = faxManager.renderDocument(loggedInInfo, DOCUMENT_NO, DEMOGRAPHIC_NO);

            assertThat(result).isEqualTo(TEMP_COPY).isNotEqualTo(STORED_PATH);
            verify(documentAttachmentManager).concatPDF(List.of(STORED_PATH));
        }

        @Test
        @DisplayName("should return the rendered temp PDF without a second copy when the document is an image")
        void shouldReturnRenderedPdf_whenDocumentIsImage() throws Exception {
            givenDocument("image/jpeg", IMAGE_PDF);

            assertThat(faxManager.renderDocument(loggedInInfo, DOCUMENT_NO, DEMOGRAPHIC_NO)).isEqualTo(IMAGE_PDF);
            verify(documentAttachmentManager, never()).concatPDF(anyList());
        }

        @Test
        @DisplayName("should copy whatever comes back outside the temp folders, whatever the content type says")
        void shouldCopyStoredFile_whateverContentTypeSays() throws Exception {
            givenDocument("application/octet-stream", STORED_PATH);

            assertThat(faxManager.renderDocument(loggedInInfo, DOCUMENT_NO, DEMOGRAPHIC_NO)).isEqualTo(TEMP_COPY);
            verify(documentAttachmentManager).concatPDF(List.of(STORED_PATH));
        }

        @Test
        @DisplayName("should pass on the render error when the document isn't a PDF or an image")
        void shouldThrowPdfGenerationException_whenDocumentCannotBeRendered() throws Exception {
            givenDocument("text/html", null);
            when(documentManager.renderDocument(any(LoggedInInfo.class), eq(String.valueOf(DOCUMENT_NO))))
                    .thenThrow(new PDFGenerationException("could not be converted into a PDF"));

            assertThatThrownBy(() -> faxManager.renderDocument(loggedInInfo, DOCUMENT_NO, DEMOGRAPHIC_NO))
                    .isInstanceOf(PDFGenerationException.class)
                    .hasMessageContaining("could not be converted");
            verify(documentAttachmentManager, never()).concatPDF(anyList());
        }
    }

    @Nested
    @DisplayName("when the document can't be faxed")
    class WhenRefused {

        @Test
        @DisplayName("should pass on the document manager's refusal unchanged")
        void shouldPassOnRefusal_whenDocumentIsNotSendable() throws Exception {
            DocumentNotSendableException otherPatient = new DocumentNotSendableException("It isn't linked to this patient.");
            doThrow(otherPatient).when(documentManager).checkSendable(any(LoggedInInfo.class), any(Document.class), anyInt());

            assertThatThrownBy(() -> faxManager.renderDocument(loggedInInfo, DOCUMENT_NO, DEMOGRAPHIC_NO)).isSameAs(otherPatient);
            verify(documentManager, never()).renderDocument(any(LoggedInInfo.class), anyString());
        }

        @Test
        @DisplayName("should pass on a security refusal when the user can't open the patient")
        void shouldThrowSecurityException_whenUserCannotOpenPatient() throws Exception {
            doThrow(new SecurityException("Unauthorized access to patient record"))
                    .when(documentManager).checkSendable(any(LoggedInInfo.class), any(Document.class), anyInt());

            assertThatThrownBy(() -> faxManager.renderDocument(loggedInInfo, DOCUMENT_NO, DEMOGRAPHIC_NO))
                    .isInstanceOf(SecurityException.class);
            verify(documentManager, never()).renderDocument(any(LoggedInInfo.class), anyString());
        }
    }
}
