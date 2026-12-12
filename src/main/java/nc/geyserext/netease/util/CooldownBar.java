/*
 * Copyright (c) 2026 EiluDick/ZDarkZ
 * Released under the MIT License.
 */

package nc.geyserext.netease.util;

/**
 * 把 Geyser 的攻击冷却提示改写成进度条。
 *
 * <p>Geyser 有两条冷却显示路径，网易客户端上都会变成难看的原始文本：</p>
 * <ol>
 *   <li>整合包生效时，Geyser 发的是 {@code TIP} 文本 {@code geyseropt:cooldown:crs12}
 *       （见 {@code GeyserSession#sendJsonUIData}），本应由资源包的 JSON UI 解析；
 *       但网易客户端不认这套协议，直接把整串显示在屏幕上方。</li>
 *   <li>整合包未生效时，Geyser 用 10 个 "˙" 字符拼成 "§8˙˙˙§7˙˙˙˙˙" 发到副标题/动作栏。</li>
 * </ol>
 *
 * <p>这里统一转换成方块进度条：已就绪部分按进度用绿/黄/红，未就绪部分固定深灰。</p>
 *
 * <p>字符全部用 \\u 转义，避免源码编码（Windows 默认 GBK）影响编译结果。</p>
 */
public final class CooldownBar {
    /** 网易 UI 数据文本前缀：{@code geyseropt:<type>:<value>}。 */
    private static final String UI_PREFIX = "geyseropt:cooldown:";
    /** 整合包路径下的“清空冷却”数据。 */
    private static final String UI_CLEAR = "non";
    /** 整合包路径的刻度：Geyser 用 round(progress * 16)。 */
    private static final int UI_STEPS = 16;
    /** 进度条格数。 */
    private static final int CELLS = 10;

    /** Geyser 冷却提示里的填充字符（˙）。 */
    private static final char GEYSER_FILL = '\u02D9';
    /** 冷却提示在 Geyser 里的两段颜色码。 */
    private static final String GEYSER_READY_COLOR = "\u00A78";
    private static final String GEYSER_IDLE_COLOR = "\u00A77";

    /** 进度条单元：整块方块。 */
    private static final String CELL = "\u2588";
    /** 就绪段颜色：满格绿色，过半黄色，否则红色。 */
    private static final String COLOR_FULL = "\u00A7a";
    private static final String COLOR_HALF = "\u00A7e";
    private static final String COLOR_LOW = "\u00A7c";
    /** 未就绪段：深灰方块。 */
    private static final String COLOR_EMPTY = "\u00A78";

    private CooldownBar() {}

    /**
     * 整合包路径：把 {@code geyseropt:cooldown:xxx} 转成进度条文本。
     *
     * @return 进度条文本；{@code "non"}（冷却结束）返回空串表示清空；其它文本返回 {@code null}
     */
    public static String rewriteUiData(String message) {
        if (message == null || !message.startsWith(UI_PREFIX)) return null;
        String data = message.substring(UI_PREFIX.length());
        if (UI_CLEAR.equals(data)) return "";

        // 形如 crs12 / htb7：前缀（crs/htb）+ 0..16 的刻度。
        int step = parseStep(data);
        if (step < 0) return null;
        // 用向上取整：Geyser 只在 progress < 1 时下发，最后一帧到不了 16 刻度，
        // 四舍五入会让进度条永远停在 8~9 格、看不到满格。
        int filled = (int) Math.ceil(step * (double) CELLS / UI_STEPS);
        return buildBar(clamp(filled, 0, CELLS), CELLS);
    }

    /** 满格进度条（冷却刚结束时短暂显示一下，避免“涨到一半就消失”）。 */
    public static String fullBar() {
        return buildBar(CELLS, CELLS);
    }

    /**
     * 非整合包路径：把 Geyser 的 "§8˙˙˙§7˙˙˙˙˙" 转成进度条文本。
     *
     * @return 进度条文本；不是冷却提示时返回 {@code null}
     */
    public static String rewriteTitle(String text) {
        if (text == null || text.length() < 5) return null;
        if (!text.startsWith(GEYSER_READY_COLOR)) return null;

        int split = text.indexOf(GEYSER_IDLE_COLOR, GEYSER_READY_COLOR.length());
        if (split < GEYSER_READY_COLOR.length()) return null;

        String ready = text.substring(GEYSER_READY_COLOR.length(), split);
        String idle = text.substring(split + GEYSER_IDLE_COLOR.length());
        // 只认“整段都是 ˙”的文本，避免误改聊天、标题、登录提示等其他包。
        if (!allFill(ready) || !allFill(idle)) return null;

        int filled = ready.length();
        int empty = idle.length();
        if (filled + empty == 0) return null;
        return buildBar(filled, filled + empty);
    }

    /** 解析 crs12 / htb7 里的刻度数字；失败返回 -1。 */
    private static int parseStep(String data) {
        int digitStart = 0;
        while (digitStart < data.length() && !isDigit(data.charAt(digitStart))) {
            digitStart++;
        }
        if (digitStart == 0 || digitStart >= data.length()) return -1;
        int step = 0;
        for (int i = digitStart; i < data.length(); i++) {
            char c = data.charAt(i);
            if (!isDigit(c)) return -1;
            step = step * 10 + (c - '0');
            if (step > 999) return -1;
        }
        return step;
    }

    private static boolean isDigit(char c) {
        return c >= '0' && c <= '9';
    }

    private static int clamp(int value, int min, int max) {
        return value < min ? min : Math.min(value, max);
    }

    private static boolean allFill(String part) {
        for (int i = 0; i < part.length(); i++) {
            if (part.charAt(i) != GEYSER_FILL) return false;
        }
        return true;
    }

    private static String buildBar(int filled, int total) {
        StringBuilder bar = new StringBuilder(total * (CELL.length() + 2));
        appendCells(bar, colorFor(filled, total), filled);
        appendCells(bar, COLOR_EMPTY, total - filled);
        return bar.toString();
    }

    private static String colorFor(int filled, int total) {
        if (filled >= total) return COLOR_FULL;
        return filled * 2 >= total ? COLOR_HALF : COLOR_LOW;
    }

    private static void appendCells(StringBuilder bar, String color, int count) {
        if (count <= 0) return;
        bar.append(color);
        for (int i = 0; i < count; i++) {
            bar.append(CELL);
        }
    }
}
