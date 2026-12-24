package ddstweak.feature.materialsupply;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Source contract supplements (but does not replace) live DT+CDA reconnect tests. */
final class MaterialSupplyProfileClientContractTest {
    private static String source(String filename) throws Exception {
        Path root=Path.of("").toAbsolutePath();
        while(root!=null&&!Files.isRegularFile(root.resolve("src/main/java/ddstweak/feature/materialsupply/"+filename)))
            root=root.getParent();
        if(root==null)throw new IllegalStateException("Missing profile source");
        return Files.readString(root.resolve("src/main/java/ddstweak/feature/materialsupply/"+filename));
    }

    @Test void lostLocalCatalogClearsRemoteInsteadOfSilentlyDroppingTheSnapshot() throws Exception {
        String code=source("MaterialSupplyProfileClient.java");
        assertTrue(code.contains("localFailure=catalog==null?\"unavailable\":null"));
        assertTrue(code.contains("snapshot=catalog==null?MaterialSupplyProfileWire.empty()"));
        assertTrue(code.contains("catch(IllegalArgumentException error)"));
        assertTrue(code.contains("snapshot=MaterialSupplyProfileWire.empty()"));
        assertTrue(code.contains("packet.putString(\"active_group\",snapshot.activeGroupId)"));
        assertTrue(code.contains("packet.putString(\"regions\",snapshot.regions)"));
        assertFalse(code.contains("if(catalog==null){\n            reset();"));
    }

    @Test void newGeometryRevokesPendingAcknowledgementAndOutdatedStatus() throws Exception {
        String code=source("MaterialSupplyProfileClient.java");
        assertTrue(code.contains("if(!fingerprint.equals(lastSent))"));
        assertTrue(code.contains("pending=false;pendingSerial=0;accepted=false;lastStatus=\"pending\""));
        assertTrue(code.contains("if(!pending||MinecraftCompat.intOr(data,\"request_id\",0)!=pendingSerial)"));
        assertTrue(code.contains("return localFailure==null?lastStatus:localFailure"));
        assertTrue(code.contains("return localFailure==null&&accepted&&!pending"));
    }

    @Test void remoteRestockRequiresIndependentDefaultOffV2Consent() throws Exception {
        String profile=source("MaterialSupplyProfileClient.java");
        assertTrue(profile.contains("Configs.Tweaks.MATERIAL_REMOTE_RESTOCK_ENABLED.getBooleanValue()"));
        assertTrue(profile.contains("localFailure==null&&snapshot.regionCount>0"));
        assertTrue(profile.contains("fingerprint=snapshot.fingerprint()+\"|remote=\"+consent"));
        assertTrue(profile.contains("packet.putInt(\"remote_restock\",consent?1:0)"));
        assertTrue(source("MaterialSupplyProfileWire.java").contains("FORMAT=2"));

        Path root=Path.of("").toAbsolutePath();
        while(root!=null&&!Files.isRegularFile(root.resolve("src/main/java/ddstweak/config/Configs.java")))
            root=root.getParent();
        assertNotNull(root);
        String config=Files.readString(root.resolve("src/main/java/ddstweak/config/Configs.java"));
        assertTrue(config.contains("materialRemoteRestockEnabled\",false,TWEAKS_KEY"));
        assertTrue(config.contains("MATERIAL_REMOTE_RESTOCK_ENABLED,SCHEMATIC_SUPPLY_ENABLED"));
    }

