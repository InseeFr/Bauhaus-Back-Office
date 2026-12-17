package fr.insee.rmes.utils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.IOException;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class PrivateTempFilesTest {

    @BeforeEach
    void requirePosix() {
        assumeTrue(FileSystems.getDefault().supportedFileAttributeViews().contains("posix"));
    }

    @Test
    void should_create_a_temp_directory_readable_only_by_its_owner() throws IOException {
        Path directory = PrivateTempFiles.directory("export");
        try {
            assertThat(PosixFilePermissions.toString(Files.getPosixFilePermissions(directory)))
                    .isEqualTo("rwx------");
        } finally {
            Files.deleteIfExists(directory);
        }
    }

    @Test
    void should_create_a_temp_file_readable_only_by_its_owner() throws IOException {
        Path file = PrivateTempFiles.file("output", ".xml");
        try {
            assertThat(PosixFilePermissions.toString(Files.getPosixFilePermissions(file)))
                    .isEqualTo("rw-------");
        } finally {
            Files.deleteIfExists(file);
        }
    }
}
