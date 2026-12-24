package ddstweak;

import ddstweak.config.*;
//#if MC >= 12111
import ddstweak.core.world.overlay.WorldOverlayManager;
import ddstweak.feature.materialsupply.MaterialSupplyRegionRenderer;
import ddstweak.feature.materialsupply.MaterialSupplySelectionInput;
import ddstweak.core.world.scan.WorldScanScheduler;
//#endif
import ddstweak.feature.railpowerguide.RailPowerPlacementGuide;
import ddstweak.feature.autologcleanup.AutoLogCleanup;
import ddstweak.feature.startupsound.ClientStartupSound;
import ddstweak.feature.silentautoeat.SilentAutoEat;
//#if MC >= 12111
import ddstweak.feature.bettersnowcoverage.BetterSnowCoverage;
import ddstweak.feature.blocksoundtracker.BlockSoundTracker;
import ddstweak.feature.redstoneinspector.RedstoneInspectorFeature;
//#endif
//#if MC >= 11701
import ddstweak.feature.minihudbeacon.MiniHudBeaconCompat;
//#endif
//#if MC >= 11404
import ddstweak.feature.portals.PortalSideRenderingFeature;
//#endif
import ddstweak.platform.malilib.LegacyConfigScreenRegistry;
import fi.dy.masa.malilib.config.ConfigManager;
import fi.dy.masa.malilib.event.InputEventHandler;
import fi.dy.masa.malilib.interfaces.IInitializationHandler;
//#if MC >= 12101
import fi.dy.masa.malilib.registry.Registry;
//#endif

/**
 * Registers DDS Tweak handlers with MaLiLib during client initialization.
 * 在客户端初始化阶段向 MaLiLib 注册功能入口。
 */
public final class DDSTweakInitHandler implements IInitializationHandler {
    @Override public void registerModHandlers(){
        ConfigManager.getInstance().registerConfigHandler(DDSTweakReference.MOD_ID,new Configs());
        //#if MC >= 12101
        Registry.CONFIG_SCREEN.registerConfigScreenFactory(DDSTweakReference.MOD_INFO);
        //#else
        //$$ LegacyConfigScreenRegistry.initialize();
        //#endif
        InputEventHandler.getKeybindManager().registerKeybindProvider(DDSTweakHotkeyProvider.INSTANCE);
        HotkeyCallbacks.init();
        RailPowerPlacementGuide.initialize();
        ClientStartupSound.initialize();
        AutoLogCleanup.initialize();
        SilentAutoEat.initialize();
        //#if MC >= 11404
        PortalSideRenderingFeature.initialize();
        //#endif
        //#if MC >= 12111
        BetterSnowCoverage.initialize();
        WorldOverlayManager.initialize();
        MaterialSupplyRegionRenderer.initialize();
        MaterialSupplySelectionInput.initialize();
        WorldScanScheduler.initialize();
        BlockSoundTracker.initialize();
        RedstoneInspectorFeature.initialize();
        //#endif
        //#if MC >= 11701
        MiniHudBeaconCompat.initialize();
        //#endif
    }
}
