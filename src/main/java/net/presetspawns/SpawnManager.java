package net.presetspawns;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

public final class SpawnManager {
    private SpawnManager() {}

    /** True on a player's very first login (no recorded disconnects and under a minute played). */
    public static boolean isFirstJoin(ServerPlayer p) {
        return p.getStats().getValue(Stats.CUSTOM.get(Stats.LEAVE_GAME)) == 0
                && p.getStats().getValue(Stats.CUSTOM.get(Stats.PLAY_TIME)) < 20 * 60;
    }

    public static int playTicks(ServerPlayer p) {
        return p.getStats().getValue(Stats.CUSTOM.get(Stats.PLAY_TIME));
    }

    /** Minutes left in the new-player window, or -1 if there is no limit. 0 = expired. */
    public static int minutesLeft(ServerPlayer p) {
        int window = Config.NEW_PLAYER_WINDOW_MINUTES.get();
        if (window == 0) return -1;
        return Math.max(0, (window * 1200 - playTicks(p) + 1199) / 1200);
    }

    /** Can this player move to someone else's spawn? New, inside the window, hasn't moved yet, alone on their spawn. */
    public static boolean canMove(ServerPlayer p, SpawnData d) {
        if (!d.isNewPlayer(p.getUUID())) return false;
        if (minutesLeft(p) == 0) return false;
        SpawnData.SpawnPoint s = d.spawnOf(p.getUUID());
        return s == null || s.occupants.size() <= 1;
    }

    public static boolean hasRoom(SpawnData.SpawnPoint s) {
        return s.occupants.size() < Config.MAX_GROUP_SIZE.get();
    }

    @Nullable
    public static SpawnData.SpawnPoint pickFree(SpawnData d) {
        List<SpawnData.SpawnPoint> free = new ArrayList<>();
        for (SpawnData.SpawnPoint s : d.spawns()) if (s.isFree()) free.add(s);
        if (free.isEmpty()) return null;
        return Config.RANDOM_SPAWN.get() ? free.get(ThreadLocalRandom.current().nextInt(free.size())) : free.get(0);
    }

    /** Teleports the player to the spawn and sets their respawn point there. Returns false if the dimension is missing. */
    public static boolean sendTo(ServerPlayer p, SpawnData.SpawnPoint s) {
        ServerLevel level = p.server.getLevel(s.dim);
        if (level == null) {
            PresetSpawns.LOGGER.warn("Spawn '{}' is in dimension {} which doesn't exist", s.name, s.dim.location());
            return false;
        }
        p.teleportTo(level, s.x, s.y, s.z, s.yaw, s.pitch);
        setRespawn(p, s);
        return true;
    }

    public static void setRespawn(ServerPlayer p, SpawnData.SpawnPoint s) {
        // forced = true: no bed/anchor block needed at the position.
        p.setRespawnPosition(s.dim, s.blockPos(), s.yaw, true, false);
    }

    /** Clears the player's respawn point if it is this preset spawn (so they don't keep respawning at a removed spawn). */
    public static void clearRespawnIfAt(ServerPlayer p, SpawnData.SpawnPoint s) {
        if (s.blockPos().equals(p.getRespawnPosition()) && s.dim.equals(p.getRespawnDimension())) {
            p.setRespawnPosition(s.dim, null, 0, false, false);
        }
    }

    /** First-login handling. */
    public static void handleNewPlayer(ServerPlayer p) {
        SpawnData d = SpawnData.get(p.server);
        d.markNewPlayer(p.getUUID());
        SpawnData.SpawnPoint s = pickFree(d);
        if (s == null) {
            PresetSpawns.LOGGER.warn("No free preset spawn for new player {}; left at world spawn", p.getGameProfile().getName());
            notifyAdmins(p.server, Component.literal("[Preset Spawns] No free spawn left for new player "
                    + p.getGameProfile().getName() + ". Add more with /spawnpoints add <name>.").withStyle(ChatFormatting.RED));
        } else {
            d.setSpawnOf(p.getUUID(), s);
            if (!sendTo(p, s)) d.setSpawnOf(p.getUUID(), null);
            else PresetSpawns.LOGGER.info("New player {} assigned to spawn '{}'", p.getGameProfile().getName(), s.name);
        }

        p.sendSystemMessage(Component.literal("Welcome! ").withStyle(ChatFormatting.GOLD)
                .append(Component.literal(d.spawnOf(p.getUUID()) != null
                        ? "This is your spawn point. You'll respawn here unless you sleep in a bed (and if that bed is gone, you come back here)."
                        : "All the spawn points are taken right now, so you're at the world spawn.")
                        .withStyle(ChatFormatting.YELLOW)));
        PartnerManager.offerPartnering(p);
    }

    public static void notifyAdmins(MinecraftServer server, Component msg) {
        for (ServerPlayer op : server.getPlayerList().getPlayers()) {
            if (op.hasPermissions(2)) op.sendSystemMessage(msg);
        }
    }

    public static MutableComponent clickRun(String label, String command, ChatFormatting color) {
        return Component.literal("[" + label + "]").withStyle(st -> st.withColor(color)
                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, command))
                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.literal(command))));
    }

    public static MutableComponent clickSuggest(String label, String command, ChatFormatting color) {
        return Component.literal("[" + label + "]").withStyle(st -> st.withColor(color)
                .withClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, command))
                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.literal(command))));
    }

    public static String describe(SpawnData.SpawnPoint s) {
        return String.format("%s @ %s %d %d %d", s.name, s.dim.location(), (int) Math.floor(s.x), (int) Math.floor(s.y), (int) Math.floor(s.z));
    }

    public static List<String> occupantNames(SpawnData d, SpawnData.SpawnPoint s) {
        List<String> out = new ArrayList<>();
        for (UUID u : s.occupants) out.add(d.nameOf(u));
        return out;
    }
}
