package net.liuhui.ai.hud;

import java.util.List;

/**
 * Pure-Java responsive layout geometry engine & Z-order hit-box helper for LiuhuiAI HUD V3.0.
 * Muse + Antigravity skeleton: ultra-slim left icon rail, collapsible history drawer,
 * mode-specific right drawer (collapsed by default in CHAT for 75%-92% chat width),
 * and true proportional {@code uiScale} linkage across EVERY chrome dimension.
 */
public final class HudLayoutMetrics {

    public static final int TOP_BAR_H = 32;
    public static final int CENTER_MAX_W = 680;
    public static final int MAX_COMPOSER_LINES = 4;
    public static final int MIN_FEED_VIEWPORT_H = 44;
    public static final int POPOVER_MARGIN = 4;
    public static final int FEED_TOP_PAD = 6;
    public static final int FEED_BOTTOM_PAD = 6;
    public static final int FEED_CARD_GAP = 6;
    public static final int FEED_COMPOSER_GAP = 4;
    public static final int MIN_CENTER_W = 160;
    public static final int AGENT_RIGHT_DRAWER_MIN_SW = 420;
    public static final int HARNESS_RIGHT_DRAWER_MIN_SW = 460;

    public record FeedLayoutResult(int totalContentHeight, int[] cardTops, int[] cardBottoms) {}

    /**
     * Single source of truth for feed scroll-height calculation and card Y coordinates.
     * Used identically by both scroll-bound clamping and card rendering so card #0 top
     * is ALWAYS >= feedViewportRect.y when scrolled to maxScrollOffset.
     */
    public static FeedLayoutResult computeFeedLayout(
            List<Integer> cardHeights,
            int feedBottom,
            int scrollOffset
    ) {
        int n = cardHeights == null ? 0 : cardHeights.size();
        if (n == 0) {
            return new FeedLayoutResult(0, new int[0], new int[0]);
        }
        int totalH = FEED_TOP_PAD + FEED_BOTTOM_PAD;
        for (int i = 0; i < n; i++) {
            totalH += cardHeights.get(i);
            if (i + 1 < n) {
                totalH += FEED_CARD_GAP;
            }
        }
        int[] tops = new int[n];
        int[] bottoms = new int[n];
        int yCursor = feedBottom - FEED_BOTTOM_PAD + scrollOffset;
        for (int i = n - 1; i >= 0; i--) {
            int h = cardHeights.get(i);
            bottoms[i] = yCursor;
            tops[i] = yCursor - h;
            yCursor = tops[i] - FEED_CARD_GAP;
        }
        return new FeedLayoutResult(totalH, tops, bottoms);
    }

    public record Rect(int x, int y, int w, int h) {
        public static final Rect EMPTY = new Rect(0, 0, 0, 0);

        public int right() { return x + w; }
        public int bottom() { return y + h; }
        public boolean isEmpty() { return w <= 0 || h <= 0; }

        public boolean contains(double mx, double my) {
            return !isEmpty() && mx >= x && mx <= x + w && my >= y && my <= y + h;
        }

        public boolean overlaps(Rect other) {
            if (this.isEmpty() || other == null || other.isEmpty()) return false;
            return this.x < other.right() && this.right() > other.x
                    && this.y < other.bottom() && this.bottom() > other.y;
        }
    }

    public record HitBox(int x, int y, int w, int h, Runnable action) {
        public boolean contains(double mx, double my) {
            return w > 0 && h > 0 && mx >= x && mx <= x + w && my >= y && my <= y + h;
        }
    }

    public enum ClickOutcome {
        POPOVER_HIT,
        POPOVER_DISMISSED,
        POPOVER_CONSUMED,
        BASE_HIT,
        MISS
    }

