package vn.edu.hust.dmhust.modules.application.application.port.read;

import java.time.Instant;
import java.util.UUID;

/** One file of an appeal, without its bytes. */
public record AppealFileRow(
    UUID fileId, String contentType, long sizeBytes, String sha256, Instant uploadedAt) {}
