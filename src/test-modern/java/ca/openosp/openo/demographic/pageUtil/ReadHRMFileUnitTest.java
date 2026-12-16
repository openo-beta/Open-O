package ca.openosp.openo.demographic.pageUtil;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests that {@link ReadHRMFile} reads the reports of an HRM file, which the CDS export writes as Reports.
 *
 * @since 2026-11-25
 */
@DisplayName("ReadHRMFile")
@Tag("unit")
@Tag("fast")
class ReadHRMFileUnitTest {

    private static final String HRM_FILE = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
            + "<OmdCds xmlns=\"cds\" xmlns:cdsd=\"cds_dt\">\n"
            + "  <PatientRecord>\n"
            + "    <ReportsReceived>\n"
            + "      <Media>Download</Media>\n"
            + "      <Format>Text</Format>\n"
            + "      <Content><cdsd:TextContent>Ultrasound report text</cdsd:TextContent></Content>\n"
            + "      <Class>Diagnostic Imaging Report</Class>\n"
            + "    </ReportsReceived>\n"
            + "    <TransactionInformation>\n"
            + "      <MessageUniqueID>TEST-MESSAGE-1</MessageUniqueID>\n"
            + "      <DeliverToUserID>D00001</DeliverToUserID>\n"
            + "      <Provider><cdsd:FirstName>Test</cdsd:FirstName><cdsd:LastName>Doctor</cdsd:LastName></Provider>\n"
            + "    </TransactionInformation>\n"
            + "  </PatientRecord>\n"
            + "</OmdCds>\n";

    @TempDir
    Path tmpDir;

    @Test
    @DisplayName("should read the report and transaction of an HRM file")
    void shouldReadReport_whenHrmFileIsValid() throws IOException {
        Path hrm = Files.write(tmpDir.resolve("report.xml"), HRM_FILE.getBytes(StandardCharsets.UTF_8));

        ReadHRMFile reader = new ReadHRMFile(hrm.toString());

        assertThat(reader.getReportsReceivedTotal()).isEqualTo(1);
        assertThat(reader.getReportContent(0).get("textcontent")).isEqualTo("Ultrasound report text");
        assertThat(reader.getTransactionMessageUniqueID(0)).isEqualTo("TEST-MESSAGE-1");
    }

    @Test
    @DisplayName("should read the media, format and class of an HRM report")
    void shouldReadMediaFormatAndClass_whenHrmFileHasThem() throws IOException {
        Path hrm = Files.write(tmpDir.resolve("report.xml"), HRM_FILE.getBytes(StandardCharsets.UTF_8));

        HashMap<String, String> strings = new ReadHRMFile(hrm.toString()).getReportStrings(0);

        assertThat(strings.get("media")).isEqualTo("DOWNLOAD");
        assertThat(strings.get("format")).isEqualTo("TEXT");
        assertThat(strings.get("class")).isEqualTo("DIAGNOSTIC_IMAGING_REPORT");
    }
}
