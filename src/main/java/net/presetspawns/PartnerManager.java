package net.presetspawns;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.presetspawns.network.InviteReceivedPayload;
import net.presetspawns.network.OpenMenuPayload;

import javax.annotation.Nullable;
import java.util.*;

/**
 * Partnering = one player moving onto another player's preset spawn (sharing it, up to maxGroupSize).
 * Only a "new" player (see SpawnManager.canMove) can be the one who moves. If both players could move,
 * the one who accepts the invite moves to the inviter's spawn.
 */
public final class PartnerManager {
    private PartnerManager() {}

    /** target -> (inviter -> expiry millis), newest last. In memory only. */
    private static final Map<UUID, LinkedHashMap<UUID, Long>> PENDING = new HashMap<>();

    /** Who would move if {@code a} and {@code b} partnered. Exactly one of mover/error is set. */
    public record Plan(@Nullable ServerPlayer mover, @Nullable ServerPlayer host, @Nullable SpawnData.SpawnPoint dest, @Nullable String error) {
        static Plan fail(String e) {
            return new Plan(null, null, null, e);
        }
    }

    /** @param inviter sends the invite; @param target accepts it (and moves, if both could). */
    public static Plan plan(ServerPlayer inviter, ServerPlayer target) {
        SpawnData d = SpawnData.get(inviter.server);
        int max = Config.MAX_GROUP_SIZE.get();
        if (max < 2) return Plan.fail("Partnering is turned off on this server.");
        if (inviter.getUUID().equals(target.getUUID())) return Plan.fail("You can't partner with yourself.");
        SpawnData.SpawnPoint is = d.spawnOf(inviter.getUUID()), ts = d.spawnOf(target.getUUID());
        if (is != null && is == ts) return Plan.fail("You already share a spawn.");

        boolean inviterMovable = SpawnManager.canMove(inviter, d), targetMovable = SpawnManager.canMove(target, d);
        if (targetMovable && is != null && SpawnManager.hasRoom(is)) return new Plan(target, inviter, is, null);
        if (inviterMovable && ts != null && SpawnManager.hasRoom(ts)) return new Plan(inviter, target, ts, null);

        if (!inviterMovable && !targetMovable)
            return Plan.fail("Neither of you can move: only new players (in their first "
                    + Config.NEW_PLAYER_WINDOW_MINUTES.get() + " min of play, who haven't partnered yet) can join someone else's spawn.");
        if ((targetMovable && is == null) || (inviterMovable && ts == null))
            return Plan.fail("The player who would host doesn't have a preset spawn.");
        return Plan.fail("That spawn is full (max " + max + " players).");
    }

    // ---------------- first join ----------------

    public static void offerPartnering(ServerPlayer p) {
        if (Config.MAX_GROUP_SIZE.get() < 2) return;
        int left = SpawnManager.minutesLeft(p);
        String when = left < 0 ? "any time" : "in your first " + left + " minutes";
        if (Config.PARTNER_MODE.get() == Config.PartnerMode.GUI && p.connection.hasChannel(OpenMenuPayload.TYPE)) {
            openMenu(p);
            p.sendSystemMessage(Component.literal("You can join a friend's spawn " + when + ". ").withStyle(ChatFormatting.YELLOW)
                    .append(SpawnManager.clickRun("Open partner menu", "/partner menu", ChatFormatting.AQUA)));
        } else {
            p.sendSystemMessage(Component.literal("Want to team up? You can join another player's spawn " + when
                    + " with /partner invite <player>. ").withStyle(ChatFormatting.YELLOW)
                    .append(SpawnManager.clickSuggest("Invite someone", "/partner invite ", ChatFormatting.AQUA)));
        }
    }

    public static boolean openMenu(ServerPlayer p) {
        if (!p.connection.hasChannel(OpenMenuPayload.TYPE)) return false;
        List<OpenMenuPayload.Entry> entries = new ArrayList<>();
        SpawnData d = SpawnData.get(p.server);
        for (ServerPlayer other : p.server.getPlayerList().getPlayers()) {
            if (other == p) continue;
            Plan pl = plan(p, other);
            if (pl.error() != null) continue;
            entries.add(new OpenMenuPayload.Entry(other.getUUID(), other.getGameProfile().getName(),
                    pl.dest().occupants.size(), Config.MAX_GROUP_SIZE.get(), pl.mover() == p));
        }
        entries.sort(Comparator.comparing(OpenMenuPayload.Entry::name, String.CASE_INSENSITIVE_ORDER));
        PacketDistributor.sendToPlayer(p, new OpenMenuPayload(entries, SpawnManager.canMove(p, d) ? SpawnManager.minutesLeft(p) : 0));
        return true;
    }

    // ---------------- invites ----------------

