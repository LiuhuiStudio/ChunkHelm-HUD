package net.liuhui.ai.hud;

import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.net.Inet4Address;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

/**
 * V5.6.0 Pure-Java Custom Personal Agent Avatar Loader & SSRF URL Guard (zero Minecraft imports).
 * Local file validation:
 *  - File exists & regular file (.png / .jpg / .jpeg)
 *  - Size <= 2 MB (2,097,152 bytes)
 *  - PNG or JPEG magic-byte verification
 *  - Decoded dimensions <= 2048x2048
 *  - Center-cropped square & scaled cleanly to 128x128 RGBA bytes
 * Remote URL validation (if a URL is ever passed):
 *  - HTTPS-only, port 443, resolves DNS and blocks loopback, RFC1918, link-local, CGNAT, multicast, unspecified, ULA.
 */
public final class CustomAvatarLoader {

    public static final long MAX_FILE_BYTES = 2L * 1024L * 1024L;
    public static final int MAX_DIMENSION = 2048;
    public static final int OUTPUT_SIZE = 128;

    @FunctionalInterface
    public interface DnsResolver {
        InetAddress[] resolveAll(String host) throws Exception;
    }

    public record LoadResult(
            boolean ok,
            String errorMessage,
            int width,
            int height,
            byte[] rgbaBytes
    ) {
        public static LoadResult fail(String msg) {
            return new LoadResult(false, msg == null ? HudI18n.t("Load failed") : msg, 0, 0, new byte[0]);
        }
    }

    public record UrlCheckResult(boolean allowed, String code, String message) {
        public static UrlCheckResult ok() {
            return new UrlCheckResult(true, "OK", "OK");
        }
        public static UrlCheckResult deny(String code, String msg) {
            return new UrlCheckResult(false, code, msg);
        }
    }

    private CustomAvatarLoader() {}

    public static boolean hasValidImageMagicBytes(byte[] data) {
        if (data == null || data.length < 3) return false;
        // PNG: 89 50 4E 47 0D 0A 1A 0A
        if (data.length >= 8
                && (data[0] & 0xFF) == 0x89
                && (data[1] & 0xFF) == 0x50
                && (data[2] & 0xFF) == 0x4E
                && (data[3] & 0xFF) == 0x47
                && (data[4] & 0xFF) == 0x0D
                && (data[5] & 0xFF) == 0x0A
                && (data[6] & 0xFF) == 0x1A
                && (data[7] & 0xFF) == 0x0A) {
            return true;
        }
        // JPEG: FF D8 FF
        return (data[0] & 0xFF) == 0xFF
                && (data[1] & 0xFF) == 0xD8
                && (data[2] & 0xFF) == 0xFF;
    }

    public static LoadResult loadLocalAvatar(String rawPath) {
        if (rawPath == null || rawPath.isBlank()) {
            return LoadResult.fail(HudI18n.t("Avatar path cannot be empty"));
        }
        String trimmed = rawPath.trim();
        if ((trimmed.startsWith("\"") && trimmed.endsWith("\""))
                || (trimmed.startsWith("'") && trimmed.endsWith("'"))) {
            trimmed = trimmed.substring(1, trimmed.length() - 1).trim();
        }
        String lower = trimmed.toLowerCase(Locale.ROOT);
        if (lower.startsWith("http://") || lower.startsWith("https://") || lower.startsWith("file://")) {
            return LoadResult.fail(HudI18n.t("Provide a local image file path (.png/.jpg); remote URLs are not supported"));
        }
        try {
            return loadLocalAvatar(Path.of(trimmed));
        } catch (Exception e) {
            return LoadResult.fail(HudI18n.t("Invalid file path: ") + e.getMessage());
        }
    }

