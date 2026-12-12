package org.cloudburstmc.protocol.bedrock.codec.v898_netease.serializer;

import io.netty.buffer.ByteBuf;
import org.cloudburstmc.protocol.bedrock.codec.BedrockCodecHelper;
import org.cloudburstmc.protocol.bedrock.codec.v898.serializer.AnimateSerializer_v898;
import org.cloudburstmc.protocol.bedrock.packet.AnimatePacket;
import org.cloudburstmc.protocol.common.util.VarInts;

/**
 * 网易 898 的 Animate：官方 v898 布局（action + runtimeId + data + optional swingSource）
 * 之后还多一个固定结构：
 *   optional = 1（存在）
 *   swingSource = "mine"
 *   额外尾字节 = 0x01
 *
 * <p>实测网易客户端（1.21.130）收发都是这个 14 字节布局：
 * {@code 2C 01 03 00 00 00 00 01 04 'mine' 01}。
 * 官方 8 字节版（optional=0、无尾部）会让客户端解析越界，表现为攻击时弹“出错了”回主界面。</p>
 *
 * <p>服务端 -> 客户端统一写 "mine" + 0x01（挥手/攻击广播）；客户端 -> 服务端则宽容读取：
 * optional 标记、字符串、尾字节都是“有则读、无则跳过”，因此也能兼容官方 8 字节包。</p>
 */
public class AnimateSerializer_v898_NetEase extends AnimateSerializer_v898 {
    public static final AnimateSerializer_v898_NetEase INSTANCE = new AnimateSerializer_v898_NetEase();

    @Override
    public void serialize(ByteBuf buffer, BedrockCodecHelper helper, AnimatePacket packet) {
        buffer.writeByte(types.get(packet.getAction()));
        VarInts.writeUnsignedLong(buffer, packet.getRuntimeEntityId());
        buffer.writeFloatLE(0.0f);

        // 网易客户端固定要求的三段尾部（少任何一段都会解析失败）。
        buffer.writeByte(1);                 // optional swingSource 存在
        helper.writeString(buffer, "mine");  // 实测客户端自己的挥手来源
        buffer.writeByte(1);                 // 额外尾字节
    }

    @Override
    public void deserialize(ByteBuf buffer, BedrockCodecHelper helper, AnimatePacket packet) {
        Object action = types.get(buffer.readUnsignedByte());
        if (action != null) {
            packet.setAction((AnimatePacket.Action) action);
        }
        packet.setRuntimeEntityId(VarInts.readUnsignedLong(buffer));

        if (buffer.isReadable()) {
            buffer.readFloatLE();   // data
        }
        if (buffer.isReadable()) {
            int hasSource = buffer.readUnsignedByte();
            if (hasSource != 0 && buffer.isReadable()) {
                String name = helper.readString(buffer);
                AnimatePacket.SwingSource source = AnimatePacket.SwingSource.from(name);
                if (source != null) {
                    packet.setSwingSource(source);
                }
            }
        }
        if (buffer.isReadable()) {
            buffer.readByte();      // 网易额外尾字节
        }
    }
}