    @Test void integratedWorldAndAimedContainersCanCreateLocalRegions() throws Exception {
        String areas=source("MaterialSupplyClientAreas.java");
        String manager=source("MaterialSupplyManagerScreen.java");
        assertTrue(areas.contains("MinecraftCompat.singleplayerWorldKey(mc)"));
        assertTrue(areas.contains("server=\"singleplayer:\"+world"));
        assertTrue(areas.contains("mc.level.getBlockEntity(pos)"));
        assertTrue(areas.contains("entity instanceof ChestBlockEntity||entity instanceof BarrelBlockEntity||entity instanceof ShulkerBoxBlockEntity"));
        assertTrue(areas.contains("public static String addLookedAtContainer()"));
        assertTrue(areas.contains("for(MaterialArea area:added)next.putArea(area)"));
        assertFalse(areas.contains("next.setActiveGroup("));
        assertTrue(areas.contains("MaterialSupplyProfileClient.onProfileEdited()"));
        assertFalse(areas.contains("entity.getItem("));
        assertFalse(areas.contains("entity.setItem("));
        assertTrue(manager.contains("tr(\"add_container\"),this::addLookedAtContainer"));
        assertTrue(manager.contains("MaterialSupplyClientAreas.addLookedAtContainer()"));

        Path root=Path.of("").toAbsolutePath();
        while(root!=null&&!Files.isRegularFile(root.resolve(
                "src/main/java/ddstweak/platform/minecraft/MinecraftCompat.java")))
            root=root.getParent();
        assertNotNull(root);
        String compat=Files.readString(root.resolve(
                "src/main/java/ddstweak/platform/minecraft/MinecraftCompat.java"));
        assertTrue(compat.contains("public static String singleplayerWorldKey("));
        assertTrue(compat.contains("getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT)"));
        assertTrue(compat.contains("toAbsolutePath().normalize().toString()"));
    }

    @Test void remoteSwitchPersistsAndDisplaysAcknowledgedServerConsent() throws Exception {
        String client=source("MaterialSupplyProfileClient.java");
        String manager=source("MaterialSupplyManagerScreen.java");
        assertTrue(client.contains("serverConsent=accepted?MinecraftCompat.intOr(data,\"remote_restock\",-1):-1"));
        assertTrue(client.contains("public static String remoteStatusKey()"));
        assertTrue(client.contains("if(serverConsent==1)return \"enabled\""));
        assertTrue(client.contains("if(serverConsent==0)return \"denied\""));
        assertTrue(client.contains("[DT/MaterialSupply] profile_sent request={} regions={} configEnabled={} consent={}"));
        assertTrue(client.contains("[DT/MaterialSupply] profile_ack request={} status={} remoteConsent={}"));
        assertTrue(manager.contains("this::toggleRemoteRestock"));
        assertTrue(manager.contains("this::toggleSms"));
        assertTrue(manager.contains("SCHEMATIC_SUPPLY_ENABLED.setBooleanValue(!previous)"));
        assertTrue(manager.contains("MinecraftCompat.shiftDown(minecraft)"));
        assertTrue(manager.contains("tr(\"reselect\"),()->startSelection(area.id)"));
        assertFalse(manager.contains("initBounds()"));
        assertTrue(manager.contains("MATERIAL_REMOTE_RESTOCK_ENABLED.setBooleanValue(!previous)"));
        assertTrue(manager.contains("new Configs().save()"));
        assertTrue(manager.contains("MaterialSupplyProfileClient.onProfileEdited()"));
        assertTrue(manager.contains("MaterialSupplyProfileClient.remoteStatusKey()"));
    }