    /**
     * Strict Z-order click dispatcher: when ANY popover/modal is open, clicks can NEVER fall through to baseHitBoxes!
     */
    public static ClickOutcome dispatchClick(
            double mx,
            double my,
            boolean hasActivePopover,
            Rect popoverBounds,
            List<HitBox> popoverHitBoxes,
            List<HitBox> baseHitBoxes,
            Runnable onDismissPopover
    ) {
        if (hasActivePopover) {
            if (popoverHitBoxes != null) {
                for (int i = popoverHitBoxes.size() - 1; i >= 0; i--) {
                    HitBox b = popoverHitBoxes.get(i);
                    if (b.contains(mx, my)) {
                        if (b.action() != null) b.action().run();
                        return ClickOutcome.POPOVER_HIT;
                    }
                }
            }
            if (popoverBounds != null && popoverBounds.contains(mx, my)) {
                return ClickOutcome.POPOVER_CONSUMED;
            }
            if (onDismissPopover != null) onDismissPopover.run();
            return ClickOutcome.POPOVER_DISMISSED;
        }
        if (baseHitBoxes != null) {
            for (int i = baseHitBoxes.size() - 1; i >= 0; i--) {
                HitBox b = baseHitBoxes.get(i);
                if (b.contains(mx, my)) {
                    if (b.action() != null) b.action().run();
                    return ClickOutcome.BASE_HIT;
                }
            }
        }
        return ClickOutcome.MISS;
    }

    private final int screenW;
    private final int screenH;
    private final boolean fullscreen;
    private final float uiScale;
    private final HarnessHudState.UiMode uiMode;
    private final boolean showIconRail;
    private final boolean showHistoryDrawer;
    private final boolean showRightRail;
    private final boolean compactTopBar;
    private final boolean ultraCompactTopBar;
    private final boolean compactRightRail;
    private final int iconRailWidth;
    private final int historyDrawerWidth;
    private final int rightDrawerWidth;
    private final int topBarHeight;
    private final int composerBaseHeight;
    private final int composerRow2Height;
    private final int avatarSize;
    private final int rowHeight;
    private final int cardPadding;
    private final Rect workspaceRect;
    private final Rect iconRailRect;
    private final Rect historyDrawerRect;
    private final Rect leftRailRect;
    private final Rect rightRailRect;
    private final Rect centerRect;
    private final Rect topBarRect;
    private final Rect feedViewportRect;
    private final Rect composerRect;
    private final int contentX;
    private final int contentW;
    private final float composerFontScale;
    private final int composerLineStep;
    private final int composerLineCount;
    private final int composerInputH;

    private HudLayoutMetrics(
            int screenW,
            int screenH,
            boolean fullscreen,
            float uiScale,
            HarnessHudState.UiMode uiMode,
            boolean showIconRail,
            boolean showHistoryDrawer,
            boolean showRightRail,
            boolean compactTopBar,
            boolean ultraCompactTopBar,
            boolean compactRightRail,
            int iconRailWidth,
            int historyDrawerWidth,
            int rightDrawerWidth,
            int topBarHeight,
            int composerBaseHeight,
            int composerRow2Height,
            int avatarSize,
            int rowHeight,
            int cardPadding,
            Rect workspaceRect,
            Rect iconRailRect,
            Rect historyDrawerRect,
            Rect leftRailRect,
            Rect rightRailRect,
            Rect centerRect,
            Rect topBarRect,
            Rect feedViewportRect,
            Rect composerRect,
            int contentX,
            int contentW,
            float composerFontScale,
            int composerLineStep,
            int composerLineCount,
            int composerInputH
    ) {
        this.screenW = screenW;
        this.screenH = screenH;
        this.fullscreen = fullscreen;
        this.uiScale = uiScale;
        this.uiMode = uiMode;
        this.showIconRail = showIconRail;
        this.showHistoryDrawer = showHistoryDrawer;
        this.showRightRail = showRightRail;
        this.compactTopBar = compactTopBar;
        this.ultraCompactTopBar = ultraCompactTopBar;
        this.compactRightRail = compactRightRail;
        this.iconRailWidth = iconRailWidth;
        this.historyDrawerWidth = historyDrawerWidth;
        this.rightDrawerWidth = rightDrawerWidth;
        this.topBarHeight = topBarHeight;
        this.composerBaseHeight = composerBaseHeight;
        this.composerRow2Height = composerRow2Height;
        this.avatarSize = avatarSize;
        this.rowHeight = rowHeight;
        this.cardPadding = cardPadding;
        this.workspaceRect = workspaceRect;
        this.iconRailRect = iconRailRect;
        this.historyDrawerRect = historyDrawerRect;
        this.leftRailRect = leftRailRect;
        this.rightRailRect = rightRailRect;
        this.centerRect = centerRect;
        this.topBarRect = topBarRect;
        this.feedViewportRect = feedViewportRect;
        this.composerRect = composerRect;
        this.contentX = contentX;
        this.contentW = contentW;
        this.composerFontScale = composerFontScale;
        this.composerLineStep = composerLineStep;
        this.composerLineCount = composerLineCount;
        this.composerInputH = composerInputH;
    }

