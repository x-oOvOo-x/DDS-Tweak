package ddstweak.mixin;

import ddstweak.network.ownership.DdsLocalOwnershipDecision;
import ddstweak.network.ownership.DdsLocalOwnershipResolver;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;
import java.util.*;
import net.fabricmc.loader.api.FabricLoader;

/**
 * Early ownership gate: a valid DDS marker hands logical client features to Tweak while DDS may retain wire registration.
 * 按模组安装状态和 DDS 本地接管权启用可选 Mixin。
 */
public final class DdsTweakMixinConfigPlugin implements IMixinConfigPlugin {
    private static final Set<String> CODEC_MIXINS=Collections.unmodifiableSet(new LinkedHashSet<String>(Arrays.asList("ddstweak.mixin.network.ClientboundCustomPayloadPacketMixin","ddstweak.mixin.network.ServerboundCustomPayloadPacketMixin")));
    private static final String DDS_FEATURE_PREFIX="ddstweak.mixin.integration.dds.";
    @Override public void onLoad(String mixinPackage){}
    @Override public String getRefMapperConfig(){return null;}
    @Override public boolean shouldApplyMixin(String targetClassName,String mixinClassName){
        // Creative clear also uses these read-only accessors, independently of QCA ownership.
        // 清理保护独立使用只读槽位访问器，不受 QCA 接管权限制。
        if(mixinClassName.endsWith(".qca.CreativeSlotWrapperAccessor")||mixinClassName.endsWith(".qca.SlotContainerIndexAccessor"))return true;
        if (mixinClassName.startsWith("ddstweak.mixin.feature.minihudbeacon")) {
            if (!FabricLoader.getInstance().isModLoaded("minihud")) return false;
            String game = FabricLoader.getInstance().getModContainer("minecraft")
                    .map(m -> m.getMetadata().getVersion().getFriendlyString()).orElse("");
            boolean modern = game.startsWith("1.21.") || game.startsWith("26.");
            if (mixinClassName.endsWith("MiniHudLegacyPlacedBeaconMixin"))
                return game.startsWith("1.17.") || game.startsWith("1.18.")
                        || game.startsWith("1.19.") || game.startsWith("1.20.");
            if (mixinClassName.endsWith("MiniHudLegacyHandheldBeaconMixin"))
                return game.startsWith("1.17.") || game.startsWith("1.18.")
                        || game.startsWith("1.19.") || game.startsWith("1.20.");
            if (mixinClassName.endsWith("MiniHudModernPlacedBeaconMixin"))
                return modern;
            if (mixinClassName.endsWith("MiniHudHandheldBeaconMixin"))
                return modern || game.startsWith("1.18.") || game.startsWith("1.19.")
                        || game.startsWith("1.20.");
        }
        if(mixinClassName.endsWith(".minihudpreview.MiniHudIndependentPreviewMixin"))
            return FabricLoader.getInstance().isModLoaded("minihud");
        if(mixinClassName.endsWith(".carpetrules.VanillaGameRulePacketMixin")){
            String game=FabricLoader.getInstance().getModContainer("minecraft")
                    .map(m->m.getMetadata().getVersion().getFriendlyString()).orElse("");
            return game.startsWith("26.");
        }
        if(mixinClassName.endsWith("CarpetRuleClientboundPayloadMixin")||mixinClassName.endsWith("CarpetRuleServerboundPayloadMixin")){
            String game=FabricLoader.getInstance().getModContainer("minecraft").map(m->m.getMetadata().getVersion().getFriendlyString()).orElse("");
            return !FabricLoader.getInstance().isModLoaded("carpet")&&!game.startsWith("1.14.")&&!game.startsWith("1.15.")&&!game.startsWith("1.16.")&&!game.startsWith("1.17.")&&!game.startsWith("1.18.")&&!game.startsWith("1.19.")&&!game.startsWith("1.20.1");
        }
        if(mixinClassName.equals("ddstweak.mixin.integration.tweakeroo.TweakerooFlyDecelerationMixin")){
            String minecraftVersion=FabricLoader.getInstance().getModContainer("minecraft")
                    .map(mod->mod.getMetadata().getVersion().getFriendlyString()).orElse("");
            return FabricLoader.getInstance().isModLoaded("tweakeroo")
                    && (minecraftVersion.startsWith("1.21.") || minecraftVersion.startsWith("26."));
        }
        if(mixinClassName.startsWith("ddstweak.mixin.feature.printerqcamute.")){
            String game=FabricLoader.getInstance().getModContainer("minecraft")
                    .map(m->m.getMetadata().getVersion().getFriendlyString()).orElse("");
            return ddstweak.feature.printerqcamute.PrinterQcaSoundPolicy.supportsGameVersion(game)
                    &&FabricLoader.getInstance().isModLoaded("litematica-printer");
        }
        if(mixinClassName.startsWith("ddstweak.mixin.integration.printer.")){
            String game=FabricLoader.getInstance().getModContainer("minecraft")
                    .map(m->m.getMetadata().getVersion().getFriendlyString()).orElse("");
            return (game.startsWith("1.21.")||game.startsWith("26."))
                    &&FabricLoader.getInstance().isModLoaded("litematica-printer");
        }
        if(mixinClassName.startsWith("ddstweak.mixin.integration.easyplacefix.")){
            String game=FabricLoader.getInstance().getModContainer("minecraft")
                    .map(m->m.getMetadata().getVersion().getFriendlyString()).orElse("");
            String fixVersion=FabricLoader.getInstance().getModContainer("easyplacefix")
                    .map(m->m.getMetadata().getVersion().getFriendlyString()).orElse("");
            boolean legacyFixVersion=fixVersion.equals("0.6.5")||fixVersion.equals("0.6.6");
            return ((game.equals("26.1.2")||game.equals("26.2"))&&legacyFixVersion)
                    ||(game.equals("26.3")&&fixVersion.equals("0.6.7"));
        }
        if(mixinClassName.endsWith(".WorldUtilsMaterialSupplyMixin")){
            String game=FabricLoader.getInstance().getModContainer("minecraft")
                    .map(m->m.getMetadata().getVersion().getFriendlyString()).orElse("");
            boolean supportedGame=game.equals("1.21.11")||game.equals("26.1.2")
                    ||game.equals("26.2")||game.equals("26.3")||is264LitematicaCandidate(game);
            return FabricLoader.getInstance().isModLoaded("litematica")&&supportedGame;
        }
        // Schematic replacement and SMS use independent version gates.
        // 投影替换和 SMS 使用独立的版本门禁。
        if(mixinClassName.startsWith("ddstweak.mixin.integration.litematica.")){
            //#if MC >= 12111
            return ddstweak.feature.litematicareplace.runtime.LitematicaReplaceAvailability.isSupported();
            //#else
            //$$ return false;
            //#endif
        }
        if(mixinClassName.endsWith(".schematicinventory.MiniHudMaterialHighlightMixin")){
            //#if MC >= 12111
            return FabricLoader.getInstance().isModLoaded("minihud")
                    && ddstweak.feature.litematicareplace.runtime.LitematicaReplaceAvailability.isSupported();
            //#else
            //$$ return false;
            //#endif
        }
        if(mixinClassName.startsWith("ddstweak.mixin.integration.schematicinventory.")
                &&(mixinClassName.endsWith("MaterialListPlacementAccessor")
                ||mixinClassName.endsWith("InventoryMainMenuMixin")
                ||mixinClassName.endsWith("GuiMaterialListMixin")
                ||mixinClassName.endsWith("MaterialInventoryRowMixin")
                ||mixinClassName.endsWith("MaterialListEntryMixin")
                ||mixinClassName.endsWith("MaterialListBaseMixin")
                ||mixinClassName.endsWith("MaterialListHudRendererMixin")
                ||mixinClassName.endsWith("ContainerScreenMaterialHighlightMixin")
                ||mixinClassName.endsWith("ServerPlayerMenuObservationMixin"))){
            //#if MC >= 12111
            return ddstweak.feature.litematicareplace.runtime.LitematicaReplaceAvailability.isSupported();
            //#else
            //$$ return false;
            //#endif
        }
        if(mixinClassName.startsWith("ddstweak.mixin.integration.schematicinventory.")){
            //#if MC >= 12111
            return true;
            //#else
            //$$ return false;
            //#endif
        }
        if(mixinClassName.startsWith("ddstweak.mixin.integration.litematicasms.")){
            String game=FabricLoader.getInstance().getModContainer("minecraft")
                    .map(m->m.getMetadata().getVersion().getFriendlyString()).orElse("");
            return FabricLoader.getInstance().isModLoaded("litematica")
                    &&(is264Game(game)?is264LitematicaCandidate(game)
                    :game.startsWith("1.21.")||game.startsWith("26."));
        }
        if(mixinClassName.startsWith("ddstweak.mixin.integration.ommc.")){
            boolean modern=mixinClassName.contains("Modern");
            boolean fallback=mixinClassName.endsWith("FallbackMixin");
            boolean tupleAdapter=mixinClassName.endsWith("TupleAdapterMixin");
            String target=modern
                    ?ddstweak.mixin.integration.ommc.OmmcSortTargetProbe.MODERN
                    :ddstweak.mixin.integration.ommc.OmmcSortTargetProbe.LEGACY;
            return ddstweak.mixin.integration.ommc.OmmcSortTargetProbe.shouldApply(target,fallback,tupleAdapter);
        }
        if(mixinClassName.endsWith(".qca.LegacyCreativeScreenInputMixin")){String mc=FabricLoader.getInstance().getModContainer("minecraft").map(m->m.getMetadata().getVersion().getFriendlyString()).orElse("");if(!(mc.startsWith("1.14.")||mc.startsWith("1.15.")||mc.startsWith("1.16.")))return false;}if(mixinClassName.contains(".feature.locatorheads.")){
        String game=FabricLoader.getInstance().getModContainer("minecraft").map(m->m.getMetadata().getVersion().getFriendlyString()).orElse("");
        if(FabricLoader.getInstance().isModLoaded("locator-heads")||
                !(game.equals("1.21.8")||game.equals("1.21.9")||game.equals("1.21.10")||game.equals("1.21.11")||game.equals("26.1.2")||game.equals("26.2")||game.equals("26.3")||is264Game(game)))return false;
    }DdsLocalOwnershipDecision d=DdsLocalOwnershipResolver.current();if(d.disableTweakCodecMixins()&&CODEC_MIXINS.contains(mixinClassName))return false;if(mixinClassName.startsWith(DDS_FEATURE_PREFIX)&&(mixinClassName.contains(".qca.")||mixinClassName.contains(".undoredo.")))return d.tweakOwnsFeatureClient();return true;}
    private static boolean is264Game(String game){
        return "26.4".equals(game)||"26.4.1".equals(game);
    }
    private static boolean is264LitematicaCandidate(String game){
        if(!is264Game(game))return false;
        String expected="26.4.1".equals(game)?"0.30.2":"0.30.0";
        return FabricLoader.getInstance().getModContainer("litematica")
                .map(mod->expected.equals(mod.getMetadata().getVersion().getFriendlyString()))
                .orElse(false);
    }
    @Override public void acceptTargets(Set<String> myTargets,Set<String> otherTargets){}
    @Override public List<String> getMixins(){return null;}
    @Override public void preApply(String targetClassName,ClassNode targetClass,String mixinClassName,IMixinInfo mixinInfo){}
    @Override public void postApply(String targetClassName,ClassNode targetClass,String mixinClassName,IMixinInfo mixinInfo){}
}
