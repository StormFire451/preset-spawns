package net.presetspawns;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;

import javax.annotation.Nullable;
import java.util.*;

/** Saved in saves/<world>/data/presetspawns.dat */
public final class SpawnData extends SavedData {
    public static final class SpawnPoint {
        public final String name;
        public final ResourceKey<Level> dim;
        public final double x, y, z;
        public final float yaw, pitch;
        public final LinkedHashSet<UUID> occupants = new LinkedHashSet<>();

        public SpawnPoint(String name, ResourceKey<Level> dim, double x, double y, double z, float yaw, float pitch) {
            this.name = name;
            this.dim = dim;
            this.x = x;
            this.y = y;
            this.z = z;
            this.yaw = yaw;
            this.pitch = pitch;
        }

        public BlockPos blockPos() {
            return BlockPos.containing(x, y, z);
        }

        public boolean isFree() {
            return occupants.isEmpty();
        }
    }

    private final LinkedHashMap<String, SpawnPoint> spawns = new LinkedHashMap<>();
    /** Players who joined for the first time after the mod was installed. Only they may move by partnering. */
    private final Set<UUID> newPlayers = new HashSet<>();
    /** Last known names, for showing offline occupants. */
    private final Map<UUID, String> names = new HashMap<>();

    public static SpawnData get(MinecraftServer server) {
        return server.overworld().getDataStorage()
                .computeIfAbsent(new SavedData.Factory<>(SpawnData::new, SpawnData::load), PresetSpawns.MODID);
    }

    // ---- queries ----

    public Collection<SpawnPoint> spawns() {
        return Collections.unmodifiableCollection(spawns.values());
    }

    public List<String> spawnNames() {
        List<String> out = new ArrayList<>();
        for (SpawnPoint s : spawns.values()) out.add(s.name);
        return out;
    }

    @Nullable
    public SpawnPoint byName(String name) {
        return spawns.get(name.toLowerCase(Locale.ROOT));
    }

    @Nullable
    public SpawnPoint spawnOf(UUID player) {
        for (SpawnPoint s : spawns.values()) if (s.occupants.contains(player)) return s;
        return null;
    }

    public boolean isNewPlayer(UUID player) {
        return newPlayers.contains(player);
    }

    public String nameOf(UUID player) {
        return names.getOrDefault(player, player.toString().substring(0, 8));
    }

    // ---- changes ----

    public boolean addSpawn(SpawnPoint s) {
        String key = s.name.toLowerCase(Locale.ROOT);
        if (spawns.containsKey(key)) return false;
        spawns.put(key, s);
        setDirty();
        return true;
    }

    @Nullable
    public SpawnPoint removeSpawn(String name) {
        SpawnPoint s = spawns.remove(name.toLowerCase(Locale.ROOT));
        if (s != null) setDirty();
        return s;
    }

    /** Takes the player off whatever spawn they are on and puts them on {@code dest} (null = none). */
    public void setSpawnOf(UUID player, @Nullable SpawnPoint dest) {
        for (SpawnPoint s : spawns.values()) s.occupants.remove(player);
        if (dest != null) dest.occupants.add(player);
        setDirty();
    }

    public void clearOccupants(SpawnPoint s) {
        s.occupants.clear();
        setDirty();
    }

    public void markNewPlayer(UUID player) {
        if (newPlayers.add(player)) setDirty();
    }

    /** Used up their one move. */
    public void unmarkNewPlayer(UUID player) {
        if (newPlayers.remove(player)) setDirty();
    }

    public void rememberName(UUID player, String name) {
        if (!name.equals(names.put(player, name))) setDirty();
    }

    // ---- NBT ----

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (SpawnPoint s : spawns.values()) {
            CompoundTag t = new CompoundTag();
            t.putString("name", s.name);
            t.putString("dim", s.dim.location().toString());
            t.putDouble("x", s.x);
            t.putDouble("y", s.y);
            t.putDouble("z", s.z);
            t.putFloat("yaw", s.yaw);
            t.putFloat("pitch", s.pitch);
            ListTag occ = new ListTag();
            for (UUID u : s.occupants) occ.add(NbtUtils.createUUID(u));
            t.put("occupants", occ);
            list.add(t);
        }
        tag.put("spawns", list);

        ListTag np = new ListTag();
        for (UUID u : newPlayers) np.add(NbtUtils.createUUID(u));
        tag.put("newPlayers", np);

        CompoundTag nm = new CompoundTag();
        names.forEach((u, n) -> nm.putString(u.toString(), n));
        tag.put("names", nm);
        return tag;
    }

    public static SpawnData load(CompoundTag tag, HolderLookup.Provider registries) {
        SpawnData d = new SpawnData();
        for (Tag raw : tag.getList("spawns", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) raw;
            SpawnPoint s = new SpawnPoint(
                    t.getString("name"),
                    ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(t.getString("dim"))),
                    t.getDouble("x"), t.getDouble("y"), t.getDouble("z"),
                    t.getFloat("yaw"), t.getFloat("pitch"));
            for (Tag u : t.getList("occupants", Tag.TAG_INT_ARRAY)) s.occupants.add(NbtUtils.loadUUID(u));
            d.spawns.put(s.name.toLowerCase(Locale.ROOT), s);
        }
        for (Tag u : tag.getList("newPlayers", Tag.TAG_INT_ARRAY)) d.newPlayers.add(NbtUtils.loadUUID(u));
        CompoundTag nm = tag.getCompound("names");
        for (String k : nm.getAllKeys()) {
            try {
                d.names.put(UUID.fromString(k), nm.getString(k));
            } catch (IllegalArgumentException ignored) {
            }
        }
        return d;
    }
}
