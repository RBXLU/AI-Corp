package dev.aicorp.item;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

public record BladeStats(float tflops, int vram, int ram, int power) {
    public static final Codec<BladeStats> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.FLOAT.fieldOf("tflops").forGetter(BladeStats::tflops),
            Codec.INT.fieldOf("vram").forGetter(BladeStats::vram),
            Codec.INT.fieldOf("ram").forGetter(BladeStats::ram),
            Codec.INT.fieldOf("power").forGetter(BladeStats::power)).apply(i, BladeStats::new));
    public static final StreamCodec<ByteBuf, BladeStats> STREAM = StreamCodec.composite(
            ByteBufCodecs.FLOAT, BladeStats::tflops, ByteBufCodecs.VAR_INT, BladeStats::vram,
            ByteBufCodecs.VAR_INT, BladeStats::ram, ByteBufCodecs.VAR_INT, BladeStats::power, BladeStats::new);
}