    /** Backwards-compatible V2.2.3 7-arg overload. */
    public static HudLayoutMetrics compute(
            int screenW,
            int screenH,
            boolean fullscreen,
            boolean rightRailOpen,
            float slideProgress,
            float fontScale,
            int composerLineCount
    ) {
        return compute(screenW, screenH, fullscreen, rightRailOpen, slideProgress, fontScale, composerLineCount, false);
    }

    /** Backwards-compatible V2.2.3 8-arg overload. */
    public static HudLayoutMetrics compute(
            int screenW,
            int screenH,
            boolean fullscreen,
            boolean rightRailOpen,
            float slideProgress,
            float fontScale,
            int composerLineCount,
            boolean busy
    ) {
        float uiS = Float.isFinite(fontScale)
                ? Math.max(HudPreferencesStore.MIN_UI_SCALE, Math.min(HudPreferencesStore.MAX_UI_SCALE, fontScale))
                : HudPreferencesStore.DEFAULT_UI_SCALE;
        return compute(screenW, screenH, fullscreen, rightRailOpen, false,
                HarnessHudState.UiMode.HARNESS, slideProgress, uiS, composerLineCount, busy);
    }

    /**
     * Full V3.0 Muse + Antigravity responsive geometry engine.
     * Every chrome dimension scales proportionally with {@code uiScale} ({@code 0.75..1.30}).
     */
    public static HudLayoutMetrics compute(
            int screenW,
            int screenH,
            boolean fullscreen,
            boolean rightRailOpen,
            boolean historyDrawerOpen,
            HarnessHudState.UiMode uiMode,
            float slideProgress,
            float uiScale,
            int composerLineCount,
            boolean busy
    ) {
        int sw = Math.max(200, screenW);
        int sh = Math.max(140, screenH);
        float eased = Math.max(0.0f, Math.min(1.0f, slideProgress));
        float s = Float.isFinite(uiScale)
                ? Math.max(HudPreferencesStore.MIN_UI_SCALE, Math.min(HudPreferencesStore.MAX_UI_SCALE, uiScale))
                : HudPreferencesStore.DEFAULT_UI_SCALE;
        HarnessHudState.UiMode mode = uiMode == null ? HarnessHudState.UiMode.HARNESS : uiMode;

        // Proportionally scaled chrome metrics (ALL linked to uiScale!)
        int baseIconW = clampInt(Math.round(42.0f * s), 32, 54);
        int baseHistW = clampInt(Math.round(176.0f * s), 124, 224);
        int baseRightW = clampInt(Math.round(196.0f * s), 136, 250);
        int topBarH = clampInt(Math.round(32.0f * s), 24, 42);
        int row2H = clampInt(Math.round(25.0f * s), 19, 34);
        int avatarSz = clampInt(Math.round(18.0f * s), 13, 24);
        int rowH = clampInt(Math.round(20.0f * s), 15, 27);
        int cardPad = clampInt(Math.round(10.0f * s), 6, 14);
        int inputPad = clampInt(Math.round(9.0f * s), 6, 13);
        int lineStep = Math.max(9, Math.round(10.5f * s));
        int composerBaseH = lineStep + inputPad + row2H;

        Rect workspace;
        Rect iconRail;
        Rect historyDrawer;
        Rect leftRail;
        Rect rightRail;
        Rect center;
        boolean showIcon;
        boolean showHist;
        boolean showRight;
        int effIconW = 0;
        int effHistW = 0;
        int effRightW = 0;

        if (fullscreen) {
            workspace = new Rect(0, 0, sw, sh);
            showIcon = sw >= 260;
            effIconW = showIcon ? baseIconW : 0;

            int minRightSw = mode == HarnessHudState.UiMode.AGENT
                    ? AGENT_RIGHT_DRAWER_MIN_SW
                    : (mode == HarnessHudState.UiMode.HARNESS ? HARNESS_RIGHT_DRAWER_MIN_SW : Integer.MAX_VALUE);
            boolean modeAllowsRight = (mode != HarnessHudState.UiMode.CHAT);
            showRight = rightRailOpen && modeAllowsRight && sw >= minRightSw
                    && (sw - effIconW - baseRightW >= MIN_CENTER_W);
            effRightW = showRight ? baseRightW : 0;

            showHist = historyDrawerOpen && (sw - effIconW - effRightW - baseHistW >= MIN_CENTER_W);
            effHistW = showHist ? baseHistW : 0;

            iconRail = showIcon ? new Rect(0, 0, effIconW, sh) : Rect.EMPTY;
            historyDrawer = showHist ? new Rect(effIconW, 0, effHistW, sh) : Rect.EMPTY;
            int leftTotal = effIconW + effHistW;
            leftRail = leftTotal > 0 ? new Rect(0, 0, leftTotal, sh) : Rect.EMPTY;
            rightRail = showRight ? new Rect(sw - effRightW, 0, effRightW, sh) : Rect.EMPTY;
            int centerW = Math.max(MIN_CENTER_W, sw - leftTotal - effRightW);
            center = new Rect(leftTotal, 0, centerW, sh);
        } else {
            int maxDrawer = Math.min(440, sw);
            int targetW = Math.max(Math.min(268, sw), Math.min(maxDrawer, Math.round(sw * 0.46f)));
            int curLeft = Math.round(sw - (targetW * eased));
            workspace = new Rect(curLeft, 0, targetW, sh);
            // Inside sidebar drawer, still show the ultra-slim Muse icon rail when space permits
            showIcon = targetW >= 256;
            effIconW = showIcon ? clampInt(Math.round(36.0f * s), 30, 46) : 0;
            showHist = historyDrawerOpen && showIcon && (targetW - effIconW - baseHistW >= 150);
            effHistW = showHist ? Math.min(baseHistW, targetW - effIconW - 150) : 0;
            showRight = false;
            effRightW = 0;

            iconRail = showIcon ? new Rect(curLeft, 0, effIconW, sh) : Rect.EMPTY;
            historyDrawer = showHist ? new Rect(curLeft + effIconW, 0, effHistW, sh) : Rect.EMPTY;
            int leftTotal = effIconW + effHistW;
            leftRail = leftTotal > 0 ? new Rect(curLeft, 0, leftTotal, sh) : Rect.EMPTY;
            rightRail = Rect.EMPTY;
            center = new Rect(curLeft + leftTotal, 0, Math.max(120, targetW - leftTotal), sh);
        }

        Rect topBar = new Rect(center.x(), 0, center.w(), topBarH);
        int sidePad = fullscreen ? clampInt(Math.round(16.0f * s), 8, 22) : clampInt(Math.round(10.0f * s), 6, 14);
        int scaledMaxW = Math.round(CENTER_MAX_W * Math.max(0.85f, s));
        int contentW = fullscreen
                ? Math.max(120, Math.min(scaledMaxW, center.w() - sidePad * 2))
                : Math.max(116, center.w() - sidePad * 2);
        int contentX = center.x() + (center.w() - contentW) / 2;

        // Multi-line composer height scaled by uiScale and clamped to preserve minimum feed viewport!
        int requestedLines = Math.max(1, Math.min(MAX_COMPOSER_LINES, composerLineCount));
        int bottomPad = sh < 220 ? 4 : clampInt(Math.round(6.0f * s), 4, 9);
        int progressH = busy ? clampInt(Math.round(16.0f * s), 13, 22) : 0;
        int topGap = 4;
        int maxComposerH = Math.max(36, sh - topBarH - topGap - progressH - FEED_COMPOSER_GAP - bottomPad - MIN_FEED_VIEWPORT_H);

        int effLines = requestedLines;
        int inputH = effLines * lineStep + inputPad;
        int composerH = inputH + row2H;
        while (effLines > 1 && composerH > maxComposerH) {
            effLines--;
            inputH = effLines * lineStep + inputPad;
            composerH = inputH + row2H;
        }
        composerH = Math.min(composerH, maxComposerH);
        inputH = Math.max(15, composerH - row2H);

        int composerY = sh - composerH - bottomPad;
        Rect composerRect = new Rect(contentX, composerY, contentW, composerH);

        int feedTop = topBarH + topGap;
        int feedBottom = Math.max(feedTop + MIN_FEED_VIEWPORT_H, composerY - progressH - FEED_COMPOSER_GAP);
        Rect feedViewport = new Rect(center.x(), feedTop, center.w(), Math.max(MIN_FEED_VIEWPORT_H, feedBottom - feedTop));

        boolean compactTop = center.w() < 340;
        boolean ultraCompactTop = center.w() < 260;
        boolean compactRight = sh < 320;

        return new HudLayoutMetrics(
                sw, sh, fullscreen, s, mode,
                showIcon, showHist, showRight, compactTop, ultraCompactTop, compactRight,
                effIconW, effHistW, effRightW, topBarH, composerBaseH, row2H,
                avatarSz, rowH, cardPad,
                workspace, iconRail, historyDrawer, leftRail, rightRail, center,
                topBar, feedViewport, composerRect,
                contentX, contentW, s, lineStep, effLines, inputH
        );
    }

