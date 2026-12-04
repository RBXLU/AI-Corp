package dev.aicorp;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.aicorp.ai.Actions;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

import java.util.function.BiConsumer;

public final class Net {
    public static BiConsumer<String, JsonObject> clientHandler = (c, d) -> {};

    public record Action(String json) implements CustomPacketPayload {
        public static final Type<Action> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(AiCorp.ID, "action"));
        public static final StreamCodec<ByteBuf, Action> CODEC = ByteBufCodecs.stringUtf8(1 << 20).map(Action::new, Action::json);
        public Type<Action> type() { return TYPE; }
    }

    public record Data(String channel, String json) implements CustomPacketPayload {
        public static final Type<Data> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(AiCorp.ID, "data"));
        public static final StreamCodec<ByteBuf, Data> CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, Data::channel, ByteBufCodecs.stringUtf8(1 << 21), Data::json, Data::new);
        public Type<Data> type() { return TYPE; }
    }

    static void register(RegisterPayloadHandlersEvent e) {
        var r = e.registrar("1");
        r.playToServer(Action.TYPE, Action.CODEC, (p, ctx) -> Actions.handle((ServerPlayer) ctx.player(), JsonParser.parseString(p.json()).getAsJsonObject()));
        r.playToClient(Data.TYPE, Data.CODEC, (p, ctx) -> clientHandler.accept(p.channel(), JsonParser.parseString(p.json()).getAsJsonObject()));
    }

    public static void send(ServerPlayer p, String channel, JsonObject data) {
        PacketDistributor.sendToPlayer(p, new Data(channel, data.toString()));
    }

    public static void action(String name, JsonObject args) {
        args.addProperty("a", name);
        PacketDistributor.sendToServer(new Action(args.toString()));
    }
}
