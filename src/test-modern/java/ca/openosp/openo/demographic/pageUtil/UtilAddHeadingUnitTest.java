package ca.openosp.openo.demographic.pageUtil;

import ca.openosp.openo.commn.dao.PartialDateDao;
import ca.openosp.openo.test.unit.OpenOUnitTestBase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests the heading line the CDS import writes into imported notes.
 *
 * @since 2026-12-01
 */
@DisplayName("CDS import note heading")
@Tag("unit")
@Tag("fast")
class UtilAddHeadingUnitTest extends OpenOUnitTestBase {

    @BeforeEach
    void registerBeans() {
        // Util loads PartialDateDao from Spring when the class is first used
        createAndRegisterMock(PartialDateDao.class);
    }

    @Test
    @DisplayName("should write heading, label and value in square brackets")
    void shouldReturnBracketedHeading_whenValueGiven() {
        assertThat(Util.addHeading("Lab", " Test ", "Glucose")).isEqualTo("[Lab .: TestGlucose]\n");
    }

    @Test
    @DisplayName("should write only the heading when the value is empty")
    void shouldReturnHeadingOnly_whenValueEmpty() {
        assertThat(Util.addHeading("Lab", "Test: ", "")).isEqualTo("[Lab .: ]\n");
        assertThat(Util.addHeading("Lab", "Test: ", null)).isEqualTo("[Lab .: ]\n");
    }

    @Test
    @DisplayName("should treat missing heading and label as empty")
    void shouldTreatNullAsEmpty_whenHeadingAndLabelMissing() {
        assertThat(Util.addHeading(null, null, "Glucose")).isEqualTo("[ .: Glucose]\n");
    }
}