    @Test void supportedLegacyEasyPlacePathsAreHookedAndReplayed() throws Exception {
        Path root=Path.of("").toAbsolutePath();
        while(root!=null&&!Files.isRegularFile(root.resolve(
                "src/main/java/ddstweak/mixin/integration/litematicasms/WorldUtilsMaterialSupplyMixin.java")))
            root=root.getParent();
        assertNotNull(root);

        String legacy=Files.readString(root.resolve(
                "src/main/java/ddstweak/mixin/integration/litematicasms/WorldUtilsMaterialSupplyMixin.java"));
        String postRewrite=Files.readString(root.resolve(
                "src/main/java/ddstweak/mixin/integration/litematicasms/EasyPlaceMaterialSupplyMixin.java"));
        String sms=Files.readString(root.resolve(
                "src/main/java/ddstweak/feature/materialsupply/MaterialSupplySmsClient.java"));
        String fix=Files.readString(root.resolve(
                "src/main/java/ddstweak/mixin/integration/easyplacefix/EasyPlaceFixMaterialSupplyMixin.java"));
        String mixins=Files.readString(root.resolve("src/main/resources/dds-tweak.mixins.json"));
        String plugin=Files.readString(root.resolve("src/main/java/ddstweak/mixin/DdsTweakMixinConfigPlugin.java"));
        String boundaries=Files.readString(root.resolve("config/version-capability-boundaries.json"));

        assertTrue(legacy.contains("//#if MC >= 12111"));
        assertTrue(fix.contains("//#if MC >= 260102"));
        assertTrue(plugin.contains("game.equals(\"26.1.2\")||game.equals(\"26.2\")"));
        assertTrue(plugin.contains("fixVersion.equals(\"0.6.5\")||fixVersion.equals(\"0.6.6\")"));
        assertTrue(plugin.contains("game.equals(\"26.3\")&&fixVersion.equals(\"0.6.7\")"));
        assertTrue(plugin.contains("game.equals(\"1.21.11\")||game.equals(\"26.1.2\")"));
        assertTrue(boundaries.contains("\"integration.easyplacefix.EasyPlaceFixMaterialSupplyMixin\": 260102"));
        assertFalse(boundaries.contains("\"integration.litematicasms.WorldUtilsMaterialSupplyMixin\":"));
        assertTrue(legacy.contains("Lnet/minecraft/world/entity/player/Player;"));
        assertTrue(postRewrite.contains("Lnet/minecraft/world/entity/player/Player;"));
        assertTrue(legacy.contains("method=\"doEasyPlaceAction\""));
        assertTrue(legacy.contains("PlacementPath.LEGACY"));
        assertTrue(sms.contains("path==PlacementPath.POST_REWRITE"));
        assertTrue(sms.contains("WorldUtils"));
        assertTrue(sms.contains("PlacementPath.EASY_PLACE_FIX"));
        assertTrue(fix.contains("PlacementPath.EASY_PLACE_FIX"));
        assertTrue(mixins.contains("integration.litematicasms.WorldUtilsMaterialSupplyMixin"));
    }


    @Test void smsQuantityModesUseCapabilityGatedProtocolAndSilentIdempotentRetries() throws Exception {
        String code=source("MaterialSupplySmsClient.java");
        assertTrue(code.contains("SCHEMATIC_SUPPLY_REFILL_MODE.getOptionListValue()"));
        assertTrue(code.contains("BATCH_REQUEST_C2S"));
        assertTrue(code.contains("BATCH_RESULT_S2C"));
        assertTrue(code.contains("packet.putInt(\"count\",pendingRequested)"));
        assertTrue(code.contains("return DdsClientNetwork.send(pendingRequestChannel,packet)") ||
                code.contains("DdsClientNetwork.send(pendingRequestChannel,packet)"));
        assertTrue(code.contains("MAX_SILENT_RETRANSMITS"));
        assertTrue(code.contains("silentRetransmits++"));
        assertTrue(code.contains("type.getMethod(\"handleEasyPlace\",Minecraft.class)"));
        assertTrue(code.contains("hasSyncedMaterial()"));
        assertFalse(code.contains("show(\"received\")"));
        assertFalse(code.contains("show(\"target_changed\");\n            }\n            return true;"));

        Path root=Path.of("").toAbsolutePath();
        while(root!=null&&!Files.isRegularFile(root.resolve("src/main/java/ddstweak/config/Configs.java")))
            root=root.getParent();
        assertNotNull(root);
        String config=Files.readString(root.resolve("src/main/java/ddstweak/config/Configs.java"));
        assertTrue(config.contains("schematicMaterialSupplyRefillMode"));
        assertTrue(config.contains("SchematicSupplyRefillMode.SMART"));
    }

