package ca.openosp.openo.demographic.pageUtil;

import ca.openosp.openo.commn.dao.PartialDateDao;
import ca.openosp.openo.test.unit.OpenOUnitTestBase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.stream.Stream;
import java.util.zip.ZipFile;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests that zipping the export files closes every file it opened, also when a file cannot be read.
 *
 * @since 2026-12-08
 */
@DisplayName("Zipping the export files")
@Tag("unit")
@Tag("fast")
class UtilZipFilesUnitTest extends OpenOUnitTestBase {

    @BeforeEach
    void setUpUtil() {
        // Util reads this bean when the class loads
        createAndRegisterMock(PartialDateDao.class);
    }


    @TempDir
    Path dir;

    private long openFiles() throws Exception {
        try (Stream<Path> fds = Files.list(Paths.get("/proc/self/fd"))) {
            return fds.count();
        }
    }

    @Test
    @DisplayName("should zip the files into their folders and close the zip")
    void shouldZipFilesIntoFolders_whenAllFilesRead() throws Exception {
        File chart = Files.write(dir.resolve("chart.pdf"), "%PDF chart".getBytes(StandardCharsets.US_ASCII)).toFile();
        File log = Files.write(dir.resolve("ExportEvent.log"), "None".getBytes(StandardCharsets.US_ASCII)).toFile();

        boolean zipped = Util.zipFiles(new ArrayList<>(Arrays.asList(chart, log)), new ArrayList<>(Arrays.asList("Doe_John_1", "")), "export.zip", dir.toString());

        assertThat(zipped).isTrue();
        try (ZipFile zip = new ZipFile(dir.resolve("export.zip").toFile())) {
            assertThat(zip.getEntry("Doe_John_1/chart.pdf")).isNotNull();
            assertThat(zip.getEntry("ExportEvent.log")).isNotNull();
        }
    }

    @Test
    @DisplayName("should close the zip and the files it opened when a file cannot be read")
    // counts the open files in /proc/self/fd, which only Linux has
    @EnabledOnOs(OS.LINUX)
    void shouldCloseEveryFile_whenAFileCannotBeRead() throws Exception {
        File chart = Files.write(dir.resolve("chart.pdf"), "%PDF chart".getBytes(StandardCharsets.US_ASCII)).toFile();
        // a folder in the file list cannot be read as a file
        File unreadable = Files.createDirectories(dir.resolve("notAFile.pdf")).toFile();
        long before = openFiles();

        boolean zipped = Util.zipFiles(new ArrayList<>(Arrays.asList(chart, unreadable)), new ArrayList<>(Arrays.asList("", "")), "export.zip", dir.toString());

        assertThat(zipped).isFalse();
        assertThat(openFiles()).isEqualTo(before);
    }
}
