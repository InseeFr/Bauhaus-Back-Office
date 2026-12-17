package fr.insee.rmes.utils;

import java.io.File;
import java.io.IOException;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileAttribute;
import java.nio.file.attribute.PosixFilePermission;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.Set;

public final class PrivateTempFiles {

    private static final boolean POSIX =
            FileSystems.getDefault().supportedFileAttributeViews().contains("posix");

    private PrivateTempFiles() {}

    public static Path file(String prefix, String suffix) throws IOException {
        if (POSIX) {
            return Files.createTempFile(prefix, suffix, ownerOnly("rw-------"));
        }
        File file = Files.createTempFile(prefix, suffix).toFile();
        file.setReadable(true, true);
        file.setWritable(true, true);
        file.setExecutable(false, true);
        return file.toPath();
    }

    public static Path directory(String prefix) throws IOException {
        if (POSIX) {
            return Files.createTempDirectory(prefix, ownerOnly("rwx------"));
        }
        File directory = Files.createTempDirectory(prefix).toFile();
        directory.setReadable(true, true);
        directory.setWritable(true, true);
        directory.setExecutable(true, true);
        return directory.toPath();
    }

    private static FileAttribute<Set<PosixFilePermission>> ownerOnly(String permissions) {
        return PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString(permissions));
    }
}
