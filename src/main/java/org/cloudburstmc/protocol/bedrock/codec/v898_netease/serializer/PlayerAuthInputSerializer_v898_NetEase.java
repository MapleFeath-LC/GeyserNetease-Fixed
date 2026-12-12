package org.cloudburstmc.protocol.bedrock.codec.v898_netease.serializer;

import io.netty.buffer.ByteBuf;
import org.cloudburstmc.math.vector.Vector2f;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.protocol.bedrock.codec.BedrockCodecHelper;
import org.cloudburstmc.protocol.bedrock.codec.v766.serializer.PlayerAuthInputSerializer_v766;
import org.cloudburstmc.protocol.bedrock.data.ClientPlayMode;
import org.cloudburstmc.protocol.bedrock.data.InputMode;
import org.cloudburstmc.protocol.bedrock.data.PlayerAuthInputData;
import org.cloudburstmc.protocol.bedrock.packet.PlayerAuthInputPacket;
import org.cloudburstmc.protocol.common.util.VarInts;

/**
 * 网易 898 的 PlayerAuthInput 线格式（判据来自 Vector 客户端 Packets/PlayerAuthInput.h）：
 *   官方 v766 在 delta 之后直接读 analogMoveVector / cameraOrientation / rawMoveVector；
 *   网易在 delta 之后多了 bypassMoveVector(bool)，并在 rawMoveVector 之后多了 6 个字段
 *   （cameraDeparted / thirdPersonPerspective / playerRotationToCamera /
 *     readyPosDeltaDirty / isOnGround / resetPosition）。
 * 用官方解码器会把 bypassMoveVector 当成 analogMove 的第一个 float，后续字段全部错位；
 * 这里按网易布局读，跳过网易特有的尾字段（Geyser 不使用它们）。
 */
public final class PlayerAuthInputSerializer_v898_NetEase extends PlayerAuthInputSerializer_v766 {

    public static final PlayerAuthInputSerializer_v898_NetEase INSTANCE = new PlayerAuthInputSerializer_v898_NetEase();

    /** enum.values() 每次调用都会克隆整个数组；这个包每秒 20 次，必须缓存。 */
    private static final InputMode[] INPUT_MODES = InputMode.values();
    private static final ClientPlayMode[] CLIENT_PLAY_MODES = ClientPlayMode.values();

    private static InputMode inputMode(int ordinal) {
        return (ordinal >= 0 && ordinal < INPUT_MODES.length) ? INPUT_MODES[ordinal] : InputMode.UNDEFINED;
    }

    private static ClientPlayMode playMode(int ordinal) {
        return (ordinal >= 0 && ordinal < CLIENT_PLAY_MODES.length) ? CLIENT_PLAY_MODES[ordinal] : ClientPlayMode.NORMAL;
    }

    @Override
    public void deserialize(ByteBuf buffer, BedrockCodecHelper helper, PlayerAuthInputPacket packet) {
        // 前 8 个 float 与官方完全一致（rotation 3 + position 3 + motion 2）。
        // 先读齐三个分量再构造，避免为了补 z 分配两个 Vector3f。
        float rotX = buffer.readFloatLE();
        float rotY = buffer.readFloatLE();
        packet.setPosition(helper.readVector3f(buffer));
        packet.setMotion(Vector2f.from(buffer.readFloatLE(), buffer.readFloatLE()));
        packet.setRotation(Vector3f.from(rotX, rotY, buffer.readFloatLE()));

        helper.readLargeVarIntFlags(buffer, packet.getInputData(), PlayerAuthInputData.class);
        packet.setInputMode(inputMode(VarInts.readUnsignedInt(buffer)));
        packet.setPlayMode(playMode(VarInts.readUnsignedInt(buffer)));
        readInteractionModel(buffer, helper, packet);
        packet.setInteractRotation(helper.readVector2f(buffer));
        packet.setTick(VarInts.readUnsignedLong(buffer));
        packet.setDelta(helper.readVector3f(buffer));

        // 网易特有：bypassMoveVector（官方没有这一字节）。
        buffer.readBoolean();

        packet.setAnalogMoveVector(helper.readVector2f(buffer));
        packet.setCameraOrientation(helper.readVector3f(buffer));
        packet.setRawMoveVector(helper.readVector2f(buffer));

        // 网易特有尾字段：只读、不使用（与客户端布局对齐，保证后续包不被错位）。
        buffer.readBoolean();                 // cameraDeparted
        buffer.readFloatLE();                 // thirdPersonPerspective
        buffer.readFloatLE();                 // playerRotationToCamera
        buffer.readBoolean();                 // readyPosDeltaDirty
        buffer.readBoolean();                 // isOnGround
        buffer.readBoolean();                 // resetPosition
    }

    @Override
    public void serialize(ByteBuf buffer, BedrockCodecHelper helper, PlayerAuthInputPacket packet) {
        // 与客户端 Serializ 顺序一致：headRotation(x,y) → position → MoveVector(x,y) → headYaw(z)。
        Vector3f rotation = packet.getRotation();
        buffer.writeFloatLE(rotation.getX());
        buffer.writeFloatLE(rotation.getY());
        helper.writeVector3f(buffer, packet.getPosition());
        Vector2f motion = packet.getMotion();
        buffer.writeFloatLE(motion.getX());
        buffer.writeFloatLE(motion.getY());
        buffer.writeFloatLE(rotation.getZ());

        helper.writeLargeVarIntFlags(buffer, packet.getInputData(), PlayerAuthInputData.class);
        VarInts.writeUnsignedInt(buffer, packet.getInputMode().ordinal());
        VarInts.writeUnsignedInt(buffer, packet.getPlayMode().ordinal());
        writeInteractionModel(buffer, helper, packet);
        helper.writeVector2f(buffer, packet.getInteractRotation());
        VarInts.writeUnsignedLong(buffer, packet.getTick());
        helper.writeVector3f(buffer, packet.getDelta());

        buffer.writeBoolean(false);           // bypassMoveVector
        helper.writeVector2f(buffer, packet.getAnalogMoveVector());
        helper.writeVector3f(buffer, packet.getCameraOrientation());
        helper.writeVector2f(buffer, packet.getRawMoveVector());
        buffer.writeBoolean(false);           // cameraDeparted
        buffer.writeFloatLE(0f);              // thirdPersonPerspective
        buffer.writeFloatLE(0f);              // playerRotationToCamera
        buffer.writeBoolean(false);           // readyPosDeltaDirty
        buffer.writeBoolean(false);           // isOnGround
        buffer.writeBoolean(false);           // resetPosition
    }
}
