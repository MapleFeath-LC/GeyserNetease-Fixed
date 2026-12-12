/*
 * Copyright (c) 2026 EiluDick/ZDarkZ
 * Released under the MIT License.
 */

package nc.geyserext.netease;

import nc.geyserext.netease.config.*;
import nc.geyserext.netease.util.*;
import org.geysermc.event.subscribe.Subscribe;
import org.geysermc.geyser.api.event.lifecycle.GeyserPostInitializeEvent;
import org.geysermc.geyser.api.extension.*;

public class NeteaseExtension implements Extension {

    public static NeteaseConfig CONFIG;

    public static void info(String message) {
        NeteaseLog.info(message);
    }

    public static void warn(String message) {
        NeteaseLog.warn(message);
    }

    public static void error(String message) {
        NeteaseLog.error(message);
    }

    public static void error(String message, Throwable throwable) {
        NeteaseLog.error(message, throwable);
    }

    @Subscribe
    public void onPostInit(GeyserPostInitializeEvent event) {
        info("NetEase Extension starting...");

        CONFIG = NeteaseConfigLoader.load(this, NeteaseExtension.class);

        // 功能翻译器：时间同步、保活回包、旁观者重生、跨维度重生补发。
        try {
            org.geysermc.geyser.registry.Registries.JAVA_PACKET_TRANSLATORS.register(
                org.geysermc.mcprotocollib.protocol.packet.ingame.clientbound.level.ClientboundSetTimePacket.class,
                new SetTimeTranslator());
            info("Day/night translator installed (gameTime fallback).");
            org.geysermc.geyser.registry.Registries.JAVA_PACKET_TRANSLATORS.register(
                org.geysermc.mcprotocollib.protocol.packet.common.clientbound.ClientboundKeepAlivePacket.class,
                new nc.geyserext.netease.handler.KeepAliveTranslator());
            info("Player ping forwarding installed (real RTT for NetEase sessions).");
            nc.geyserext.netease.handler.SpectatorRespawnTranslator.install();
            info("Spectator death auto-respawn installed.");
            nc.geyserext.netease.handler.RespawnSyncTranslator.install();
            info("Cross-dimension respawn sync installed.");
        } catch (Throwable e) {
            error("Translator install failed", e);
        }

        try {
            ServerRestartUtil.restart(CONFIG.onlyNeteaseClients());
            info("NetEase Extension initialized — RakNet v8 clients supported.");
        } catch (Exception e) { error("Init failed", e); }
    }
}
