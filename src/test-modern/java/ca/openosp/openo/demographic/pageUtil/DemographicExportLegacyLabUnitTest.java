package ca.openosp.openo.demographic.pageUtil;

import ca.openosp.openo.lab.ca.all.parsers.PATHL7Handler;
import cds.ReportsDocument.Reports;
import org.apache.commons.codec.binary.Base64;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests how the CDS export reads the value of a PATHL7 lab observation, including an old-format
 * lab that keeps its PDF in the first part of the ED field.
 *
 * @since 2026-12-07
 */
@DisplayName("CDS export of old-format PATHL7 lab PDFs")
@Tag("unit")
@Tag("fast")
class DemographicExportLegacyLabUnitTest extends DemographicExportActionUnitTestBase {

    private static final String PDF_BASE64 = Base64.encodeBase64String("%PDF-1.4 legacy test".getBytes(StandardCharsets.US_ASCII));

    private static final String HEADER =
            "MSH|^~\\&|PATHL7|BCCA|OSCAR|CLINIC|20260101120000||ORU^R01|MSG0001|P|2.3\r"
                    + "PID|1||1234567890||DOE^JOHN||19800115|M\r"
                    + "ORC|RE|ORD1\r"
                    + "OBR|1|ORD1||PATH^Pathology|||20260101100000\r";

    @TempDir
    Path tmpDir;

    private PATHL7Handler handlerFor(String obx) throws Exception {
        PATHL7Handler handler = new PATHL7Handler();
        handler.init(HEADER + obx);
        return handler;
    }

    @Test
    @DisplayName("should read the PDF from the first part of the ED field when the lab is old-format")
    void shouldReadPdfFromFirstPart_whenLabIsOldFormat() throws Exception {
        PATHL7Handler handler = handlerFor("OBX|1|ED|PDF^Report||" + PDF_BASE64 + "||||||F\r");

        assertThat(handler.getOBXResult(0, 0)).isNullOrEmpty();
        assertThat(action.getLabResult(handler, 0, 0)).isEqualTo(PDF_BASE64);
    }

    @Test
    @DisplayName("should read the PDF from the last part of the ED field when the lab is new-format")
    void shouldReadPdfFromLastPart_whenLabIsNewFormat() throws Exception {
        PATHL7Handler handler = handlerFor("OBX|1|ED|PDF^Report||^TEXT^PDF^Base64^" + PDF_BASE64 + "||||||F\r");

        assertThat(action.getLabResult(handler, 0, 0)).isEqualTo(PDF_BASE64);
    }

    @Test
    @DisplayName("should keep a normal result value as it is")
    void shouldKeepValue_whenObservationIsNotAFile() throws Exception {
        PATHL7Handler handler = handlerFor("OBX|1|NM|HGB^Hemoglobin||140|g/L|||||F\r");

        assertThat(action.getLabResult(handler, 0, 0)).isEqualTo("140");
    }

    @Test
    @DisplayName("should export the old-format PDF as a lab report")
    void shouldExportPdfAsReport_whenLabIsOldFormat() throws Exception {
        PATHL7Handler handler = handlerFor("OBX|1|ED|PDF^Report||" + PDF_BASE64 + "||||||F\r");
        String result = action.getLabResult(handler, 0, 0);

        action.exportEmbeddedLabReport(patientRec.addNewReports(), handler, "Report", result, null, 0, 0, "6", 22, tmpDir.toString());

        Reports report = patientRec.getReportsArray(0);
        assertThat(report.getContent().getMedia()).isEqualTo(Base64.decodeBase64(PDF_BASE64));
        assertThat(report.getFileExtensionAndVersion()).isEqualTo(".pdf");
    }
}
