package ca.openosp.openo.demographic.pageUtil;

import ca.openosp.openo.documentManager.EDoc;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Tests how the CDS export cleans old data so the export passes the OMD schema: emails with comments or
 * several addresses, and documents saved without a file extension.
 *
 * @since 2026-11-25
 */
@DisplayName("CDS export of old emails and documents without an extension")
class DemographicExportEmailUnitTest extends DemographicExportActionUnitTestBase {

    @TempDir
    Path tmpDir;

    @Nested
    @DisplayName("email to the CDS email type")
    class ToCdsEmail {

        @Test
        @DisplayName("should keep a valid email as it is")
        void shouldKeepEmail_whenValid() {
            assertThat(action.toCdsEmail("rich.export@example.com")).isEqualTo("rich.export@example.com");
        }

        @Test
        @DisplayName("should cut a comment added after the domain")
        void shouldCutComment_whenAddedAfterDomain() {
            assertThat(action.toCdsEmail("name@clinic.ca(old)")).isEqualTo("name@clinic.ca");
            assertThat(action.toCdsEmail("name@clinic.ca2019")).isEqualTo("name@clinic.ca");
        }

        @Test
        @DisplayName("should not change the part before @")
        void shouldReturnNull_whenNamePartIsInvalid() {
            assertThat(action.toCdsEmail("first+tag@clinic.ca")).isNull();
            assertThat(action.toCdsEmail("a@@b.com")).isNull();
        }

        @Test
        @DisplayName("should reject an email the schema cannot hold")
        void shouldReturnNull_whenTooLongOrNoAtSign() {
            assertThat(action.toCdsEmail("a.very.long.name.for.a.patient.email@a-long-clinic-name.ca")).isNull();
            assertThat(action.toCdsEmail("name@clinic")).isNull();
            assertThat(action.toCdsEmail("no-at-sign")).isNull();
        }
    }

    @Nested
    @DisplayName("email field export")
    class ExportEmail {

        private final AtomicReference<String> exported = new AtomicReference<String>();

        @Test
        @DisplayName("should export the email and keep the comment for the note")
        void shouldExportEmailAndReturnComment_whenCommentFollows() {
            String note = action.exportEmail("rich.export@example.com (old)", exported::set, "Patient 96");

            assertThat(exported.get()).isEqualTo("rich.export@example.com");
            assertThat(note).isEqualTo("(old)");
        }

        @Test
        @DisplayName("should export the first email and keep the others for the note")
        void shouldExportFirstEmail_whenSeveralEmails() {
            String note = action.exportEmail("one@clinic.ca, two@clinic.ca", exported::set, "Patient 1");

            assertThat(exported.get()).isEqualTo("one@clinic.ca");
            assertThat(note).isEqualTo("two@clinic.ca");
        }

        @Test
        @DisplayName("should export an email with an international top level domain unchanged")
        void shouldExportEmailUnchanged_whenTopLevelDomainIsInternational() {
            String note = action.exportEmail("team@example.xn--p1ai", exported::set, "Patient 1");

            assertThat(exported.get()).isEqualTo("team@example.xn--p1ai");
            assertThat(note).isEmpty();
        }

        @Test
        @DisplayName("should export the email when the field starts with a separator")
        void shouldExportEmail_whenFieldStartsWithSeparator() {
            String note = action.exportEmail(", alice@example.com; bob@example.com", exported::set, "Patient 1");

            assertThat(exported.get()).isEqualTo("alice@example.com");
            assertThat(note).isEqualTo("bob@example.com");
        }

        @Test
        @DisplayName("should export the cleaned email when a comment is joined to it")
        void shouldExportCleanedEmail_whenCommentJoined() {
            String note = action.exportEmail("name@clinic.ca(old)", exported::set, "Patient 1");

            assertThat(exported.get()).isEqualTo("name@clinic.ca");
            assertThat(note).isEmpty();
        }

        @Test
        @DisplayName("should export no email and keep the emails for the note when it cannot be made valid")
        void shouldExportNothing_whenEmailInvalid() {
            String note = action.exportEmail("a@@b.com, a@@b.com is this;; ;; valid email??", exported::set, "Patient 9");

            assertThat(exported.get()).isNull();
            assertThat(note).isEqualTo("a@@b.com, a@@b.com, is, this, valid, email??");
            assertThat(action.exportError).anyMatch(line -> line.contains("Patient 9") && line.contains("kept in the note"));
        }

        @Test
        @DisplayName("should export nothing when there is no email")
        void shouldReturnEmpty_whenNoEmail() {
            assertThat(action.exportEmail(null, exported::set, "Patient 1")).isEmpty();
            assertThat(action.exportEmail(" ,; ", exported::set, "Patient 1")).isEmpty();
            assertThat(exported.get()).isNull();
        }
    }

    @Nested
    @DisplayName("document without an extension")
    class DocumentExtension {

        @Test
        @DisplayName("should default to txt with a warning")
        void shouldDefaultToTxt_whenNoExtension() throws IOException {
            File file = Files.write(tmpDir.resolve("scan"), new byte[] {1, 2, 3, 4, 5}).toFile();
            EDoc edoc = mock(EDoc.class);
            when(edoc.getDocId()).thenReturn("276");
            when(edoc.getFilePath()).thenReturn(file.getPath());
            when(edoc.getFileName()).thenReturn(file.getName());
            when(edoc.getContentType()).thenReturn("");
            when(edoc.getDocClass()).thenReturn("Other Letter");

            action.exportDocumentReport(patientRec, edoc, "96", 0, tmpDir.toString());

            assertThat(patientRec.getReportsArray(0).getFileExtensionAndVersion()).isEqualTo("txt");
            assertThat(action.exportError).anyMatch(line -> line.contains("Defaulting to \"txt\""));
        }
    }
}
