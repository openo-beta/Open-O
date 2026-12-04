package ca.openosp.openo.lab.ca.all.parsers;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests {@link PATHL7Handler#isEmbeddedContent()}: a lab is an embedded file only when every OBX
 * segment carries encapsulated data (ED).
 *
 * @since 2026-11-25
 */
@DisplayName("PATHL7Handler embedded content")
@Tag("unit")
@Tag("fast")
class PATHL7HandlerEmbeddedContentUnitTest {

    private static final String HEADER =
            "MSH|^~\\&|PATHL7|BCCA|OSCAR|CLINIC|20260101120000||ORU^R01|MSG0001|P|2.3\r"
                    + "PID|1||1234567890||DOE^JOHN||19800115|M\r"
                    + "ORC|RE|ORD1\r"
                    + "OBR|1|ORD1||CBC^Complete Blood Count|||20260101100000\r";

    private static final String PDF_OBX = "OBX|%d|ED|PDF^Report||^AP^PDF^Base64^JVBERi0xLjQK||||||F\r";
    private static final String NUMERIC_OBX = "OBX|%d|NM|HGB^Hemoglobin||140|g/L|||||F\r";

    private PATHL7Handler handlerFor(String hl7) throws Exception {
        PATHL7Handler handler = new PATHL7Handler();
        handler.init(hl7);
        return handler;
    }

    @Test
    @DisplayName("should be embedded when every OBX is ED")
    void shouldReturnTrue_whenAllObxAreEncapsulatedData() throws Exception {
        String hl7 = HEADER + String.format(PDF_OBX, 1) + String.format(PDF_OBX, 2);

        assertThat(handlerFor(hl7).isEmbeddedContent()).isTrue();
    }

    @Test
    @DisplayName("should not be embedded when one OBX is a result value")
    void shouldReturnFalse_whenAnyObxIsNotEncapsulatedData() throws Exception {
        String hl7 = HEADER + String.format(PDF_OBX, 1) + String.format(NUMERIC_OBX, 2);

        assertThat(handlerFor(hl7).isEmbeddedContent()).isFalse();
    }

    @Test
    @DisplayName("should not be embedded when the lab has no OBX")
    void shouldReturnFalse_whenLabHasNoObx() throws Exception {
        assertThat(handlerFor(HEADER).isEmbeddedContent()).isFalse();
    }
}
