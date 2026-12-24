package net.presetspawns;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.util.UUID;

public final class ModCommands {
    private ModCommands() {}

    private static final SuggestionProvider<CommandSourceStack> SPAWN_NAMES = (ctx, b) ->
            SharedSuggestionProvider.suggest(SpawnData.get(ctx.getSource().getServer()).spawnNames(), b);

    private static final SuggestionProvider<CommandSourceStack> INVITERS = (ctx, b) -> {
        ServerPlayer p = ctx.getSource().getPlayer();
        return p == null ? b.buildFuture() : SharedSuggestionProvider.suggest(PartnerManager.pendingInviterNames(p), b);
    };

    public static void register(RegisterCommandsEvent e) {
        CommandDispatcher<CommandSourceStack> d = e.getDispatcher();

        d.register(Commands.literal("spawnpoints").requires(s -> s.hasPermission(2))
                .then(Commands.literal("add").then(Commands.argument("name", StringArgumentType.word()).executes(ModCommands::add)))
                .then(Commands.literal("remove").then(Commands.argument("name", StringArgumentType.word()).suggests(SPAWN_NAMES).executes(ModCommands::remove)))
                .then(Commands.literal("list").executes(ModCommands::list))
                .then(Commands.literal("tp").then(Commands.argument("name", StringArgumentType.word()).suggests(SPAWN_NAMES).executes(ModCommands::tp)))
                .then(Commands.literal("free").then(Commands.argument("name", StringArgumentType.word()).suggests(SPAWN_NAMES).executes(ModCommands::free)))
                .then(Commands.literal("assign").then(Commands.argument("player", EntityArgument.player())
                        .then(Commands.argument("name", StringArgumentType.word()).suggests(SPAWN_NAMES).executes(ModCommands::assign))))
                .then(Commands.literal("unassign").then(Commands.argument("player", EntityArgument.player()).executes(ModCommands::unassign))));

        d.register(Commands.literal("partner")
                .then(Commands.literal("invite").then(Commands.argument("player", EntityArgument.player()).executes(ModCommands::invite)))
                .then(Commands.literal("accept").executes(c -> respond(c, false, true))
                        .then(Commands.argument("player", StringArgumentType.word()).suggests(INVITERS).executes(c -> respond(c, true, true))))
                .then(Commands.literal("decline").executes(c -> respond(c, false, false))
                        .then(Commands.argument("player", StringArgumentType.word()).suggests(INVITERS).executes(c -> respond(c, true, false))))
                .then(Commands.literal("menu").executes(ModCommands::menu))
                .then(Commands.literal("members").executes(ModCommands::members)));
    }

    // ---------------- /spawnpoints ----------------

    private static int add(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        String name = StringArgumentType.getString(c, "name");
        SpawnData.SpawnPoint s = new SpawnData.SpawnPoint(name, p.level().dimension(), p.getX(), p.getY(), p.getZ(), p.getYRot(), p.getXRot());
        if (!SpawnData.get(p.server).addSpawn(s)) return fail(c, "A spawn called '" + name + "' already exists.");
        ok(c, "Added spawn " + SpawnManager.describe(s));
        return 1;
    }

    private static int remove(CommandContext<CommandSourceStack> c) {
        SpawnData d = SpawnData.get(c.getSource().getServer());
        SpawnData.SpawnPoint s = d.removeSpawn(StringArgumentType.getString(c, "name"));
        if (s == null) return fail(c, "No spawn with that name.");
        for (UUID u : s.occupants) {
            ServerPlayer o = c.getSource().getServer().getPlayerList().getPlayer(u);
            if (o != null) SpawnManager.clearRespawnIfAt(o, s);
        }
        ok(c, "Removed spawn '" + s.name + "'" + (s.occupants.isEmpty() ? "." : "; " + s.occupants.size() + " player(s) no longer have a preset spawn."));
        return 1;
    }

    private static int list(CommandContext<CommandSourceStack> c) {
        SpawnData d = SpawnData.get(c.getSource().getServer());
        if (d.spawns().isEmpty()) return fail(c, "No spawns yet. Stand somewhere and run /spawnpoints add <name>.");
        long free = d.spawns().stream().filter(SpawnData.SpawnPoint::isFree).count();
        ok(c, d.spawns().size() + " spawns, " + free + " free:");
        for (SpawnData.SpawnPoint s : d.spawns()) {
            String who = s.isFree() ? "free" : String.join(", ", SpawnManager.occupantNames(d, s));
            c.getSource().sendSuccess(() -> Component.literal(" - " + SpawnManager.describe(s) + "  ")
                    .append(Component.literal(who).withStyle(s.isFree() ? ChatFormatting.GREEN : ChatFormatting.GRAY)), false);
        }
        return d.spawns().size();
    }