    /**
     * Clamps any floating popover/modal strictly within screen bounds (with margin),
     * shrinking dimensions gracefully if the screen itself is tiny.
     */
    public static Rect clampPopover(int desiredX, int desiredY, int w, int h, int screenW, int screenH) {
        int m = POPOVER_MARGIN;
        int maxW = Math.max(80, screenW - m * 2);
        int maxH = Math.max(60, screenH - m * 2);
        int cw = Math.max(1, Math.min(w, maxW));
        int ch = Math.max(1, Math.min(h, maxH));
        int cx = Math.max(m, Math.min(screenW - cw - m, desiredX));
        int cy = Math.max(m, Math.min(screenH - ch - m, desiredY));
        return new Rect(cx, cy, cw, ch);
    }

    /**
     * Compact-screen / sidebar floating overlay rect for the Agent or Harness right drawer
     * when the inline right rail cannot fit beside the center feed.
     */
    public static Rect computeCompactRightDrawerRect(int screenW, int screenH, float uiScale) {
        int sw = Math.max(200, screenW);
        int sh = Math.max(140, screenH);
        float s = Float.isFinite(uiScale)
                ? Math.max(HudPreferencesStore.MIN_UI_SCALE, Math.min(HudPreferencesStore.MAX_UI_SCALE, uiScale))
                : HudPreferencesStore.DEFAULT_UI_SCALE;
        int w = clampInt(Math.round(212.0f * s), 164, Math.max(164, sw - 20));
        int topY = Math.max(20, clampInt(Math.round(32.0f * s), 24, 40));
        int h = Math.max(100, sh - topY - 6);
        int x = Math.max(4, sw - w - 4);
        return new Rect(x, topY, w, h);
    }

