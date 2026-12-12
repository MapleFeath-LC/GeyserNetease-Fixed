package org.cloudburstmc.protocol.bedrock.codec.v898_netease;

import io.netty.buffer.ByteBuf;
import org.cloudburstmc.protocol.bedrock.codec.EntityDataTypeMap;
import org.cloudburstmc.protocol.bedrock.codec.netease.EnumValues;
import org.cloudburstmc.protocol.bedrock.codec.v898.BedrockCodecHelper_v898;
import org.cloudburstmc.protocol.bedrock.data.Ability;
import org.cloudburstmc.protocol.bedrock.data.PlayerAuthInputData;
import org.cloudburstmc.protocol.bedrock.data.inventory.ContainerSlotType;
import org.cloudburstmc.protocol.bedrock.data.inventory.itemstack.request.TextProcessingEventOrigin;
import org.cloudburstmc.protocol.bedrock.data.inventory.itemstack.request.action.ItemStackRequestActionType;
import org.cloudburstmc.protocol.common.util.TypeMap;
import org.cloudburstmc.protocol.common.util.VarInts;

import java.math.BigInteger;
import java.util.Set;

/**
 * 只覆写 {@link PlayerAuthInputData} 的网易额外标志位，其余沿用官方 v898 helper。
 *
 * 网易在 {@code RECEIVED_SERVER_DATA}（官方 44）之后多插了一个位（45=unknown），
 * 所以官方序号 >= 45 的标志在网易线上都后移一位：NetEase bit = official ordinal + 1。
 * 按 -1 读会把 camera_relative_movement_enabled(55) 当成 START_SPIN_ATTACK(56)，
 * Geyser 给玩家打上 DAMAGE_NEARBY_MOBS（三叉戟激流），疾跑/停疾跑就会触发激流。
 */
public class BedrockCodecHelper_v898_NetEase extends BedrockCodecHelper_v898 {
    private static final int PLAYER_AUTH_INPUT_DATA_NETEASE = PlayerAuthInputData.RECEIVED_SERVER_DATA.ordinal() + 1;

    public BedrockCodecHelper_v898_NetEase(EntityDataTypeMap entityData, TypeMap<Class<?>> gameRulesTypes,
                                           TypeMap<ItemStackRequestActionType> stackRequestActionTypes,
                                           TypeMap<ContainerSlotType> containerSlotTypes, TypeMap<Ability> abilities,
                                           TypeMap<TextProcessingEventOrigin> textProcessingEventOrigins) {
        super(entityData, gameRulesTypes, stackRequestActionTypes, containerSlotTypes, abilities, textProcessingEventOrigins);
    }

    @Override
    public <T extends Enum<?>> void readLargeVarIntFlags(ByteBuf buffer, Set<T> flags, Class<T> clazz) {
        boolean adaptNetEase = clazz == PlayerAuthInputData.class;
        T[] constants = EnumValues.of(clazz);
        // +1：网易在 45 处多插了一个位；maxBits 放宽一位以容纳 NetEase bit 64。
        BigInteger flagsInt = VarInts.readUnsignedBigVarInt(buffer,
                constants.length + (adaptNetEase ? 1 : 0));
        for (T flag : constants) {
            int ordinal = flag.ordinal();
            if (adaptNetEase && ordinal >= PLAYER_AUTH_INPUT_DATA_NETEASE) {
                ordinal += 1;
            }
            if (flagsInt.testBit(ordinal)) {
                flags.add(flag);
            }
        }
    }

    @Override
    public <T extends Enum<?>> void writeLargeVarIntFlags(ByteBuf buffer, Set<T> flags, Class<T> clazz) {
        boolean adaptNetEase = clazz == PlayerAuthInputData.class;
        BigInteger flagsInt = BigInteger.ZERO;
        for (T flag : flags) {
            int ordinal = flag.ordinal();
            if (adaptNetEase && ordinal >= PLAYER_AUTH_INPUT_DATA_NETEASE) {
                ordinal += 1;
            }
            flagsInt = flagsInt.setBit(ordinal);
        }
        VarInts.writeUnsignedBigVarInt(buffer, flagsInt);
    }
}
