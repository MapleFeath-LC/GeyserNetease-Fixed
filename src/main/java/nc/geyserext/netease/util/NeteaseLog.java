/*
 * Copyright (c) 2026 EiluDick/ZDarkZ
 * Released under the MIT License.
 */

package nc.geyserext.netease.util;

import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * 扩展统一日志出口。
 *
 * <p>Geyser 的 {@code ExtensionLogger} 名字取自扩展 id，而 id 校验规则强制小写
 * （{@code [a-z][a-z0-9-_]{0,63}}），所以官方日志器只能输出 {@code [geyser-netease]}。
 * 这里直接用 JUL 日志器并在消息前加固定标签，输出为 {@code [Geyser-NetEase] ...}，
 * 既保持大写可读，也不会叠出第二层前缀。</p>
 */
public final class NeteaseLog {
    private static final String TAG = "[Geyser-NetEase] ";
    /** 与 Geyser 在服务端使用的日志后端一致（JUL），无需额外依赖。 */
    private static final Logger LOGGER = Logger.getLogger("Geyser-NetEase");

    private NeteaseLog() {}

    public static void info(String message) {
        LOGGER.info(TAG + message);
    }

    public static void warn(String message) {
        LOGGER.warning(TAG + message);
    }

    public static void error(String message) {
        LOGGER.severe(TAG + message);
    }

    public static void error(String message, Throwable throwable) {
        LOGGER.log(Level.SEVERE, TAG + message, throwable);
    }
}
