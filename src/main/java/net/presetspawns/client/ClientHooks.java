package net.presetspawns.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;
import net.presetspawns.network.InviteReceivedPayload;
import net.presetspawns.network.OpenMenuPayload;
import net.presetspawns.network.RespondPayload;

/** Only ever called on the client (from client-bound payload handlers). */
public final class ClientHooks {
    private ClientHooks() {}

    public static void openMenu(OpenMenuPayload p) {
        Minecraft.getInstance().setScreen(new PartnerScreen(p));
    }

    public static void inviteReceived(InviteReceivedPayload p) {
        Minecraft mc = Minecraft.getInstance();
        // Don't yank the player out of a chest/inventory; the chat message with [Accept]/[Decline] is still there.
        if (mc.screen != null && !(mc.screen instanceof PartnerScreen)) return;
        Component msg = Component.literal(p.youMove()
                ? "Accept and you'll be moved to " + p.fromName() + "'s spawn, and respawn there from now on."
                : "Accept and " + p.fromName() + " will move to your spawn.");
        mc.setScreen(new ConfirmScreen(accepted -> {
            PacketDistributor.sendToServer(new RespondPayload(p.from(), accepted));
            mc.setScreen(null);
        }, Component.literal(p.fromName() + " wants to partner up!"), msg,
                Component.literal("Accept"), Component.literal("Decline")));
    }
}
