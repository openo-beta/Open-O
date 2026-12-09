package ca.openosp.openo.demographic.pageUtil;

import cds.LaboratoryResultsDocument.LaboratoryResults;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.HashMap;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests how the CDS export keeps lab result text within the schema limits without losing valid characters.
 *
 * @since 2026-12-08
 */
@DisplayName("CDS export of lab result text")
@Tag("unit")
@Tag("fast")
class DemographicExportLabTextUnitTest extends DemographicExportActionUnitTestBase {

    // U+20BB7, a character above U+FFFF, written in Java as two chars
    private static final String WIDE = new String(Character.toChars(0x20BB7));

    private LaboratoryResults export(String measureData) {
        HashMap<String, String> labMea = new HashMap<String, String>();
        labMea.put("identifier", "PATH");
        labMea.put("datetime", "2026-12-08 10:00:00");
        labMea.put("measureData", measureData);
        LaboratoryResults labResults = patientRec.addNewLaboratoryResults();
        action.exportLabResult(labMea, labResults, "96");
        return labResults;
    }

    private static String repeat(String text, int times) {
        StringBuilder repeated = new StringBuilder();
        for (int x = 0; x < times; x++) repeated.append(text);
        return repeated.toString();
    }

    @Test
    @DisplayName("should keep characters above U+FFFF and remove the characters XML does not allow")
    void shouldKeepWideCharacters_whenRemovingInvalidOnes() {
        String text = "A" + WIDE + "\u0001B\uD800C\t\n\r￾";

        assertThat(DemographicExportAction42Action.removeInvalidXmlCharacters(text)).isEqualTo("A" + WIDE + "BC\t\n\r");
    }

    @Test
    @DisplayName("should cut after the given number of characters without splitting a character above U+FFFF")
    void shouldNotSplitWideCharacter_whenCutting() {
        String text = repeat(WIDE, 5);

        String cut = DemographicExportAction42Action.firstCharacters(text, 3);

        assertThat(cut).isEqualTo(repeat(WIDE, 3));
        assertThat(DemographicExportAction42Action.firstCharacters("short", 120)).isEqualTo("short");
    }

    @Test
    @DisplayName("should keep a wide character in the result value and the full text")
    void shouldKeepWideCharacter_whenResultIsLong() {
        String text = WIDE + repeat("x", 150);

        LaboratoryResults labResults = export(text);

        String value = labResults.getResult().getValue();
        assertThat(value.codePointCount(0, value.length())).isEqualTo(120);
        assertThat(value).startsWith(WIDE);
        assertThat(labResults.getTestResultsInformationReportedByTheLab()).isEqualTo(text);
    }

    @Test
    @DisplayName("should cut the full text to 32768 characters and note it when it is longer")
    void shouldCutFullText_whenLongerThanSchemaLimit() {
        String text = repeat("y", 33000);

        LaboratoryResults labResults = export(text);

        assertThat(labResults.getTestResultsInformationReportedByTheLab()).hasSize(32768);
        assertThat(labResults.getResult().getValue()).hasSize(120);
        assertThat(action.exportError).contains(
                "Error! Result text length > 120 - truncated, full text in Test Results Information; Lab Test PATH for Patient 96",
                "Error! Result text length > 32768 - truncated in Test Results Information; Lab Test PATH for Patient 96");
    }

    @Test
    @DisplayName("should keep the whole full text when it fits")
    void shouldKeepFullText_whenWithinSchemaLimit() {
        String text = repeat("z", 32768);

        LaboratoryResults labResults = export(text);

        assertThat(labResults.getTestResultsInformationReportedByTheLab()).isEqualTo(text);
        assertThat(action.exportError).noneMatch(line -> line.contains("32768"));
    }
}
