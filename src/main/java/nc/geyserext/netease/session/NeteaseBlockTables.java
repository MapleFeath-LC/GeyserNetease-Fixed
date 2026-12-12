/*
 * Copyright (c) 2026 EiluDick/ZDarkZ
 * Released under the MIT License.
 */

package nc.geyserext.netease.session;

import nc.geyserext.netease.NeteaseExtension;
import nc.geyserext.netease.util.BlockHashUtils;
import org.cloudburstmc.protocol.bedrock.data.definitions.BlockDefinition;
import org.geysermc.geyser.registry.BlockRegistries;
import org.geysermc.geyser.registry.type.BlockMappings;
import org.geysermc.geyser.registry.type.GeyserBedrockBlock;

import java.util.concurrent.ConcurrentHashMap;

/**
 * 按协议版本缓存网易方块哈希表。
 *
 * <p>方块状态的哈希只取决于方块本身，与玩家无关。此前每个会话都要复制整套
 * {@link BlockMappings} 并为每个方块计算一次 FNV-1a（数千次 NBT 序列化），
 * 进服人数越多重复开销越大。现在同一版本只在首次进服时构建一次，后续会话共用。</p>
 *
 * <p>缓存用 Geyser 的原始 {@link BlockMappings} 实例做身份校验：执行
 * {@code /geyser reload} 后注册表实例会被替换，旧缓存自动失效并重建。</p>
 */
public final class NeteaseBlockTables {

    /** 单个版本的哈希表；构建完成后只读，可跨会话共享。 */
    public static final class Tables {
        /** 构建时的原始映射，仅用于判断缓存是否过期。 */
        private final BlockMappings source;
        /** 已把方块运行时 ID 换成哈希的映射（补丁失败时为原始映射）。 */
        public final BlockMappings mappings;
        /** 下标 = 原运行时 ID，值 = 哈希网络 ID。 */
        public final int[] rtToHash;
        /** 下标 = 原运行时 ID，是否有可用的哈希。 */
        public final boolean[] hashValid;
        /** 下标 = 原运行时 ID，值为发送 UpdateBlock 时使用的哈希定义。 */
        public final BlockDefinition[] hashedDefinitions;
        /** 哈希补丁是否成功；false 时不能启用哈希层。 */
        public final boolean patched;

        private Tables(BlockMappings source, BlockMappings mappings, int[] rtToHash, boolean[] hashValid,
                       BlockDefinition[] hashedDefinitions, boolean patched) {
            this.source = source;
            this.mappings = mappings;
            this.rtToHash = rtToHash;
            this.hashValid = hashValid;
            this.hashedDefinitions = hashedDefinitions;
            this.patched = patched;
        }
    }

    private static final ConcurrentHashMap<Integer, Tables> CACHE = new ConcurrentHashMap<>();
    private static final java.util.concurrent.atomic.AtomicBoolean PRELOADED =
        new java.util.concurrent.atomic.AtomicBoolean();

    private NeteaseBlockTables() {}

    /**
     * 后台线程预热所有已注册网易版本的哈希表。
     *
     * <p>首次进服原本要同步完成“克隆映射 + 每方块算哈希”，会让第一个玩家多等一段时间；
     * 改为监听器启动后异步构建，玩家进服时直接命中缓存。</p>
     */
    public static void preloadAsync() {
        if (!PRELOADED.compareAndSet(false, true)) return;
        Thread worker = new Thread(new Runnable() {
            @Override
            public void run() {
                long start = System.currentTimeMillis();
                int done = 0;
                for (int version : nc.geyserext.netease.util.protocol.NeteaseCodecRegistry.supportedVersions()) {
                    try {
                        forVersion(version);
                        done++;
                    } catch (Throwable e) {
                        NeteaseExtension.warn("block table preload failed for v" + version + ": " + e.getMessage());
                    }
                }
                NeteaseExtension.info("block tables preloaded for " + done
                    + " protocol version(s) in " + (System.currentTimeMillis() - start) + " ms");
            }
        }, "geyser-netease-preload");
        worker.setDaemon(true);
        worker.start();
    }

    /** 取（必要时构建）某协议版本的哈希表。首次构建后复用，无重复计算。 */
    public static Tables forVersion(int protocolVersion) {
        BlockMappings shared = BlockRegistries.BLOCKS.forVersion(protocolVersion);
        Tables cached = CACHE.get(protocolVersion);
        if (cached != null && cached.source == shared) return cached;
        synchronized (NeteaseBlockTables.class) {
            cached = CACHE.get(protocolVersion);
            if (cached != null && cached.source == shared) return cached;
            Tables built = build(shared);
            CACHE.put(protocolVersion, built);
            return built;
        }
    }

    private static Tables build(BlockMappings shared) {
        BlockMappings mappings = shared;
        boolean patched = false;
        try {
            mappings = SpoofedUpstream.cloneBlockMappings(shared);
            patched = SpoofedUpstream.patchAll(mappings);
            // 补丁不完整时退回原始映射：半哈希的映射会让 Geyser 下发哈希 ID 却没开
            // blockNetworkIdsHashed，客户端方块会错乱。
            if (!patched) mappings = shared;
        } catch (Throwable e) {
            NeteaseExtension.error("BlockMappings patch failed, falling back to shared mappings: " + e.getMessage());
            mappings = shared;
            patched = false;
        }

        int maxId = -1;
        for (int i = 0; mappings.getDefinition(i) != null; i++) maxId = i;

        int size = maxId + 1;
        int[] rtToHash = new int[size];
        boolean[] hashValid = new boolean[size];
        BlockDefinition[] definitions = new BlockDefinition[size];
        for (int i = 0; i < size; i++) {
            GeyserBedrockBlock block = mappings.getDefinition(i);
            if (block == null || block.getState() == null) continue;
            int hash = BlockHashUtils.fnv1a32Nbt(block.getState());
            rtToHash[i] = hash;
            hashValid[i] = true;
            definitions[i] = new HashedBlockDefinition(hash);
        }
        return new Tables(shared, mappings, rtToHash, hashValid, definitions, patched);
    }

    /** 只携带哈希运行时 ID 的方块定义（UpdateBlock 专用，避免每包新建对象）。 */
    private static final class HashedBlockDefinition implements BlockDefinition {
        private final int runtimeId;

        private HashedBlockDefinition(int runtimeId) {
            this.runtimeId = runtimeId;
        }

        @Override
        public int getRuntimeId() {
            return runtimeId;
        }
    }
}