    @Test void savedProfileEditsInvalidateAckImmediatelyBeforeNextPollingTick() throws Exception {
        String code=source("MaterialSupplyClientAreas.java");
        String trigger="MaterialSupplyProfileClient.onProfileEdited()";
        assertEquals(2,code.split(java.util.regex.Pattern.quote(trigger),-1).length-1);
        String client=source("MaterialSupplyProfileClient.java");
        assertTrue(client.contains("public static void onProfileEdited()"));
        assertTrue(client.contains("lastSent=\"\";lastCheckedAt=0;pendingSerial=0"));
    }

    @Test void smsRequestAndRetryDoNotRequireNonemptyWarehouseGeometry() throws Exception {
        String code=source("MaterialSupplySmsClient.java");
        assertFalse(code.contains("MaterialSupplyProfileClient.hasActiveRegions()"));
        assertTrue(code.contains("MaterialSupplyProfileClient.isAcknowledged()"));
        assertTrue(code.contains("private static boolean startRequest("));
        assertTrue(code.contains("private static void onResult("));
        assertTrue(code.contains("private static void retryPlacement()"));
        assertTrue(code.contains("private static void tickGazePrefetch("));
    }

    @Test void smsGazePrefetchPicksOnlyTheDeliveredLooseStackWithoutLitematicaShulkerFallback() throws Exception {
        String code=source("MaterialSupplyGazePrefetch.java");
        assertTrue(code.contains("getInventory().findSlotMatchingItem(arrived)<0"));
        assertTrue(code.contains("fi.dy.masa.litematica.util.InventoryUtils"));
        assertTrue(code.contains("setPickedItemToHand"));
        assertFalse(code.contains("doSchematicWorldPickBlock"));
        assertFalse(code.contains("findSlotWithBoxWithItem"));
    }

    @Test void switchingOffCancelsPendingActionsWithoutReusingRequestIds() throws Exception {
        String sms=source("MaterialSupplySmsClient.java");
        assertTrue(sms.contains("SCHEMATIC_SUPPLY_ENABLED.setValueChangeCallback"));
        int start=sms.indexOf("private static void cancelSupply()");
        assertTrue(start>=0);
        String cancel=sms.substring(start,sms.indexOf("\n    }",start));
        assertTrue(cancel.contains("clearPending()"));
        assertTrue(cancel.contains("clearRetryPlacement()"));
        assertTrue(cancel.contains("clearPrefetchedItem()"));
        assertTrue(cancel.contains("MaterialSupplyGazePrefetch.reset()"));
        assertFalse(cancel.contains("requestSerial"));
    }

    @Test void schematicSmsStopsWithEasyPlaceButPrinterRefillRemainsIndependent() throws Exception {
        String sms=source("MaterialSupplySmsClient.java");
        assertTrue(sms.contains("if(!shouldContinueSchematicSupply(path))return false;"));
        assertTrue(sms.contains("!shouldContinueSchematicSupply(PlacementPath.PREFETCH)"));
        assertTrue(sms.contains("if(retryPlacementPending&&!shouldContinueSchematicSupply(retryPath))"));
        assertTrue(sms.contains("if(pendingSupplyDisabled||!shouldContinueSchematicSupply(pendingPath)){"));
        assertTrue(sms.contains("&&shouldContinueSchematicSupply(pendingPath)"));
        assertTrue(sms.contains("getField(\"EASY_PLACE_MODE\")"));
        assertTrue(sms.contains("pendingSupplyDisabled=true;"));
        assertTrue(sms.contains("&&!pendingSupplyDisabled"));

        int printerStart=sms.indexOf("public static void onPrinterShortage(");
        int printerEnd=sms.indexOf("private static void tracePrinter(",printerStart);
        assertTrue(printerStart>=0&&printerEnd>printerStart);
        assertFalse(sms.substring(printerStart,printerEnd).contains("shouldContinueSchematicSupply"));
    }

}
