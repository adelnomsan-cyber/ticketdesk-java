package de.ticketdesk.tickets.service;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.UUID;
import java.util.regex.Pattern;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;

/**
 * Keeps attachment bytes outside the web root under a generated name, so a file name chosen by
 * the browser can never decide a path on disk.
 */
@Component
public class AttachmentStore {

    private static final Pattern KEY = Pattern.compile("[0-9a-f]{32}");

    private final Path root;

    public AttachmentStore(@Value("${ticketdesk.attachments.dir:data/attachments}") String directory) {
        this.root = Paths.get(directory).toAbsolutePath().normalize();
    }

    public Path root() {
        return root;
    }

    public String save(byte[] content) {
        String key = UUID.randomUUID().toString().replace("-", "");
        try {
            Files.createDirectories(root);
            Files.write(root.resolve(key), content);
        } catch (IOException ex) {
            throw new UncheckedIOException("Could not store the attachment.", ex);
        }
        return key;
    }

    public Resource load(String key) {
        if (key == null || !KEY.matcher(key).matches()) {
            throw new IllegalArgumentException("Invalid storage key");
        }
        return new FileSystemResource(root.resolve(key));
    }
}
