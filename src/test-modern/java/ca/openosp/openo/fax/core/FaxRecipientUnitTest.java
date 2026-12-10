package ca.openosp.openo.fax.core;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

/**
 * Tests for {@link FaxRecipient#toCopyToValue()}: a copy as the fax window posts it in its {@code copyToRecipients}
 * field.
 *
 * <p>The contract: the value is the members of a JSON object, {@code "name":"…","fax":"…"}, the format the page's
 * own script builds for a copy added on the page. The server wraps it in braces and parses it as JSON (the fax
 * window's Send checks each copy this way, and the fax manager reads it into a {@link FaxRecipient}), so any name
 * must read back exactly, including one with a quote or backslash.</p>
 *
 * @since 2026-12-03
 */
@DisplayName("FaxRecipient copy-to value")
@Tag("unit")
@Tag("fast")
@Tag("fax")
class FaxRecipientUnitTest {

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    // As the server reads a posted copy
    private static FaxRecipient readBack(String copyToValue) throws Exception {
        return new FaxRecipient((ObjectNode) OBJECT_MAPPER.readTree("{" + copyToValue + "}"));
    }

    @Test
    @DisplayName("should write the format the page's script posts for a copy")
    void shouldWritePageFormat_whenNameIsPlain() {
        assertThat(new FaxRecipient("Dr. FAKE Neuro", "555-010-0144").toCopyToValue())
                .isEqualTo("\"name\":\"Dr. FAKE Neuro\",\"fax\":\"5550100144\"");
    }

    @ParameterizedTest
    @ValueSource(strings = {"Dr \"FAKE\" Neuro", "FAKE\\Clinic", "Dr. O'FAKE & Partners", "FAKE Clinic / Lab", "FAKE\tClinic"})
    @DisplayName("should read back the same name when it has characters JSON must escape")
    void shouldReadBackSameName_whenNameNeedsEscaping(String name) throws Exception {
        FaxRecipient copy = readBack(new FaxRecipient(name, "5550100144").toCopyToValue());

        assertThat(copy.getName()).isEqualTo(name);
        assertThat(copy.getFax()).isEqualTo("5550100144");
    }

    @Test
    @DisplayName("should write an empty name and fax when they are missing, as the page did before")
    void shouldWriteEmptyValues_whenNameAndFaxMissing() throws Exception {
        FaxRecipient copy = readBack(new FaxRecipient(null, null).toCopyToValue());

        assertThat(copy.getName()).isEmpty();
        assertThat(copy.getFax()).isNull();
    }
}