    public record PresetPickerLayout(
            Rect bounds,
            int cols,
            int cellW,
            int rowH,
            int rowGap,
            int headerH,
            int footerH,
            int totalRows,
            int visibleRows,
            int maxScroll,
            int clampedScroll
    ) {}

    /**
     * Pure-Java scrollable geometry for PRESET_PICKER modal (H-G).
     * Guarantees every persona row is reachable via scrolling even on tiny 285x160 viewports.
     */
    public static PresetPickerLayout computePresetPickerLayout(
            int screenW, int screenH, int centerX, int centerW, int personaCount, int scrollRow
    ) {
        int cols = screenW < 300 ? 1 : 2;
        int totalRows = Math.max(1, (int) Math.ceil(Math.max(0, personaCount) / (double) cols));
        int headerH = 34;
        int footerH = 26;
        int rowH = 30;
        int rowGap = 4;
        int rowStep = rowH + rowGap;
        int desiredW = Math.min(344, screenW - 20);
        int desiredH = headerH + totalRows * rowStep + footerH + 4;
        int cCenterX = centerX + centerW / 2;
        Rect bounds = clampPopover(
                cCenterX - desiredW / 2, (screenH - desiredH) / 2,
                desiredW, desiredH, screenW, screenH);
        int availH = Math.max(rowH, bounds.h() - headerH - footerH - 2);
        int visibleRows = Math.max(1, (availH + rowGap) / rowStep);
        visibleRows = Math.min(totalRows, visibleRows);
        int maxScroll = Math.max(0, totalRows - visibleRows);
        int clampedScroll = Math.max(0, Math.min(maxScroll, scrollRow));
        int rightPad = maxScroll > 0 ? 14 : 12;
        int cellW = cols == 1 ? (bounds.w() - 12 - rightPad) : ((bounds.w() - 18 - rightPad) / 2);
        return new PresetPickerLayout(bounds, cols, Math.max(60, cellW), rowH, rowGap, headerH, footerH,
                totalRows, visibleRows, maxScroll, clampedScroll);
    }

