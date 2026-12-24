package net.presetspawns.network;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import net.presetspawns.Config;
import net.presetspawns.PartnerManager;
import net.presetspawns.client.ClientHooks;

public final class Network {
    private Network() {}

    public static void register(RegisterPayloadHandlersEvent e) {
        // optional(): players without the mod on their client can still join; they just get the chat version.
        PayloadRegistrar r = e.registrar("1").optional();
        r.playToClient(OpenMenuPayload.TYPE, OpenMenuPayload.CODEC, (p, ctx) -> ctx.enqueueWork(() -> ClientHooks.openMenu(p)));
        r.playToClient(InviteReceivedPayload.TYPE, InviteReceivedPayload.CODEC, (p, ctx) -> ctx.enqueueWork(() -> ClientHooks.inviteReceived(p)));
        r.playToServer(SendInvitePayload.TYPE, SendInvitePayload.CODEC, Network::onSendInvite);
        r.playToServer(RespondPayload.TYPE, RespondPayload.CODEC, Network::onRespond);
    }

    private static void onSendInvite(SendInvitePayload p, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer from) || Config.PARTNER_MODE.get() != Config.PartnerMode.GUI) return;
            ServerPlayer target = from.server.getPlayerList().getPlayer(p.target());
            String err = target == null ? "That player isn't online any more." : PartnerManager.invite(from, target);
            if (err != null) from.sendSystemMessage(Component.literal(err).withStyle(ChatFormatting.RED));
        });
    }

    private static void onRespond(RespondPayload p, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer target)) return;
            String err = PartnerManager.respond(target, p.from(), p.accept());
            if (err != null) target.sendSystemMessage(Component.literal(err).withStyle(ChatFormatting.RED));
        });
    }
}
