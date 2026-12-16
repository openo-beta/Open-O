package ca.openosp.openo.lab.ca.all.parsers;

import ca.openosp.openo.test.unit.OpenOUnitTestBase;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests how the CML lab parser formats the dates it shows on the lab screen.
 *
 * @since 2026-12-03
 */
@DisplayName("CML lab date formatting")
@Tag("unit")
@Tag("fast")
class CMLHandlerFormatDateTimeUnitTest extends OpenOUnitTestBase {

    @Test
    @DisplayName("should pad HL7 digit dates to a full date-time")
    void shouldPadHl7Dates_whenDigitsOnly() {
        assertThat(CMLHandler.formatDateTime("19720711")).isEqualTo("1972-07-11 00:01:00");
        assertThat(CMLHandler.formatDateTime("202403150830")).isEqualTo("2024-03-15 08:30:00");
        assertThat(CMLHandler.formatDateTime("20240315083000")).isEqualTo("2024-03-15 08:30:00");
        assertThat(CMLHandler.formatDateTime("2024031508")).isEqualTo("2024-03-15 08:00:00");
    }

    @Test
    @DisplayName("should use the first day when only a year or year-month is given")
    void shouldUseFirstDay_whenYearOrYearMonthOnly() {
        assertThat(CMLHandler.formatDateTime("202403")).isEqualTo("2024-03-01 00:01:00");
        assertThat(CMLHandler.formatDateTime("2024")).isEqualTo("2024-01-01 00:01:00");
    }

    @Test
    @DisplayName("should read other common date layouts")
    void shouldReadOtherLayouts_whenNotHl7Digits() {
        assertThat(CMLHandler.formatDateTime("2024-03-15 08:30:00")).isEqualTo("2024-03-15 08:30:00");
        assertThat(CMLHandler.formatDateTime("2024-03-15")).isEqualTo("2024-03-15 00:00:00");
        assertThat(CMLHandler.formatDateTime("2024/3/5 8:30")).isEqualTo("2024-03-05 08:30:00");
        assertThat(CMLHandler.formatDateTime("03/15/2024")).isEqualTo("2024-03-15 00:00:00");
        assertThat(CMLHandler.formatDateTime("15-03-2024 08:")).isEqualTo("2024-03-15 08:00:00");
    }

    @Test
    @DisplayName("should return empty text when the date cannot be read")
    void shouldReturnEmpty_whenDateUnreadable() {
        assertThat(CMLHandler.formatDateTime(null)).isEmpty();
        assertThat(CMLHandler.formatDateTime("  ")).isEmpty();
        assertThat(CMLHandler.formatDateTime("not a date")).isEmpty();
    }

    @Test
    @DisplayName("should return the birth date without a time so the lab upload can match the patient")
    void shouldReturnDateOnly_whenBirthDateHasDigits() throws Exception {
        assertThat(dobOf("19720711")).isEqualTo("1972-07-11");
        assertThat(dobOf("197207110830")).isEqualTo("1972-07-11");
        assertThat(dobOf("1972")).isEmpty();
        assertThat(dobOf("")).isEmpty();
    }

    private static String dobOf(String dob) throws Exception {
        CMLHandler handler = new CMLHandler();
        handler.init("MSH|^~\\&|CML|CML|||20240315||ORU^R01|1|P|2.3\n"
                + "PID|1|||1234567890|Test^Patient||" + dob + "|F\n"
                + "OBR|1|||TEST^Test|||20240315\n");
        return handler.getDOB();
    }

    @Test
    @DisplayName("should format an HL7 date with formatDate")
    void shouldFormatDate_whenHl7Date() {
        assertThat(CMLHandler.formatDate("19720711")).isEqualTo("1972-07-11");
        assertThat(CMLHandler.formatDate(null)).isEmpty();
    }
}