    /** Returns an error message, or null on success. */
    @Nullable
    public static String invite(ServerPlayer from, ServerPlayer target) {
        Plan pl = plan(from, target);
        if (pl.error() != null) return pl.error();
        LinkedHashMap<UUID, Long> mine = PENDING.computeIfAbsent(target.getUUID(), k -> new LinkedHashMap<>());
        mine.remove(from.getUUID());
        mine.put(from.getUUID(), System.currentTimeMillis() + Config.INVITE_TIMEOUT_SECONDS.get() * 1000L);

        String fromName = from.getGameProfile().getName(), targetName = target.getGameProfile().getName();
        boolean targetMoves = pl.mover() == target;
        from.sendSystemMessage(Component.literal("Invite sent to " + targetName + ". If they accept, "
                + (targetMoves ? "they'll move to your spawn." : "you'll be moved to their spawn.")).withStyle(ChatFormatting.GREEN));

        target.sendSystemMessage(Component.literal(fromName + " wants to partner up! If you accept, "
                        + (targetMoves ? "you'll be moved to their spawn and respawn there." : "they'll move to your spawn.") + " ")
                .withStyle(ChatFormatting.GOLD)
                .append(SpawnManager.clickRun("Accept", "/partner accept " + fromName, ChatFormatting.GREEN))
                .append(" ")
                .append(SpawnManager.clickRun("Decline", "/partner decline " + fromName, ChatFormatting.RED)));
        if (Config.PARTNER_MODE.get() == Config.PartnerMode.GUI && target.connection.hasChannel(InviteReceivedPayload.TYPE)) {
            PacketDistributor.sendToPlayer(target, new InviteReceivedPayload(from.getUUID(), fromName, targetMoves));
        }
        return null;
    }

    /** @param fromId null = newest invite. Returns an error message, or null on success. */
    @Nullable
    public static String respond(ServerPlayer target, @Nullable UUID fromId, boolean accept) {
        LinkedHashMap<UUID, Long> mine = PENDING.get(target.getUUID());
        if (mine != null) mine.values().removeIf(exp -> exp < System.currentTimeMillis());
        if (mine == null || mine.isEmpty()) return "You have no open partner invites.";
        if (fromId == null) {
            for (UUID u : mine.keySet()) fromId = u; // newest
        } else if (!mine.containsKey(fromId)) {
            return "You don't have an open invite from that player.";
        }
        mine.remove(fromId);
        ServerPlayer from = target.server.getPlayerList().getPlayer(fromId);
        String fromName = from != null ? from.getGameProfile().getName() : SpawnData.get(target.server).nameOf(fromId);

        if (!accept) {
            target.sendSystemMessage(Component.literal("Declined " + fromName + "'s invite.").withStyle(ChatFormatting.GRAY));
            if (from != null) from.sendSystemMessage(Component.literal(target.getGameProfile().getName() + " declined your invite.").withStyle(ChatFormatting.GRAY));
            return null;
        }
        if (from == null) return fromName + " isn't online any more.";

        Plan pl = plan(from, target);
        if (pl.error() != null) return pl.error();
        join(pl.mover(), pl.dest());
        return null;
    }

    /** Moves {@code mover} onto {@code dest} and tells everyone on it. */
    public static void join(ServerPlayer mover, SpawnData.SpawnPoint dest) {
        SpawnData d = SpawnData.get(mover.server);
        d.setSpawnOf(mover.getUUID(), dest);
        d.unmarkNewPlayer(mover.getUUID());
        SpawnManager.sendTo(mover, dest);
        PENDING.remove(mover.getUUID());

        List<String> group = SpawnManager.occupantNames(d, dest);
        mover.sendSystemMessage(Component.literal("You're now partnered with " + others(group, mover.getGameProfile().getName())
                + "! This is your shared spawn.").withStyle(ChatFormatting.GREEN));
        for (UUID u : dest.occupants) {
            ServerPlayer o = mover.server.getPlayerList().getPlayer(u);
            if (o != null && o != mover)
                o.sendSystemMessage(Component.literal(mover.getGameProfile().getName() + " has joined your spawn.").withStyle(ChatFormatting.GREEN));
        }
        PresetSpawns.LOGGER.info("{} joined spawn '{}' ({})", mover.getGameProfile().getName(), dest.name, String.join(", ", group));
    }

    private static String others(List<String> group, String self) {
        List<String> o = new ArrayList<>(group);
        o.remove(self);
        return o.isEmpty() ? "nobody" : String.join(", ", o);
    }

    public static void forget(UUID player) {
        PENDING.remove(player);
        for (LinkedHashMap<UUID, Long> m : PENDING.values()) m.remove(player);
    }

    public static List<String> pendingInviterNames(ServerPlayer target) {
        List<String> out = new ArrayList<>();
        LinkedHashMap<UUID, Long> mine = PENDING.get(target.getUUID());
        if (mine == null) return out;
        long now = System.currentTimeMillis();
        mine.forEach((u, exp) -> {
            if (exp >= now) {
                ServerPlayer p = target.server.getPlayerList().getPlayer(u);
                if (p != null) out.add(p.getGameProfile().getName());
            }
        });
        return out;
    }
}
