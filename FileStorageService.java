package com.collegedesk.service;

import com.collegedesk.common.ApiException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.*;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/** Stores uploads under a random name (the original name is kept only as display text). */
@Service
public class FileStorageService {
    private static final Set<String> ALLOWED = Set.of("pdf", "doc", "docx", "ppt", "pptx", "xls", "xlsx", "txt", "csv", "png", "jpg", "jpeg", "zip");
    private final Path root;

    public record Stored(String storedName, String originalName, long size) {}

    public FileStorageService(@Value("${app.upload-dir}") String dir) throws IOException {
        this.root = Paths.get(dir).toAbsolutePath().normalize();
        Files.createDirectories(root);
    }

    public Stored save(MultipartFile f) {
        if (f == null || f.isEmpty()) throw ApiException.badRequest("A file is required");
        String original = StringUtils.cleanPath(Objects.requireNonNullElse(f.getOriginalFilename(), "file"));
        if (original.contains("..")) throw ApiException.badRequest("Invalid file name");
        int dot = original.lastIndexOf('.');
        String ext = dot >= 0 ? original.substring(dot + 1).toLowerCase() : "";
        if (!ALLOWED.contains(ext)) throw ApiException.badRequest("File type not allowed. Allowed: " + String.join(", ", new java.util.TreeSet<>(ALLOWED)));
        String stored = UUID.randomUUID() + "." + ext;
        try (InputStream in = f.getInputStream()) {
            Files.copy(in, root.resolve(stored), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Could not store the file");
        }
        String shown = original.length() > 200 ? original.substring(original.length() - 200) : original;
        return new Stored(stored, shown, f.getSize());
    }

    public Resource load(String stored) {
        Path p = root.resolve(stored).normalize();
        if (!p.startsWith(root) || !Files.exists(p)) throw ApiException.notFound("File not found");
        return new FileSystemResource(p);
    }

    public void delete(String stored) {
        if (stored == null) return;
        try { Files.deleteIfExists(root.resolve(stored).normalize()); } catch (IOException ignored) { /* best effort */ }
    }
}
