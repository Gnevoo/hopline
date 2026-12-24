package dev.hopline.forge;

import dev.hopline.Hopline;
import dev.hopline.client.HoplineClient;
import dev.hopline.commands.PingCommand;
import dev.hopline.mc.BrigadierCommand;
import dev.hopline.skins.SkinCommand;
import kotlin.Unit;
import net.minecraftforge.client.ClientCommandHandler;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.event.FMLServerStartingEvent;

import java.util.stream.Collectors;

/** Forge 1.12.2 entry point. Players without Hopline can join its worlds, and it can join any server. */
@Mod(
    modid = Hopline.MOD_ID,
    name = "Hopline",
    useMetadata = true,
    clientSideOnly = true,
    acceptedMinecraftVersions = "[1.12.2]",
    acceptableRemoteVersions = "*",
    dependencies = "required-after:mixinbooter"
)
public class HoplineForge {
    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        Hopline.setModList(() -> Loader.instance().getActiveModList().stream()
            .map(mod -> mod.getModId() + "@" + mod.getVersion())
            .collect(Collectors.toList()));
        Hopline.init("forge");
        HoplineForgeAuth.register();
        HoplineClient.init();
        ClientCommandHandler.instance.registerCommand(new HoplineCommand());
    }

    @Mod.EventHandler
    public void serverStarting(FMLServerStartingEvent event) {
        event.registerServerCommand(new BrigadierCommand("ping", dispatcher -> {
            PingCommand.INSTANCE.register(dispatcher);
            return Unit.INSTANCE;
        }));
        event.registerServerCommand(new BrigadierCommand("skin", dispatcher -> {
            SkinCommand.INSTANCE.register(dispatcher);
            return Unit.INSTANCE;
        }));
    }
}
