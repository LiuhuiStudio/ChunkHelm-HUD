package net.liuhui.ai.hud;

import java.nio.charset.StandardCharsets;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * V5.7.0 Track A — Player Local Chat Exporter for Standard (Non-Ephemeral) Sessions.
 *
 * <p>Writes directly to the player's local disk under {@code <mcRunDir>/liuhui-ai-exports/}
 * with zero server disk/bandwidth overhead:</p>
 * <ul>
 *   <li>Hard-blocked for Ephemeral Creative sessions ({@code isEphemeral == true}).</li>
 *   <li>Neutral unique filename ({@code chat_<yyyyMMdd_HHmmss>_<4hex>.md/.json}) with {@link StandardOpenOption#CREATE_NEW}
 *       collision retry — NEVER leaks session title in filename or notice, NEVER overwrites same-second exports.</li>
 *   <li>Strict path confinement ({@code normalized.startsWith(exportDir)}).</li>
 *   <li>Exports ONLY visible {@code user} + {@code assistant} turns — uniformly scrubs common secret token patterns
 *       across session title, assistant badges, and message bodies.</li>
 * </ul>
 */
public final class HudChatExporter {

    public static final String EXPORT_DIR_NAME = "liuhui-ai-exports";
    public static final String AI_DISCLAIMER_CN = "AI 生成内容，仅供参考";
    public static final String AI_DISCLAIMER_EN = "AI-generated content for reference only.";
    public static final String REDACTION_SCOPE_NOTE_CN =
            "仅自动脱敏常见 Token/API Key 样式（Bearer/sk-/gsk_/AIza/cfat_/ghp_/xoxb- 等），不保证涵盖任意自由文本敏感词，分享前请自行复核。";
    public static final String REDACTION_SCOPE_NOTE_EN =
            "Automatically redacts common Token/API Key patterns (Bearer/sk-/gsk_/AIza/cfat_/ghp_/xoxb-). Review before sharing.";

    private static final SecureRandom RNG = new SecureRandom();
    private static final DateTimeFormatter FILE_TS_FMT =
            DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss", Locale.ROOT).withZone(ZoneId.systemDefault());
    private static final DateTimeFormatter HUMAN_TS_FMT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss", Locale.ROOT).withZone(ZoneId.systemDefault());

    private static final Set<String> WINDOWS_RESERVED_NAMES = Set.of(
            "CON", "PRN", "AUX", "NUL",
            "COM1", "COM2", "COM3", "COM4", "COM5", "COM6", "COM7", "COM8", "COM9",
            "LPT1", "LPT2", "LPT3", "LPT4", "LPT5", "LPT6", "LPT7", "LPT8", "LPT9"
    );

    private static final Pattern SECRET_TOKEN_PAT = Pattern.compile(
            "(?i)(?:Bearer\\s+[A-Za-z0-9._\\-]{8,}|\\b(?:sk-[A-Za-z0-9._\\-]{8,}|gsk_[A-Za-z0-9._\\-]{8,}|AIza[A-Za-z0-9._\\-]{8,}|cfat_[A-Za-z0-9._\\-]{8,}|ghp_[A-Za-z0-9._\\-]{8,}|xox[baprs]-[A-Za-z0-9._\\-]{8,}))"
    );

    public record ExportResult(boolean ok, Path file, String fileName, String message) {
        public static ExportResult fail(String message) {
            return new ExportResult(false, null, "", message == null ? HudI18n.t("Export failed", "导出失败") : message);
        }
    }

    private HudChatExporter() {}

    /**
     * Strips path traversal sequences, directory separators, Windows-illegal characters,
     * control characters, and reserved device names.
     */
    public static String sanitizeTitleForFilename(String rawTitle) {
        String s = rawTitle == null ? "" : HarnessHudState.stripVariationSelectors(rawTitle).trim();
        // Strip traversal and separators first
        s = s.replace("..", "_");
        s = s.replace('/', '_').replace('\\', '_');
        // Strip Windows illegal chars & control chars
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c < 0x20 || c == 0x7F
                    || c == '<' || c == '>' || c == ':' || c == '"'
                    || c == '|' || c == '?' || c == '*') {
                sb.append('_');
            } else {
                sb.append(c);
            }
        }
        String cleaned = sb.toString()
                .replaceAll("\\s+", "_")
                .replaceAll("_+", "_")
                .replaceAll("^[._]+|[._]+$", "");
        if (cleaned.isEmpty()) {
            cleaned = "chat";
        }
        if (cleaned.length() > 48) {
            cleaned = cleaned.substring(0, 48).replaceAll("[._]+$", "");
            if (cleaned.isEmpty()) cleaned = "chat";
        }
        if (WINDOWS_RESERVED_NAMES.contains(cleaned.toUpperCase(Locale.ROOT))) {
            cleaned = "chat_" + cleaned;
        }
        return cleaned;
    }

    public static String redactExportText(String raw) {
        if (raw == null || raw.isEmpty()) return "";
        return SECRET_TOKEN_PAT.matcher(raw).replaceAll("[REDACTED]");
    }

    private static String randomHex4() {
        return String.format(Locale.ROOT, "%04x", RNG.nextInt(0x10000));
    }

    public static String formatMarkdown(String sessionTitle, List<HarnessHudState.FeedEntry> feed, long nowMs) {
        boolean zh = HudI18n.isZh();
        String rawTitle = (sessionTitle == null || sessionTitle.isBlank()) ? (zh ? "AI 对话记录" : "ChunkHelm Chat Export") : sessionTitle.trim();
        String title = redactExportText(HarnessHudState.stripVariationSelectors(rawTitle));
        String humanTs = HUMAN_TS_FMT.format(Instant.ofEpochMilli(nowMs));
        StringBuilder md = new StringBuilder(1024);
        md.append("# ").append(title).append("\n\n");
        md.append(zh ? "- 导出时间：" : "- Exported at: ").append(humanTs).append("\n");
        md.append(zh ? "- 声明：" : "- Disclaimer: ").append(zh ? AI_DISCLAIMER_CN : AI_DISCLAIMER_EN).append("\n");
        md.append(zh ? "- 脱敏说明：" : "- Redaction: ").append(zh ? REDACTION_SCOPE_NOTE_CN : REDACTION_SCOPE_NOTE_EN).append("\n\n");
        md.append("---\n\n");

        int exported = 0;
        if (feed != null) {
            for (HarnessHudState.FeedEntry entry : feed) {
                if (entry == null || entry.isError()) continue;
                String body = redactExportText(entry.text() == null ? "" : entry.text().trim());
                if (body.isEmpty()) continue;
                if (entry.isUser()) {
                    md.append(zh ? "## 用户\n\n" : "## User\n\n").append(body).append("\n\n");
                } else {
                    String rawBadge = (entry.personaBadge() == null || entry.personaBadge().isBlank())
                            ? (zh ? "AI 助手" : "ChunkHelm") : entry.personaBadge().trim();
                    String badge = redactExportText(HarnessHudState.stripVariationSelectors(HudI18n.localizePersonaBadge(rawBadge)));
                    md.append("## ").append(badge).append("\n\n").append(body).append("\n\n");
                }
                exported++;
            }
        }
        if (exported == 0) {
            md.append(zh ? "（当前会话暂无可导出的对话内容）\n" : "(No exportable messages in this session)\n");
        }
        return md.toString();
    }

    public static String formatJson(String sessionTitle, List<HarnessHudState.FeedEntry> feed, long nowMs) {
        boolean zh = HudI18n.isZh();
        String rawTitle = (sessionTitle == null || sessionTitle.isBlank()) ? (zh ? "AI 对话记录" : "ChunkHelm Chat Export") : sessionTitle.trim();
        String title = redactExportText(HarnessHudState.stripVariationSelectors(rawTitle));
        StringBuilder sb = new StringBuilder(1024);
        sb.append("{\n");
        sb.append("  \"schema\": \"liuhuiai-hud-local-export-v1\",\n");
        sb.append("  \"title\": \"").append(escapeJson(title)).append("\",\n");
        sb.append("  \"exportedAt\": \"").append(HUMAN_TS_FMT.format(Instant.ofEpochMilli(nowMs))).append("\",\n");
        sb.append("  \"disclaimer\": \"").append(zh ? AI_DISCLAIMER_CN : AI_DISCLAIMER_EN).append("\",\n");
        sb.append("  \"redactionNote\": \"").append(escapeJson(zh ? REDACTION_SCOPE_NOTE_CN : REDACTION_SCOPE_NOTE_EN)).append("\",\n");
        sb.append("  \"turns\": [\n");
        boolean first = true;
        if (feed != null) {
            for (HarnessHudState.FeedEntry entry : feed) {
                if (entry == null || entry.isError()) continue;
                String body = redactExportText(entry.text() == null ? "" : entry.text().trim());
                if (body.isEmpty()) continue;
                if (!first) sb.append(",\n");
                String role = entry.isUser() ? "user" : "assistant";
                String author = entry.isUser() ? "user" : redactExportText(HarnessHudState.stripVariationSelectors(
                        (entry.personaBadge() == null || entry.personaBadge().isBlank())
                                ? (zh ? "AI 助手" : "ChunkHelm")
                                : HudI18n.localizePersonaBadge(entry.personaBadge().trim())));
                sb.append("    {\"role\": \"").append(role)
                        .append("\", \"author\": \"").append(escapeJson(author))
                        .append("\", \"text\": \"").append(escapeJson(body)).append("\"}");
                first = false;
            }
        }
        sb.append("\n  ]\n}\n");
        return sb.toString();
    }

    private static String escapeJson(String s) {
        if (s == null || s.isEmpty()) return "";
        StringBuilder out = new StringBuilder(s.length() + 8);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"' -> out.append("\\\"");
                case '\\' -> out.append("\\\\");
                case '\n' -> out.append("\\n");
                case '\r' -> out.append("\\r");
                case '\t' -> out.append("\\t");
                default -> {
                    if (c < 0x20) out.append(String.format(Locale.ROOT, "\\u%04x", (int) c));
                    else out.append(c);
                }
            }
        }
        return out.toString();
    }

    public static ExportResult exportSessionMarkdown(
            Path mcRunDir,
            String sessionTitle,
            List<HarnessHudState.FeedEntry> feed,
            boolean isEphemeral,
            long nowMs
    ) {
        return exportInternal(mcRunDir, sessionTitle, feed, isEphemeral, nowMs, false);
    }

    public static ExportResult exportSessionJson(
            Path mcRunDir,
            String sessionTitle,
            List<HarnessHudState.FeedEntry> feed,
            boolean isEphemeral,
            long nowMs
    ) {
        return exportInternal(mcRunDir, sessionTitle, feed, isEphemeral, nowMs, true);
    }

    private static ExportResult exportInternal(
            Path mcRunDir,
            String sessionTitle,
            List<HarnessHudState.FeedEntry> feed,
            boolean isEphemeral,
            long nowMs,
            boolean asJson
    ) {
        if (isEphemeral) {
            return ExportResult.fail(HudI18n.t("Export is disabled in Ephemeral mode", "临时创意模式禁止导出对话"));
        }
        if (mcRunDir == null) {
            return ExportResult.fail(HudI18n.t("Minecraft run directory unavailable", "未找到客户端运行目录，无法导出"));
        }
        if (feed == null || feed.stream().noneMatch(e -> e != null && !e.isError() && e.text() != null && !e.text().isBlank())) {
            return ExportResult.fail(HudI18n.t("No exportable messages in this session", "当前会话暂无可导出的对话内容"));
        }
        try {
            Path exportDir = mcRunDir.toAbsolutePath().normalize().resolve(EXPORT_DIR_NAME).normalize();
            Files.createDirectories(exportDir);

            String stamp = FILE_TS_FMT.format(Instant.ofEpochMilli(nowMs));
            String ext = asJson ? ".json" : ".md";
            String content = asJson
                    ? formatJson(sessionTitle, feed, nowMs)
                    : formatMarkdown(sessionTitle, feed, nowMs);

            for (int attempt = 0; attempt < 16; attempt++) {
                String fileName = "chat_" + stamp + "_" + randomHex4() + ext;
                Path outFile = exportDir.resolve(fileName).normalize();
                if (!outFile.startsWith(exportDir) || !outFile.getParent().equals(exportDir)) {
                    return ExportResult.fail(HudI18n.t("Export path security check failed", "导出路径安全校验失败"));
                }
                try {
                    Files.writeString(outFile, content, StandardCharsets.UTF_8, StandardOpenOption.CREATE_NEW);
                    return new ExportResult(true, outFile, fileName,
                            HudI18n.t("✓ Exported chat to " + EXPORT_DIR_NAME + "/" + fileName,
                                    "✓ 已导出对话至 " + EXPORT_DIR_NAME + "/" + fileName));
                } catch (FileAlreadyExistsException ignored) {
                    // Retry with fresh 4-hex suffix
                }
            }
            return ExportResult.fail(HudI18n.t("Export failed: too many filename collisions", "导出失败：目标文件名冲突过多，请稍后重试"));
        } catch (Exception e) {
            return ExportResult.fail(HudI18n.t("Export failed: ", "导出失败：") + e.getMessage());
        }
    }
}
