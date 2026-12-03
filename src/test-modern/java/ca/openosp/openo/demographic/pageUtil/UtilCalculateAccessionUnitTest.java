package ca.openosp.openo.demographic.pageUtil;

import ca.openosp.openo.commn.dao.PartialDateDao;
import ca.openosp.openo.test.unit.OpenOUnitTestBase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests how the CDS import works out a lab accession number from a filler order number.
 *
 * @since 2026-12-03
 */
@DisplayName("CDS import accession from filler order number")
@Tag("unit")
@Tag("fast")
class UtilCalculateAccessionUnitTest extends OpenOUnitTestBase {

    @BeforeEach
    void registerBeans() {
        // Util loads PartialDateDao from Spring when the class is first used
        createAndRegisterMock(PartialDateDao.class);
    }

    @Test
    @DisplayName("should keep the first part when the number has three parts")
    void shouldReturnFirstPart_whenThreeParts() {
        assertThat(Util.calculateAccessionFromFillerOrder("BC77C14-1-1")).isEqualTo("BC77C14");
    }

    @Test
    @DisplayName("should keep the first three parts when the number has five parts")
    void shouldReturnFirstThreeParts_whenFiveParts() {
        assertThat(Util.calculateAccessionFromFillerOrder("A-B-C-1-1")).isEqualTo("A-B-C");
    }

    @Test
    @DisplayName("should keep the first two parts when the number has two or four parts")
    void shouldReturnFirstTwoParts_whenTwoOrFourParts() {
        assertThat(Util.calculateAccessionFromFillerOrder("A-B")).isEqualTo("A-B");
        assertThat(Util.calculateAccessionFromFillerOrder("A-B-C-D")).isEqualTo("A-B");
    }

    @Test
    @DisplayName("should return the number unchanged when it has no dash")
    void shouldReturnInput_whenNoDash() {
        assertThat(Util.calculateAccessionFromFillerOrder("C21ACC")).isEqualTo("C21ACC");
    }
}