    private static int clampInt(int v, int min, int max) {
        return Math.max(min, Math.min(max, v));
    }

    public int screenW() { return screenW; }
    public int screenH() { return screenH; }
    public boolean fullscreen() { return fullscreen; }
    public float uiScale() { return uiScale; }
    public HarnessHudState.UiMode uiMode() { return uiMode; }
    public boolean showIconRail() { return showIconRail; }
    public boolean showHistoryDrawer() { return showHistoryDrawer; }
    public boolean showLeftRail() { return showIconRail || showHistoryDrawer; }
    public boolean showRightRail() { return showRightRail; }
    public boolean compactTopBar() { return compactTopBar; }
    public boolean ultraCompactTopBar() { return ultraCompactTopBar; }
    public boolean compactRightRail() { return compactRightRail; }
    public int iconRailWidth() { return iconRailWidth; }
    public int historyDrawerWidth() { return historyDrawerWidth; }
    public int rightDrawerWidth() { return rightDrawerWidth; }
    public int topBarHeight() { return topBarHeight; }
    public int composerBaseHeight() { return composerBaseHeight; }
    public int composerRow2Height() { return composerRow2Height; }
    public int avatarSize() { return avatarSize; }
    public int rowHeight() { return rowHeight; }
    public int cardPadding() { return cardPadding; }
    public Rect workspaceRect() { return workspaceRect; }
    public Rect iconRailRect() { return iconRailRect; }
    public Rect historyDrawerRect() { return historyDrawerRect; }
    public Rect leftRailRect() { return leftRailRect; }
    public Rect rightRailRect() { return rightRailRect; }
    public Rect centerRect() { return centerRect; }
    public Rect topBarRect() { return topBarRect; }
    public Rect feedViewportRect() { return feedViewportRect; }
    public Rect composerRect() { return composerRect; }
    public int contentX() { return contentX; }
    public int contentW() { return contentW; }
    public float composerFontScale() { return composerFontScale; }
    public int composerLineStep() { return composerLineStep; }
    public int composerLineCount() { return composerLineCount; }
    public int composerInputH() { return composerInputH; }
}
