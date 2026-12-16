package ca.openosp.openo.demographic.pageUtil;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests how the CDS import turns clinical note text with XHTML into plain text.
 *
 * @since 2026-11-30
 */
@DisplayName("CDS import clinical note clean-up")
@Tag("unit")
@Tag("fast")
class ImportDemographicDataCleanNoteUnitTest {

    @Test
    @DisplayName("should turn XHTML paragraphs and line breaks into lines and decode entities")
    void shouldReturnPlainText_whenNoteHasXhtml() {
        String text = ImportDemographicDataAction42Action.cleanEncounterText("<p>BP 120/80</p><p>Plan:<br/>recheck &amp; follow up</p>");

        assertThat(text).isEqualTo("BP 120/80\nPlan:\nrecheck & follow up");
    }

    @Test
    @DisplayName("should keep less-than and greater-than signs in plain text")
    void shouldKeepComparisonSigns_whenNoteIsPlainText() {
        String text = ImportDemographicDataAction42Action.cleanEncounterText("BP < 140, HR > 100, x<5 and y>2");

        assertThat(text).isEqualTo("BP < 140, HR > 100, x<5 and y>2");
    }

    @Test
    @DisplayName("should remove the whole tag when a quoted attribute holds a greater than sign")
    void shouldRemoveWholeTag_whenQuotedAttributeHoldsGreaterThan() {
        String text = ImportDemographicDataAction42Action.cleanEncounterText("<p title=\"a > b\">Plan</p><span class='x>y'>BP < 140</span>");

        assertThat(text).isEqualTo("Plan\nBP < 140");
    }

    @Test
    @DisplayName("should turn a line break into a new line when an attribute holds a greater-than sign")
    void shouldBreakLine_whenBrAttributeHoldsGreaterThan() {
        String text = ImportDemographicDataAction42Action.cleanEncounterText("<p>First<br title=\"a > b\"/>Second</p>");

        assertThat(text).isEqualTo("First\nSecond");
    }

    @Test
    @DisplayName("should return an empty text when the note has only markup or nothing")
    void shouldReturnEmpty_whenNoteHasNoText() {
        assertThat(ImportDemographicDataAction42Action.cleanEncounterText(null)).isEmpty();
        assertThat(ImportDemographicDataAction42Action.cleanEncounterText("  <p> </p><br/> ")).isEmpty();
    }
}
