package net.presetspawns;

import com.mojang.logging.LogUtils;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import net.presetspawns.network.Network;
import org.slf4j.Logger;

@Mod(PresetSpawns.MODID)
public final class PresetSpawns {
    public static final String MODID = "presetspawns";
    public static final Logger LOGGER = LogUtils.getLogger();

    public PresetSpawns(IEventBus modBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.SERVER, Config.SPEC);
        modBus.addListener(Network::register);
        NeoForge.EVENT_BUS.addListener(ModCommands::register);
        NeoForge.EVENT_BUS.addListener(Events::onLogin);
        NeoForge.EVENT_BUS.addListener(Events::onLogout);
        NeoForge.EVENT_BUS.addListener(Events::onRespawnPosition);
    }
}
