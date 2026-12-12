package org.cloudburstmc.protocol.bedrock.codec.netease;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 枚举常量缓存。
 *
 * <p>{@link Class#getEnumConstants()} 每次调用都会**克隆**整个数组，
 * 而 PlayerAuthInput 里的标志位解析每个 tick 都要跑一次，克隆几十个元素的数组纯属浪费。
 * 这里按类缓存一份，读路径只做一次 map 查找。</p>
 */
public final class EnumValues {
    private static final Enum<?>[] EMPTY = new Enum<?>[0];
    private static final Map<Class<?>, Enum<?>[]> CACHE = new ConcurrentHashMap<>();

    private EnumValues() {}

    @SuppressWarnings("unchecked")
    public static <T extends Enum<?>> T[] of(Class<T> type) {
        Enum<?>[] cached = CACHE.get(type);
        if (cached == null) {
            Enum<?>[] constants = type.getEnumConstants();
            cached = constants != null ? constants : EMPTY;
            CACHE.put(type, cached);
        }
        return (T[]) cached;
    }
}
