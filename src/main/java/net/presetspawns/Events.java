package net.presetspawns;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.portal.DimensionTransition;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerRespawnPositionEvent;

public final class Events {
    private Events() {}

    public static void onLogin(PlayerEvent.PlayerLoggedInEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        SpawnData d = SpawnData.get(p.server);
        d.rememberName(p.getUUID(), p.getGameProfile().getName());
        // Players who were on the server before this mod are left alone (admins can /spawnpoints assign them).
        if (SpawnManager.isFirstJoin(p) && !d.isNewPlayer(p.getUUID()) && d.spawnOf(p.getUUID()) == null) {
            SpawnManager.handleNewPlayer(p);
        }
    }

    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent e) {
        PartnerManager.forget(e.getEntity().getUUID());
    }

    /** Bed/anchor missing → respawn at the preset spawn instead of world spawn. */
    public static void onRespawnPosition(PlayerRespawnPositionEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        if (!e.getOriginalDimensionTransition().missingRespawnBlock() || !Config.BED_FALLBACK.get()) return;
        SpawnData.SpawnPoint s = SpawnData.get(p.server).spawnOf(p.getUUID());
        if (s == null) return;
        ServerLevel level = p.server.getLevel(s.dim);
        if (level == null) return;

        e.setDimensionTransition(new DimensionTransition(level, new Vec3(s.x, s.y, s.z), Vec3.ZERO, s.yaw, s.pitch, false,
                DimensionTransition.DO_NOTHING));
        // Point the respawn back at the preset spawn and let the new player entity copy it.
        SpawnManager.setRespawn(p, s);
        e.setCopyOriginalSpawnPosition(true);
        p.sendSystemMessage(Component.literal("Your bed was missing or blocked, so you're back at your spawn point.")
                .withStyle(ChatFormatting.GRAY));
    }
}