    private static int tp(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        SpawnData.SpawnPoint s = SpawnData.get(p.server).byName(StringArgumentType.getString(c, "name"));
        if (s == null) return fail(c, "No spawn with that name.");
        ServerLevel level = p.server.getLevel(s.dim);
        if (level == null) return fail(c, "That spawn's dimension doesn't exist.");
        p.teleportTo(level, s.x, s.y, s.z, s.yaw, s.pitch);
        return 1;
    }

    private static int free(CommandContext<CommandSourceStack> c) {
        SpawnData d = SpawnData.get(c.getSource().getServer());
        SpawnData.SpawnPoint s = d.byName(StringArgumentType.getString(c, "name"));
        if (s == null) return fail(c, "No spawn with that name.");
        for (UUID u : s.occupants) {
            ServerPlayer o = c.getSource().getServer().getPlayerList().getPlayer(u);
            if (o != null) SpawnManager.clearRespawnIfAt(o, s);
        }
        d.clearOccupants(s);
        ok(c, "Spawn '" + s.name + "' is free again.");
        return 1;
    }

    private static int assign(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer target = EntityArgument.getPlayer(c, "player");
        SpawnData d = SpawnData.get(target.server);
        SpawnData.SpawnPoint s = d.byName(StringArgumentType.getString(c, "name"));
        if (s == null) return fail(c, "No spawn with that name.");
        SpawnData.SpawnPoint old = d.spawnOf(target.getUUID());
        d.setSpawnOf(target.getUUID(), s); // admins may go over maxGroupSize
        if (!SpawnManager.sendTo(target, s)) {
            d.setSpawnOf(target.getUUID(), old);
            return fail(c, "That spawn's dimension doesn't exist.");
        }
        ok(c, target.getGameProfile().getName() + " now uses spawn '" + s.name + "' (" + s.occupants.size() + " player(s) there).");
        target.sendSystemMessage(Component.literal("An admin moved you to spawn '" + s.name + "'. You'll respawn here.").withStyle(ChatFormatting.YELLOW));
        return 1;
    }

    private static int unassign(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer target = EntityArgument.getPlayer(c, "player");
        SpawnData d = SpawnData.get(target.server);
        SpawnData.SpawnPoint s = d.spawnOf(target.getUUID());
        if (s == null) return fail(c, target.getGameProfile().getName() + " has no preset spawn.");
        d.setSpawnOf(target.getUUID(), null);
        SpawnManager.clearRespawnIfAt(target, s);
        ok(c, target.getGameProfile().getName() + " removed from spawn '" + s.name + "'" + (s.isFree() ? "; it's free again." : "."));
        return 1;
    }

    // ---------------- /partner ----------------

    private static int invite(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer from = c.getSource().getPlayerOrException();
        ServerPlayer target = EntityArgument.getPlayer(c, "player");
        String err = PartnerManager.invite(from, target);
        return err == null ? 1 : fail(c, err);
    }

    private static int respond(CommandContext<CommandSourceStack> c, boolean named, boolean accept) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        UUID from = null;
        if (named) {
            ServerPlayer f = p.server.getPlayerList().getPlayerByName(StringArgumentType.getString(c, "player"));
            if (f == null) return fail(c, "That player isn't online.");
            from = f.getUUID();
        }
        String err = PartnerManager.respond(p, from, accept);
        return err == null ? 1 : fail(c, err);
    }

    private static int menu(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        if (Config.PARTNER_MODE.get() != Config.PartnerMode.GUI)
            return fail(c, "The partner menu is turned off on this server. Use /partner invite <player>.");
        if (!PartnerManager.openMenu(p))
            return fail(c, "You need the Preset Spawns mod on your client for the menu. Use /partner invite <player>.");
        return 1;
    }

    private static int members(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        SpawnData d = SpawnData.get(p.server);
        SpawnData.SpawnPoint s = d.spawnOf(p.getUUID());
        if (s == null) return fail(c, "You don't have a preset spawn.");
        String msg = "Spawn '" + s.name + "': " + String.join(", ", SpawnManager.occupantNames(d, s))
                + " (" + s.occupants.size() + "/" + Config.MAX_GROUP_SIZE.get() + ")";
        c.getSource().sendSuccess(() -> Component.literal(msg), false);
        return 1;
    }

    // ---------------- helpers ----------------

    private static void ok(CommandContext<CommandSourceStack> c, String msg) {
        c.getSource().sendSuccess(() -> Component.literal(msg), true);
    }

    private static int fail(CommandContext<CommandSourceStack> c, String msg) {
        c.getSource().sendFailure(Component.literal(msg));
        return 0;
    }
}
