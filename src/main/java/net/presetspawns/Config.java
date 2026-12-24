package net.presetspawns;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Per-world server config: saves/<world>/serverconfig/presetspawns-server.toml */
public final class Config {
    public enum PartnerMode { COMMAND, GUI }

    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.IntValue MAX_GROUP_SIZE;
    public static final ModConfigSpec.IntValue NEW_PLAYER_WINDOW_MINUTES;
    public static final ModConfigSpec.IntValue INVITE_TIMEOUT_SECONDS;
    public static final ModConfigSpec.EnumValue<PartnerMode> PARTNER_MODE;
    public static final ModConfigSpec.BooleanValue RANDOM_SPAWN;
    public static final ModConfigSpec.BooleanValue BED_FALLBACK;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        MAX_GROUP_SIZE = b
                .comment("Most players that can share one preset spawn. 1 turns partnering off.")
                .defineInRange("maxGroupSize", 2, 1, 64);
        NEW_PLAYER_WINDOW_MINUTES = b
                .comment("A new player can move to someone else's spawn (by partnering) during this many minutes of play time.",
                        "0 = no time limit (still only once, and only while they are alone on their spawn).")
                .defineInRange("newPlayerWindowMinutes", 30, 0, 1_000_000);
        INVITE_TIMEOUT_SECONDS = b
                .comment("How long a partner invite stays open.")
                .defineInRange("inviteTimeoutSeconds", 120, 10, 86_400);
        PARTNER_MODE = b
                .comment("COMMAND: new players are told about /partner invite in chat.",
                        "GUI: new players get a partner-picker screen and invites pop up as a yes/no screen.",
                        "GUI needs this mod on the player's client too; players without it get the chat version.")
                .defineEnum("partnerMode", PartnerMode.COMMAND);
        RANDOM_SPAWN = b
                .comment("true: pick a random free spawn. false: the first free one in the order they were added.")
                .define("randomSpawn", false);
        BED_FALLBACK = b
                .comment("If a player's bed/anchor is missing or blocked, respawn them at their preset spawn instead of world spawn.")
                .define("bedFallback", true);
        SPEC = b.build();
    }

    private Config() {}
}
