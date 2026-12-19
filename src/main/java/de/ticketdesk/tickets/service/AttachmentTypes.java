package de.ticketdesk.tickets.service;

import java.util.Locale;

/**
 * Decides what an uploaded file really is from its first bytes. The content type the browser
 * sends is a claim, so it never reaches storage: a renamed executable or an HTML page presented
 * as a screenshot is refused here instead of being served back to a colleague later.
 */
public final class AttachmentTypes {

    public static final long MAX_BYTES = 10L * 1024 * 1024;
    public static final int MAX_PER_TICKET = 5;
    public static final String SUPPORTED = "PNG, JPEG, GIF, WebP, PDF, plain text, CSV or ZIP";

    private AttachmentTypes() {
    }

    /** The content type the bytes prove, or {@code null} when the file is not on the allowlist. */
    public static String detect(byte[] bytes, String declaredType) {
        if (bytes == null || bytes.length < 4) {
            return null;
        }
        if (startsWith(bytes, 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)) {
            return "image/png";
        }
        if (startsWith(bytes, 0xFF, 0xD8, 0xFF)) {
            return "image/jpeg";
        }
        if (startsWithAscii(bytes, 0, "GIF87a") || startsWithAscii(bytes, 0, "GIF89a")) {
            return "image/gif";
        }
        if (startsWithAscii(bytes, 0, "RIFF") && startsWithAscii(bytes, 8, "WEBP")) {
            return "image/webp";
        }
        if (startsWithAscii(bytes, 0, "%PDF-")) {
            return "application/pdf";
        }
        if (startsWith(bytes, 0x50, 0x4B, 0x03, 0x04) || startsWith(bytes, 0x50, 0x4B, 0x05, 0x06)) {
            return "application/zip";
        }
        if (looksLikeText(bytes)) {
            String declared = declaredType == null ? "" : declaredType.toLowerCase(Locale.ROOT);
            return declared.startsWith("text/csv") ? "text/csv" : "text/plain";
        }
        return null;
    }

    /** Text is the only family without a signature, so it is accepted only when it cannot be binary. */
    static boolean looksLikeText(byte[] bytes) {
        int limit = Math.min(bytes.length, 8192);
        for (int i = 0; i < limit; i++) {
            int value = bytes[i] & 0xFF;
            if (value == 0 || value < 0x09 || value == 0x0B || (value > 0x0D && value < 0x20)) {
                return false;
            }
            if (value > 0x7E && value < 0xC2) {
                return false;
            }
        }
        return true;
    }

    private static boolean startsWith(byte[] bytes, int... signature) {
        if (bytes.length < signature.length) {
            return false;
        }
        for (int i = 0; i < signature.length; i++) {
            if ((bytes[i] & 0xFF) != signature[i]) {
                return false;
            }
        }
        return true;
    }

    private static boolean startsWithAscii(byte[] bytes, int offset, String signature) {
        if (bytes.length < offset + signature.length()) {
            return false;
        }
        for (int i = 0; i < signature.length(); i++) {
            if ((bytes[offset + i] & 0xFF) != signature.charAt(i)) {
                return false;
            }
        }
        return true;
    }
}