    public static LoadResult loadLocalAvatar(Path file) {
        if (file == null) return LoadResult.fail(HudI18n.t("File path is empty"));
        try {
            if (!Files.exists(file) || !Files.isRegularFile(file)) {
                return LoadResult.fail(HudI18n.t("File does not exist or is not a regular file"));
            }
            String fn = file.getFileName() == null ? "" : file.getFileName().toString().toLowerCase(Locale.ROOT);
            if (!fn.endsWith(".png") && !fn.endsWith(".jpg") && !fn.endsWith(".jpeg")) {
                return LoadResult.fail(HudI18n.t("Only .png / .jpg / .jpeg images are supported"));
            }
            long size = Files.size(file);
            if (size <= 0L) {
                return LoadResult.fail(HudI18n.t("Image file is empty"));
            }
            if (size > MAX_FILE_BYTES) {
                return LoadResult.fail(HudI18n.t("Image exceeds the 2 MB limit"));
            }
            byte[] bytes = Files.readAllBytes(file);
            if (!hasValidImageMagicBytes(bytes)) {
                return LoadResult.fail(HudI18n.t("Invalid image header: not a valid PNG or JPEG"));
            }
            BufferedImage src;
            try (javax.imageio.stream.ImageInputStream iis = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
                if (iis == null) {
                    return LoadResult.fail(HudI18n.t("Could not read image stream"));
                }
                java.util.Iterator<javax.imageio.ImageReader> readers = ImageIO.getImageReaders(iis);
                if (!readers.hasNext()) {
                    return LoadResult.fail(HudI18n.t("Unsupported image decoder"));
                }
                javax.imageio.ImageReader reader = readers.next();
                try {
                    reader.setInput(iis, true, true);
                    int hdrW = reader.getWidth(0);
                    int hdrH = reader.getHeight(0);
                    if (hdrW <= 0 || hdrH <= 0 || hdrW > MAX_DIMENSION || hdrH > MAX_DIMENSION) {
                        return LoadResult.fail(HudI18n.tf(
                                "Image resolution exceeds 2048x2048 (got %dx%d)", hdrW, hdrH));
                    }
                    src = reader.read(0);
                } finally {
                    reader.dispose();
                }
            }
            if (src == null) {
                return LoadResult.fail(HudI18n.t("Failed to decode image"));
            }
            int w = src.getWidth();
            int h = src.getHeight();
            if (w <= 0 || h <= 0 || w > MAX_DIMENSION || h > MAX_DIMENSION) {
                return LoadResult.fail(HudI18n.tf(
                        "Image resolution exceeds 2048x2048 (got %dx%d)", w, h));
            }
            int side = Math.min(w, h);
            int sx = (w - side) / 2;
            int sy = (h - side) / 2;
            BufferedImage squared = new BufferedImage(OUTPUT_SIZE, OUTPUT_SIZE, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = squared.createGraphics();
            try {
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.drawImage(src, 0, 0, OUTPUT_SIZE, OUTPUT_SIZE, sx, sy, sx + side, sy + side, null);
            } finally {
                g.dispose();
            }
            int[] argb = new int[OUTPUT_SIZE * OUTPUT_SIZE];
            squared.getRGB(0, 0, OUTPUT_SIZE, OUTPUT_SIZE, argb, 0, OUTPUT_SIZE);
            byte[] rgba = new byte[OUTPUT_SIZE * OUTPUT_SIZE * 4];
            for (int i = 0; i < argb.length; i++) {
                int px = argb[i];
                int o = i * 4;
                rgba[o] = (byte) ((px >> 16) & 0xFF);
                rgba[o + 1] = (byte) ((px >> 8) & 0xFF);
                rgba[o + 2] = (byte) (px & 0xFF);
                rgba[o + 3] = (byte) ((px >> 24) & 0xFF);
            }
            return new LoadResult(true, "", OUTPUT_SIZE, OUTPUT_SIZE, rgba);
        } catch (Throwable t) {
            return LoadResult.fail(HudI18n.t("Avatar load error: ") + t.getMessage());
        }
    }

    /** Client-side SSRF URL guard matching server AvatarUrlValidator. */
    public static UrlCheckResult validateRemoteAvatarUrl(String rawUrl) {
        return validateRemoteAvatarUrl(rawUrl, InetAddress::getAllByName);
    }

    public static UrlCheckResult validateRemoteAvatarUrl(String rawUrl, DnsResolver resolver) {
        if (rawUrl == null || rawUrl.isBlank()) return UrlCheckResult.deny("EMPTY_URL", HudI18n.t("URL cannot be empty"));
        String trimmed = rawUrl.trim();
        if (trimmed.length() > 512) return UrlCheckResult.deny("URL_TOO_LONG", HudI18n.t("URL too long"));
        URI uri;
        try {
            uri = URI.create(trimmed);
        } catch (Exception e) {
            return UrlCheckResult.deny("MALFORMED_URL", HudI18n.t("Malformed URL"));
        }
        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
        if (!"https".equals(scheme)) {
            return UrlCheckResult.deny("HTTPS_REQUIRED", HudI18n.t("HTTPS required"));
        }
        if (uri.getRawUserInfo() != null && !uri.getRawUserInfo().isEmpty()) {
            return UrlCheckResult.deny("USERINFO_FORBIDDEN", HudI18n.t("Credentials in URL forbidden"));
        }
        String host = uri.getHost();
        if (host == null || host.isBlank()) return UrlCheckResult.deny("MISSING_HOST", HudI18n.t("Missing host"));
        String low = host.toLowerCase(Locale.ROOT);
        if ("localhost".equals(low) || low.endsWith(".localhost") || low.endsWith(".local") || low.endsWith(".internal")) {
            return UrlCheckResult.deny("BLOCKED_HOST", HudI18n.t("Local/internal host blocked"));
        }
        int port = uri.getPort();
        if (port != -1 && port != 443) return UrlCheckResult.deny("PORT_FORBIDDEN", HudI18n.t("Only port 443 allowed"));
        try {
            InetAddress[] addrs = resolver.resolveAll(host);
            if (addrs == null || addrs.length == 0) return UrlCheckResult.deny("DNS_EMPTY", HudI18n.t("Empty DNS result"));
            for (InetAddress a : addrs) {
                if (a == null || isBlockedAddress(a)) {
                    return UrlCheckResult.deny("SSRF_BLOCKED_IP", HudI18n.t("Private/loopback/reserved IP blocked"));
                }
            }
        } catch (Exception e) {
            return UrlCheckResult.deny("DNS_FAILED", HudI18n.t("DNS resolution failed"));
        }
        return UrlCheckResult.ok();
    }

    public static boolean isBlockedAddress(InetAddress addr) {
        if (addr == null) return true;
        if (addr.isAnyLocalAddress() || addr.isLoopbackAddress() || addr.isLinkLocalAddress()
                || addr.isSiteLocalAddress() || addr.isMulticastAddress()) {
            return true;
        }
        byte[] raw = addr.getAddress();
        if (addr instanceof Inet4Address || raw.length == 4) {
            return isBlockedIpv4(raw, 0);
        }
        if (addr instanceof Inet6Address && raw.length == 16) {
            // 1. IPv4-mapped IPv6 ::ffff:a.b.c.d
            boolean zero10 = true;
            for (int i = 0; i < 10; i++) {
                if (raw[i] != 0) { zero10 = false; break; }
            }
            if (zero10 && (raw[10] & 0xFF) == 0xFF && (raw[11] & 0xFF) == 0xFF) {
                return isBlockedIpv4(raw, 12);
            }
            // 2. A-P2-02: IPv4-compatible IPv6 ::a.b.c.d
            if (zero10 && raw[10] == 0 && raw[11] == 0) {
                if (raw[12] == 0 && raw[13] == 0 && raw[14] == 0 && ((raw[15] & 0xFF) <= 1)) return true;
                return isBlockedIpv4(raw, 12);
            }
            int b0 = raw[0] & 0xFF;
            int b1 = raw[1] & 0xFF;
            int b2 = raw[2] & 0xFF;
            int b3 = raw[3] & 0xFF;
            // 3. A-P2-02: NAT64 64:ff9b::/96 & local-use 64:ff9b:1::/48
            if (b0 == 0x00 && b1 == 0x64 && b2 == 0xFF && b3 == 0x9B) {
                if ((raw[4] & 0xFF) == 0x00 && (raw[5] & 0xFF) == 0x01) return true;
                boolean nat64ZeroMid = true;
                for (int i = 4; i < 12; i++) {
                    if (raw[i] != 0) { nat64ZeroMid = false; break; }
                }
                if (nat64ZeroMid && isBlockedIpv4(raw, 12)) return true;
            }
            // 4. A-P2-02: 6to4 2002::/16 (embedded IPv4 in bytes 2..5)
            if (b0 == 0x20 && b1 == 0x02 && isBlockedIpv4(raw, 2)) return true;
            // 5. A-P2-02: Teredo 2001:0000::/32
            if (b0 == 0x20 && b1 == 0x01 && b2 == 0x00 && b3 == 0x00) {
                byte[] invertedClient = new byte[]{
                        (byte) (~raw[12] & 0xFF), (byte) (~raw[13] & 0xFF),
                        (byte) (~raw[14] & 0xFF), (byte) (~raw[15] & 0xFF)
                };
                if (isBlockedIpv4(raw, 4) || isBlockedIpv4(invertedClient, 0)) return true;
            }
            if ((b0 & 0xFE) == 0xFC) return true;
            if (b0 == 0xFE && (b1 & 0xC0) == 0x80) return true;
            if (b0 == 0xFF) return true;
            if (b0 == 0x20 && b1 == 0x01 && b2 == 0x0D && b3 == 0xB8) return true;
        }
        return false;
    }

    private static boolean isBlockedIpv4(byte[] raw, int off) {
        int b0 = raw[off] & 0xFF;
        int b1 = raw[off + 1] & 0xFF;
        int b2 = raw[off + 2] & 0xFF;
        if (b0 == 0 || b0 == 10 || b0 == 127 || b0 >= 224) return true;
        if (b0 == 100 && (b1 & 0xC0) == 64) return true;
        if (b0 == 169 && b1 == 254) return true;
        if (b0 == 172 && (b1 & 0xF0) == 16) return true;
        if (b0 == 192 && b1 == 0 && (b2 == 0 || b2 == 2)) return true;
        if (b0 == 192 && b1 == 168) return true;
        return b0 == 198 && (b1 == 18 || b1 == 19);
    }
}
