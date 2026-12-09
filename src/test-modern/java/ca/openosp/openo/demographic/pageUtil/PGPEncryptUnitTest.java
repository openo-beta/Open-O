package ca.openosp.openo.demographic.pageUtil;

import ca.openosp.openo.commn.dao.PartialDateDao;
import ca.openosp.openo.test.unit.OpenOUnitTestBase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests how the export encryption stops a PGP program that does not finish.
 *
 * @since 2026-12-08
 */
@DisplayName("PGP encryption of the export")
@Tag("unit")
@Tag("fast")
class PGPEncryptUnitTest extends OpenOUnitTestBase {

    @BeforeEach
    void setUpUtil() {
        // Util reads this bean when the class loads
        createAndRegisterMock(PartialDateDao.class);
    }


    @TempDir
    Path workDir;

    private PGPEncrypt pgp(String bin, String cmd, long timeoutMillis) {
        PGPEncrypt pgp = new PGPEncrypt();
        pgp.bin = bin;
        pgp.cmd = cmd;
        pgp.key = "key";
        pgp.env = "";
        pgp.encryptTimeoutMillis = timeoutMillis;
        return pgp;
    }

    @Test
    @DisplayName("should stop the PGP program and fail when it does not finish in time")
    void shouldFail_whenPgpDoesNotFinishInTime() throws Exception {
        // sh -c "exec sleep 30" key: a program that runs far longer than the time limit
        PGPEncrypt pgp = pgp("/bin/sh", "-c", 300);

        long start = System.currentTimeMillis();
        boolean encrypted = pgp.encrypt("exec sleep 30", workDir.toString());

        assertThat(encrypted).isFalse();
        assertThat(System.currentTimeMillis() - start).isLessThan(10000);
    }

    @Test
    @DisplayName("should succeed when the PGP program ends well within the time limit")
    void shouldSucceed_whenPgpEndsInTime() throws Exception {
        PGPEncrypt pgp = pgp("/bin/sh", "-c", 10000);

        assertThat(pgp.encrypt("exit 0", workDir.toString())).isTrue();
    }

    @Test
    @DisplayName("should fail when the PGP program ends with an error")
    void shouldFail_whenPgpEndsWithError() throws Exception {
        PGPEncrypt pgp = pgp("/bin/sh", "-c", 10000);

        assertThat(pgp.encrypt("exit 2", workDir.toString())).isFalse();
    }
}
