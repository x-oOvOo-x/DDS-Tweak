package ddstweak.feature.materialsupply;

import org.junit.jupiter.api.Test;
import java.util.Arrays;
import java.util.Collections;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

final class MaterialSupplyModelTest {
    @Test void materialManagerUsesCarpetLogicalCanvasAtFourX(){
        // A 1600x900 framebuffer at 4x presents only 400x225 GUI pixels.
        // All geometry is instead designed in the same 960x540 virtual space.
        MaterialSupplyManagerLayout l=MaterialSupplyManagerLayout.of(960,540);
        double scale=Math.min(400.0/960.0,225.0/540.0);
        double left=(400.0-960*scale)/2.0,top=(225.0-540*scale)/2.0;
        assertFalse(l.compact);
        assertTrue(left+l.x*scale>=0);
        assertTrue(top+l.y*scale>=0);
        assertTrue(left+(l.x+l.w)*scale<=400);
        assertTrue(top+(l.y+l.h)*scale<=225);
        assertTrue(l.listY+(l.listRows-1)*l.rowStep+l.rowHeight<l.pagerY);
        assertTrue(l.rightX+l.rightW<=960);
        assertEquals(14,l.sidebarX);
        assertEquals(50,l.contentY);
        assertEquals(172,l.sidebarW);
        assertEquals(l.sidebarX+l.sidebarW+8,l.leftX);
        assertEquals(l.leftX+l.leftW+8,l.rightX);
        assertTrue(l.areaTabY()<l.groupTabY());
        assertTrue(l.globalToggleY()<l.smsToggleY()&&l.smsToggleY()<l.remoteToggleY());
        assertEquals(l.cardLeft()-l.leftX,l.leftX+l.leftW-l.cardRight());
        assertTrue(l.groupFirstY()+l.groupCapacity()*21<=l.globalToggleY()-27);
    }

    @Test void centeredManagerLayoutKeepsRowsAndActionsInsidePanel(){
        for(int[] screen:new int[][]{{1600,960},{800,480},{533,320},{400,290},{320,240}}){
            MaterialSupplyManagerLayout l=MaterialSupplyManagerLayout.of(screen[0],screen[1]);
            assertTrue(l.x>=0&&l.y>=0);
            assertTrue(l.x+l.w<=screen[0]&&l.y+l.h<=screen[1]);
            assertTrue(l.leftX+l.leftW<=l.x+l.w);
            assertTrue(l.rightX+l.rightW<=l.x+l.w);
            assertTrue(l.listY+(l.listRows-1)*l.rowStep+l.rowHeight<l.footerY);
            if(!l.compact){
                assertTrue(l.sidebarX+l.sidebarW<l.leftX);
                assertTrue(l.leftX+l.leftW<l.rightX);
                assertTrue(l.rightW>=230);
                assertTrue(l.listY+(l.listRows-1)*l.rowStep+l.rowHeight<l.pagerY);
            }else{
                assertTrue(l.tabY<l.toolY);
                assertTrue(l.pagerY+l.rowHeight/2<l.listY+7);
            }
        }
    }

    @Test void validatesBoundsWithoutOverflow(){
        assertThrows(IllegalArgumentException.class,()->MaterialArea.create("huge","minecraft:overworld",
                Integer.MIN_VALUE,0,0,Integer.MAX_VALUE,0,0));
        assertThrows(IllegalArgumentException.class,()->MaterialArea.create("volume","minecraft:overworld",
                0,0,0,127,127,127));
        assertThrows(IllegalArgumentException.class,()->MaterialArea.create("invalid","Overworld",
                0,0,0,1,1,1));
        MaterialArea a=MaterialArea.create("warehouse","minecraft:overworld",10,5,10,-1,-1,-1);
        assertEquals(-1,a.minX);assertEquals(10,a.maxX);
    }
    @Test void legacyOversizedRegionSurvivesReloadButCannotSupplyUntilReselected(){
        MaterialSourceCatalog c=new MaterialSourceCatalog();
        MaterialArea valid=MaterialArea.create("Valid","minecraft:overworld",0,0,0,63,3,63);
        assertThrows(IllegalArgumentException.class,()->MaterialArea.create("Too wide","minecraft:overworld",0,0,0,64,0,0));
        assertThrows(IllegalArgumentException.class,()->MaterialArea.create("Too large","minecraft:overworld",0,0,0,63,4,63));
        c.putArea(valid);
        String group=c.createGroup("Warehouse",Collections.singletonList(valid.id));
        com.google.gson.JsonObject json=c.toJson();
        json.getAsJsonArray("areas").get(0).getAsJsonObject().addProperty("maxX",127);
        MaterialSourceCatalog loaded=MaterialSourceCatalog.fromJson(json);
        MaterialArea old=loaded.areas().get(0);
        assertEquals(valid.id,old.id);
        assertEquals(127,old.maxX);
        assertFalse(old.enabled);
        assertFalse(old.withinLimits());
        assertTrue(old.visible);
        assertEquals(Collections.singletonList(valid.id),loaded.groups().get(0).areaIds);
        loaded.setGroupEnabled(group,true);
        assertTrue(loaded.activeAreas().isEmpty());
        assertEquals(0,MaterialSupplyProfileWire.encode(loaded).regionCount);
        loaded.putArea(old.withName("Renamed").withVisible(false));
        assertEquals(127,MaterialSourceCatalog.fromJson(loaded.toJson()).areas().get(0).maxX);
        MaterialArea repaired=old.withBounds(0,0,0,63,3,63);
        assertFalse(repaired.enabled);
        loaded.putArea(repaired.withEnabled(true));
        assertEquals(1,MaterialSupplyProfileWire.encode(loaded).regionCount);
    }

    @Test void editingBoundsPreservesIdentityAndRejectsOversizedRegions(){
        MaterialArea original=MaterialArea.create("Storage","minecraft:the_nether",1,2,3,4,5,6);
        MaterialArea edited=original.withVisible(false).withBounds(-5,-2,-3,2,3,4);
        assertEquals(original.id,edited.id);
        assertEquals(original.dimension,edited.dimension);
        assertEquals(original.name,edited.name);
        assertFalse(edited.visible);
        assertEquals(-5,edited.minX);
        assertEquals(2,edited.maxX);
        assertThrows(IllegalArgumentException.class,()->edited.withBounds(
                Integer.MIN_VALUE,0,0,Integer.MAX_VALUE,0,0));
        MaterialSourceCatalog catalog=new MaterialSourceCatalog();
        catalog.putArea(original);
        String group=catalog.createGroup("Storage",Collections.singletonList(original.id));
        catalog.putArea(edited);
        assertEquals(edited.id,catalog.activeAreas().get(0).id);
        assertEquals(-5,MaterialSourceCatalog.fromJson(catalog.toJson()).activeAreas().get(0).minX);
    }

    @Test void firstManagerGroupIncludesFirstAreaWithoutChangingItsFlags(){
        MaterialSourceCatalog c=new MaterialSourceCatalog();
        MaterialArea a=MaterialArea.create("A","minecraft:overworld",0,0,0,1,1,1).withEnabled(false);
        MaterialArea b=MaterialArea.create("B","minecraft:overworld",2,0,0,3,1,1);
        c.putArea(a);c.putArea(b);
        c.createManagerGroup("First");
        c.createManagerGroup("Second");
        assertEquals(Collections.singletonList(a.id),c.groups().get(0).areaIds);
        assertTrue(c.groups().get(1).areaIds.isEmpty());
        assertEquals(Collections.singletonList(b.id),c.activeAreas().stream().map(x->x.id).toList());
    }

    @Test void areaRowActionsAndTogglesFitLogicalCanvas(){
        for(int[] size:new int[][]{{960,540},{400,290},{320,240}}){
            MaterialSupplyManagerLayout l=MaterialSupplyManagerLayout.of(size[0],size[1]);
            assertEquals(ddstweak.feature.carpetrules.CarpetRuleListScroll.CARD_HEIGHT,l.rowHeight);
            assertEquals(ddstweak.feature.carpetrules.CarpetRuleListScroll.switchX(l.cardRight()),l.toggleX());
            assertTrue(l.toggleX()+33<=l.editX());
            assertTrue(l.editX()+18<=l.deleteX());
            assertTrue(l.deleteX()+18<=l.cardRight());
            assertTrue(l.actionY(0)+18<=l.rowHeight);
            assertTrue(l.switchY(0)+14<=l.rowHeight);
            assertEquals(l.cardRight()-6,l.memberToggleX()+33);
            assertEquals(l.cardRight()-6,l.membershipButtonX()+MaterialSupplyManagerLayout.MEMBERSHIP_BUTTON_WIDTH);
            assertTrue(l.membershipButtonY(0)>=0);
            assertTrue(l.membershipButtonY(0)+MaterialSupplyManagerLayout.MEMBERSHIP_BUTTON_HEIGHT<=l.rowHeight);
            if(!l.compact)assertEquals(l.groupTabY()+25,l.groupFirstY());
        }
    }

    @Test void membershipToggleOnlyChangesClassification(){
        MaterialSourceCatalog c=new MaterialSourceCatalog();
        MaterialArea a=MaterialArea.create("A","minecraft:overworld",0,0,0,0,0,0).withVisible(false);
        c.putArea(a);
        String first=c.createGroup("First",Collections.emptyList());
        String second=c.createGroup("Second",Collections.singletonList(a.id));
        String before=MaterialSupplyProfileWire.encode(c).fingerprint();
        c.toggleMembership(first,a.id);
        assertEquals(Collections.singletonList(a.id),c.groups().get(0).areaIds);
        assertEquals(Collections.singletonList(a.id),c.groups().get(1).areaIds);
        c.toggleMembership(first,a.id);
        assertTrue(c.groups().get(0).areaIds.isEmpty());
        assertEquals(before,MaterialSupplyProfileWire.encode(c).fingerprint());
        assertFalse(c.areas().get(0).visible);
    }

    @Test void groupBatchControlSharesAreaFlagsAndNeverDuplicatesAreas(){
        MaterialSourceCatalog catalog=new MaterialSourceCatalog();
        MaterialArea a=MaterialArea.create("A","minecraft:overworld",0,0,0,2,2,2);
        MaterialArea b=MaterialArea.create("B","minecraft:the_nether",0,0,0,2,2,2);
        MaterialArea independent=MaterialArea.create("Independent","minecraft:overworld",3,0,0,3,0,0);
        catalog.putArea(a);catalog.putArea(b);catalog.putArea(independent);
        String first=catalog.createGroup("first",Arrays.asList(a.id,b.id));
        String second=catalog.createGroup("second",Collections.singletonList(a.id));
        assertEquals(3,catalog.activeAreas().size());
        catalog.setGroupEnabled(first,false);
        assertEquals(Collections.singletonList(independent.id),
                catalog.activeAreas().stream().map(x->x.id).toList());
        catalog.setGroupEnabled(second,true);
        assertEquals(2,catalog.activeAreas("minecraft:overworld").size());
        assertTrue(catalog.activeAreas("minecraft:the_nether").isEmpty());
        catalog.removeGroup(second);
        assertEquals(2,catalog.activeAreas().size());
        catalog.removeArea(a.id);
        assertEquals(Collections.singletonList(b.id),catalog.groups().get(0).areaIds);
    }
    @Test void containerBindingIdentityIsLocalAndUnbindingPreservesManualRegions(){
        MaterialSourceCatalog c=new MaterialSourceCatalog();
        String dim="minecraft:overworld";
        MaterialArea a=MaterialArea.createContainer("A",dim,1,2,3);
        MaterialArea duplicate=MaterialArea.createContainer("A2",dim,1,2,3);
        MaterialArea manual=MaterialArea.create("Manual",dim,1,2,3,1,2,3);
        MaterialArea other=MaterialArea.createContainer("Other","minecraft:the_nether",1,2,3);
        for(MaterialArea area:Arrays.asList(a,duplicate,manual,other))c.putArea(area);
        c.createGroup("G",Arrays.asList(a.id,duplicate.id,manual.id,other.id));
        String wire=MaterialSupplyProfileWire.encode(c).fingerprint();
        MaterialSourceCatalog restored=MaterialSourceCatalog.fromJson(c.toJson());
        assertEquals(wire,MaterialSupplyProfileWire.encode(restored).fingerprint());
        assertEquals(Arrays.asList(a.id,duplicate.id),restored.containerBindingsAt(dim,1,2,3));
        restored.containerBindingsAt(dim,1,2,3).forEach(restored::removeArea);
        assertEquals(Arrays.asList(manual.id,other.id),restored.groups().get(0).areaIds);
        assertEquals(MaterialArea.Origin.CONTAINER,a.withName("New").withVisible(false).origin);
        assertEquals(MaterialArea.Origin.REGION,a.withBounds(1,2,3,4,5,6).origin);
        assertEquals(MaterialArea.Origin.REGION,a.withBounds(2,2,3,2,2,3).origin);
        com.google.gson.JsonObject legacy=c.toJson();
        legacy.getAsJsonArray("areas").get(0).getAsJsonObject().remove("origin");
        MaterialSourceCatalog migrated=MaterialSourceCatalog.fromJson(legacy);
        assertTrue(migrated.hasLegacySingleBlockAt(dim,1,2,3));
        assertEquals(Collections.singletonList(duplicate.id),migrated.containerBindingsAt(dim,1,2,3));
        assertEquals(wire,MaterialSupplyProfileWire.encode(migrated).fingerprint());
    }

    @Test void inventoryChangedRequiresAFreshRequestId(){
        assertTrue(MaterialSupplyRetryPolicy.retryWithNewRequestId("continue"));
        assertTrue(MaterialSupplyRetryPolicy.retryWithNewRequestId("inventory_changed"));
        assertFalse(MaterialSupplyRetryPolicy.retryWithNewRequestId("busy"));
        assertFalse(MaterialSupplyRetryPolicy.retryWithNewRequestId("no_material"));
    }

    @Test void smartRefillEscalatesPerMaterialWithoutResettingWhenMaterialsAlternate(){
        SmartRefillTracker tracker=new SmartRefillTracker();
        assertEquals(8,tracker.nextCount("minecraft:stone",0,64));
        tracker.recordSuccess("minecraft:stone",0);
        assertEquals(8,tracker.nextCount("minecraft:dirt",1,64));
        tracker.recordSuccess("minecraft:dirt",1);
        assertEquals(16,tracker.nextCount("minecraft:stone",2,64));
        tracker.recordSuccess("minecraft:stone",2);
        assertEquals(32,tracker.nextCount("minecraft:stone",3,64));
        tracker.recordSuccess("minecraft:stone",3);
        assertEquals(64,tracker.nextCount("minecraft:stone",4,64));
        tracker.recordSuccess("minecraft:stone",4);
        assertEquals(64,tracker.nextCount("minecraft:stone",5,64));
    }

    @Test void smartRefillExpiresAndRespectsStackLimit(){
        SmartRefillTracker tracker=new SmartRefillTracker();
        tracker.recordSuccess("minecraft:stone",0);
        tracker.recordSuccess("minecraft:stone",1);
        assertEquals(8,tracker.nextCount("minecraft:stone",15_000_000_002L,64));
        tracker.recordSuccess("minecraft:slab",2);
        tracker.recordSuccess("minecraft:slab",3);
        assertEquals(16,tracker.nextCount("minecraft:slab",4,16));
    }

    @Test void smartRefillHistoryIsBounded(){
        SmartRefillTracker tracker=new SmartRefillTracker();
        for(int i=0;i<129;i++)tracker.recordSuccess("test:item_"+i,i);
        assertEquals(8,tracker.nextCount("test:item_0",130,64));
        assertEquals(16,tracker.nextCount("test:item_128",131,64));
    }

    @Test void jsonRoundTripAndCorruptionFailClosed(){
        MaterialSourceCatalog catalog=new MaterialSourceCatalog();
        MaterialArea area=MaterialArea.create("A","minecraft:overworld",0,0,0,1,1,1);
        catalog.putArea(area);
        String id=catalog.createGroup("primary",Collections.singletonList(area.id));
        MaterialSourceCatalog decoded=MaterialSourceCatalog.fromJson(catalog.toJson());
        assertEquals(id,decoded.groups().get(0).id);
        assertEquals(area.id,decoded.activeAreas("minecraft:overworld").get(0).id);
        assertThrows(IllegalArgumentException.class,()->decoded.setGroupEnabled(UUID.randomUUID().toString(),true));
        com.google.gson.JsonObject invalid=catalog.toJson();
        invalid.addProperty("format",99);
        assertThrows(IllegalArgumentException.class,()->MaterialSourceCatalog.fromJson(invalid));
    }
    @Test void managerEditsKeepStableIdsAndMemberOrder() throws Exception{
        MaterialSourceCatalog catalog=new MaterialSourceCatalog();
        MaterialArea first=MaterialArea.create("First","minecraft:overworld",1,2,3,5,6,7);
        MaterialArea second=MaterialArea.create("Second","minecraft:overworld",8,2,3,9,6,7);
        catalog.putArea(first);catalog.putArea(second);
        String group=catalog.createGroup("Starter",Arrays.asList(first.id,second.id));
        catalog.putArea(first.withName("Renamed").withVisible(false));
        catalog.putGroup(group,"Reordered",Arrays.asList(second.id,first.id));

        java.nio.file.Path dir=java.nio.file.Files.createTempDirectory("material-manager-");
        try{
            java.nio.file.Path profile=dir.resolve("profile.json");
            catalog.save(profile);
            MaterialSourceCatalog loaded=MaterialSourceCatalog.load(profile);
            assertEquals(group,loaded.groups().get(0).id);
            assertEquals(Arrays.asList(second.id,first.id),loaded.groups().get(0).areaIds);
            assertFalse(loaded.areas().get(0).visible);
            assertEquals(first.id,loaded.areas().get(0).id);
            assertEquals("Renamed",loaded.areas().get(0).name);
            loaded.removeArea(first.id);
            assertEquals(Collections.singletonList(second.id),loaded.groups().get(0).areaIds);
            loaded.removeGroup(group);
            assertTrue(loaded.groups().isEmpty());
            assertEquals(second.id,loaded.activeAreas().get(0).id);
        }finally{
            java.nio.file.Files.deleteIfExists(dir.resolve("profile.json"));
            java.nio.file.Files.deleteIfExists(dir);
        }
    }

    @Test void invalidManagerChangesDoNotSilentlyAlterCatalog(){
        MaterialSourceCatalog c=new MaterialSourceCatalog();
        MaterialArea area=MaterialArea.create("Area","minecraft:overworld",0,0,0,1,1,1);
        c.putArea(area);
        String group=c.createGroup("Group",Collections.singletonList(area.id));
        assertThrows(IllegalArgumentException.class,()->c.putArea(area.withName(" ")));
        assertThrows(IllegalArgumentException.class,()->c.putGroup(group,"bad",
                Collections.singletonList(UUID.randomUUID().toString())));
        assertEquals(area.id,c.areas().get(0).id);
        assertEquals(Collections.singletonList(area.id),c.groups().get(0).areaIds);
    }
    @Test void enabledProfileWireIncludesOnlyEnabledAreasInStableOrder(){
        MaterialSourceCatalog catalog=new MaterialSourceCatalog();
        MaterialArea other=MaterialArea.create("Disabled","minecraft:overworld",0,0,0,1,1,1).withEnabled(false);
        MaterialArea first=MaterialArea.create("First","minecraft:the_nether",-1,0,2,1,3,4);
        MaterialArea second=MaterialArea.create("Second","minecraft:overworld",5,-1,7,6,2,8);
        catalog.putArea(other);catalog.putArea(first);catalog.putArea(second);
        String group=catalog.createGroup("Classified",Arrays.asList(first.id,other.id));
        MaterialSupplyProfileWire.Snapshot encoded=MaterialSupplyProfileWire.encode(catalog);
        assertEquals(MaterialSupplyProfileWire.ENABLED_SET_ID,encoded.activeGroupId);
        assertEquals(2,encoded.regionCount);
        String wire=first.id+",minecraft:the_nether,-1,0,2,1,3,4;"
                +second.id+",minecraft:overworld,5,-1,7,6,2,8";
        assertEquals(wire,encoded.regions);
        catalog.putArea(first.withVisible(false).withName("Renamed"));
        catalog.removeGroup(group);
        assertEquals(encoded.fingerprint(),MaterialSupplyProfileWire.encode(catalog).fingerprint());
        catalog.putArea(first.withEnabled(false));catalog.putArea(second.withEnabled(false));
        assertEquals(MaterialSupplyProfileWire.empty().fingerprint(),MaterialSupplyProfileWire.encode(catalog).fingerprint());
    }

    @Test void legacyMigrationPreservesOnlyPreviouslyActiveRegionsAndTheirOrder(){
        MaterialSourceCatalog catalog=new MaterialSourceCatalog();
        MaterialArea a=MaterialArea.create("A","minecraft:overworld",0,0,0,0,0,0);
        MaterialArea b=MaterialArea.create("B","minecraft:overworld",1,0,0,1,0,0);
        MaterialArea c=MaterialArea.create("C","minecraft:overworld",2,0,0,2,0,0);
        catalog.putArea(a);catalog.putArea(b);catalog.putArea(c);
        String id=catalog.createGroup("Old",Arrays.asList(c.id,a.id));
        com.google.gson.JsonObject old=catalog.toJson();
        old.addProperty("format",1);old.addProperty("activeGroup",id);
        for(com.google.gson.JsonElement e:old.getAsJsonArray("areas"))e.getAsJsonObject().remove("enabled");
        MaterialSourceCatalog migrated=MaterialSourceCatalog.fromJson(old);
        assertEquals(Arrays.asList(c.id,a.id),migrated.activeAreas().stream().map(x->x.id).toList());
        assertEquals(3,migrated.areas().size());
        assertEquals(MaterialSupplyProfileWire.encode(migrated).fingerprint(),
                MaterialSupplyProfileWire.encode(MaterialSourceCatalog.fromJson(migrated.toJson())).fingerprint());
        old.remove("activeGroup");
        assertTrue(MaterialSourceCatalog.fromJson(old).activeAreas().isEmpty());
        com.google.gson.JsonObject invalid=catalog.toJson();
        invalid.getAsJsonArray("areas").get(0).getAsJsonObject().remove("enabled");
        assertThrows(IllegalArgumentException.class,()->MaterialSourceCatalog.fromJson(invalid));
        assertFalse(a.withEnabled(false).withVisible(false).withBounds(0,0,0,1,0,0).enabled);
    }

    @Test void completedTargetSupersedesConsumedInventoryWithoutMaskingUnrelatedChanges(){
        assertTrue(MaterialSupplyRetryPolicy.targetCompleted(true,true));
        assertFalse(MaterialSupplyRetryPolicy.targetCompleted(false,true));
        assertFalse(MaterialSupplyRetryPolicy.targetCompleted(true,false));
        assertFalse(MaterialSupplyRetryPolicy.targetCompleted(false,false));
    }

    @Test void latestDiscreteClickCanRetargetWithoutMutatingFundedWireRequest() throws Exception{
        assertTrue(MaterialSupplyRetryPolicy.retargetForDiscreteClick(true,true,false,false));
        assertFalse(MaterialSupplyRetryPolicy.retargetForDiscreteClick(true,true,true,false));
        assertFalse(MaterialSupplyRetryPolicy.retargetForDiscreteClick(true,true,false,true));
        assertFalse(MaterialSupplyRetryPolicy.retargetForDiscreteClick(false,true,false,false));
        assertFalse(MaterialSupplyRetryPolicy.retargetForDiscreteClick(true,false,false,false));
        String sms=java.nio.file.Files.readString(java.nio.file.Path.of(
                "src/main/java/ddstweak/feature/materialsupply/MaterialSupplySmsClient.java"));
        assertTrue(sms.contains("packet.putLong(\"target_pos\",pendingTargetPos)"));
        assertTrue(sms.contains("retryPlacementTargetPos=pendingPlacementTargetPos"));
    }

    @Test void heldPlacementWaitsUntilTheNativePickerActuallySelectsTheDeliveredItem(){
        assertTrue(MaterialSupplyRetryPolicy.releaseToNative(true));
        assertFalse(MaterialSupplyRetryPolicy.releaseToNative(false));
        assertTrue(MaterialSupplyRetryPolicy.promoteGazeClick(true,false));
        assertFalse(MaterialSupplyRetryPolicy.promoteGazeClick(true,true));
        assertFalse(MaterialSupplyRetryPolicy.promoteGazeClick(false,false));
    }

    @Test void disablingEasyPlaceRetainsOnlyAnUnansweredSend(){
        long now=100L;
        long busyRetry=now+75L;
        long scanRetry=MaterialSupplyRetryPolicy.continuationRetryAt(now,90L,100L);
        assertFalse(MaterialSupplyRetryPolicy.awaitingReply(busyRetry));
        assertFalse(MaterialSupplyRetryPolicy.awaitingReply(scanRetry));
        assertFalse(MaterialSupplyRetryPolicy.awaitingReply(now));
        assertTrue(MaterialSupplyRetryPolicy.awaitingReply(0L));
    }

    @Test void onlyTheOutstandingMaterialIsBlockedUntilDeliveryOrTimeout(){
        assertTrue(MaterialSupplyRetryPolicy.suppressPrinterRequest("stone","stone",100,101));
        assertFalse(MaterialSupplyRetryPolicy.suppressPrinterRequest("stone",null,100,101));
        assertFalse(MaterialSupplyRetryPolicy.suppressPrinterRequest("stone","stone",101,101));
        assertFalse(MaterialSupplyRetryPolicy.suppressPrinterRequest("glass","stone",100,101));
    }

    @Test void printerStopsPollingAtTheSyncDeadline(){
        assertTrue(MaterialSupplyRetryPolicy.waitingForPrinterSync(100,101));
        assertFalse(MaterialSupplyRetryPolicy.waitingForPrinterSync(101,101));
        assertFalse(MaterialSupplyRetryPolicy.waitingForPrinterSync(102,101));
    }

    @Test void singlePrinterRefillUsesLegacyRequestToRespectReservedInventory(){
        assertTrue(MaterialSupplyRetryPolicy.preferLegacySinglePrinterRequest(true,true,true));
        assertFalse(MaterialSupplyRetryPolicy.preferLegacySinglePrinterRequest(true,false,true));
        assertFalse(MaterialSupplyRetryPolicy.preferLegacySinglePrinterRequest(false,true,true));
        assertFalse(MaterialSupplyRetryPolicy.preferLegacySinglePrinterRequest(true,true,false));
    }

    @Test void printerDeliveryIsObservedOnlyAfterInventoryCountActuallyIncreases(){
        assertTrue(MaterialSupplyRetryPolicy.inventoryCountIncreased(16,17));
        assertTrue(MaterialSupplyRetryPolicy.inventoryCountIncreased(0,1));
        assertFalse(MaterialSupplyRetryPolicy.inventoryCountIncreased(16,16));
        assertFalse(MaterialSupplyRetryPolicy.inventoryCountIncreased(17,16));
    }

    @Test void heldPlacementRetargetsOnlyWhenTheNextBlockNeedsTheDeliveredMaterial(){
        assertTrue(MaterialSupplyRetryPolicy.retargetHeldPlacement(true,true));
        assertFalse(MaterialSupplyRetryPolicy.retargetHeldPlacement(false,true));
        assertFalse(MaterialSupplyRetryPolicy.retargetHeldPlacement(true,false));
    }

    @Test void nativeHeldUseWaitsForExistingInventoryMaterialInsteadOfRequestingAnotherStack(){
        assertTrue(MaterialSupplyRetryPolicy.waitForNativeHeldPick(true,false,true));
        assertFalse(MaterialSupplyRetryPolicy.waitForNativeHeldPick(true,true,true));
        assertFalse(MaterialSupplyRetryPolicy.waitForNativeHeldPick(false,false,true));
        assertFalse(MaterialSupplyRetryPolicy.waitForNativeHeldPick(true,false,false));
    }

    @Test void gazeUsesNativeEasyPlaceReachInsteadOfHardcodedThreeBlocks(){
        assertEquals(4.5,MaterialSupplyRetryPolicy.validGazeReach(4.5,3.0));
        assertEquals(5.5,MaterialSupplyRetryPolicy.validGazeReach(5.5,3.0));
        assertEquals(12.0,MaterialSupplyRetryPolicy.validGazeReach(12.0,3.0));
        assertEquals(3.0,MaterialSupplyRetryPolicy.validGazeReach(Double.NaN,3.0));
        assertEquals(3.0,MaterialSupplyRetryPolicy.validGazeReach(Double.POSITIVE_INFINITY,3.0));
        assertEquals(3.0,MaterialSupplyRetryPolicy.validGazeReach(-1.0,3.0));
    }

    @Test void confirmedServerNoGrantNeverBecomesAnotherPlacementRetry(){
        assertTrue(MaterialSupplyRetryPolicy.noWithdrawalNeeded("already_placed"));
        assertTrue(MaterialSupplyRetryPolicy.noWithdrawalNeeded("already_available"));
        assertFalse(MaterialSupplyRetryPolicy.noWithdrawalNeeded("moved"));
        assertFalse(MaterialSupplyRetryPolicy.noWithdrawalNeeded("busy"));
        assertFalse(MaterialSupplyRetryPolicy.noWithdrawalNeeded("continue"));
        assertFalse(MaterialSupplyRetryPolicy.noWithdrawalNeeded(null));
    }

    @Test void recentlyHandledTargetCannotTriggerAnExtraGazeWithdrawal(){
        assertFalse(MaterialSupplyRetryPolicy.shouldPrefetchPosition(true,false,false));
        assertFalse(MaterialSupplyRetryPolicy.shouldPrefetchPosition(false,true,false));
        assertFalse(MaterialSupplyRetryPolicy.shouldPrefetchPosition(false,false,true));
        assertTrue(MaterialSupplyRetryPolicy.shouldPrefetchPosition(false,false,false));
    }

    @Test void nativeHeldGazeStartsImmediatelyWhilePassiveAimRequiresStability(){
        assertTrue(MaterialSupplyRetryPolicy.gazeReady(1,true));
        assertTrue(MaterialSupplyRetryPolicy.gazeReady(2,true));
        assertFalse(MaterialSupplyRetryPolicy.gazeReady(0,false));
        assertFalse(MaterialSupplyRetryPolicy.gazeReady(1,false));
        assertTrue(MaterialSupplyRetryPolicy.gazeReady(2,false));
    }

    @Test void continuationWaitAccountsForElapsedNetworkTime(){
        assertEquals(1100,MaterialSupplyRetryPolicy.continuationRetryAt(1030,1000,100));
        assertEquals(1180,MaterialSupplyRetryPolicy.continuationRetryAt(1180,1000,100));
        assertEquals(1100,MaterialSupplyRetryPolicy.continuationRetryAt(1100,1000,100));
    }

    @Test void differentHeldMaterialMustNotSuppressGazePrefetch(){
        assertTrue(MaterialSupplyRetryPolicy.keepGazeReservation(true,true,true));
        assertFalse(MaterialSupplyRetryPolicy.keepGazeReservation(true,false,true));
        assertFalse(MaterialSupplyRetryPolicy.keepGazeReservation(true,true,false));
        assertFalse(MaterialSupplyRetryPolicy.keepGazeReservation(false,true,true));
        assertFalse(MaterialSupplyRetryPolicy.shouldGazePrefetch(true,true,true,false,false));
        assertTrue(MaterialSupplyRetryPolicy.shouldGazePrefetch(true,true,false,false,false));
    }

    @Test void gazePrefetchOnlyRunsWithOneUnreservedMissingItem(){
        assertTrue(MaterialSupplyRetryPolicy.shouldGazePrefetch(true,true,false,false,false));
        assertFalse(MaterialSupplyRetryPolicy.shouldGazePrefetch(false,true,false,false,false));
        assertFalse(MaterialSupplyRetryPolicy.shouldGazePrefetch(true,false,false,false,false));
        assertFalse(MaterialSupplyRetryPolicy.shouldGazePrefetch(true,true,true,false,false));
        assertFalse(MaterialSupplyRetryPolicy.shouldGazePrefetch(true,true,false,true,false));
        assertFalse(MaterialSupplyRetryPolicy.shouldGazePrefetch(true,true,false,false,true));
    }

    @Test void v2SingleStillRequestsExactlyOneItem(){
        assertEquals(1,MaterialSupplyRetryPolicy.requestCount(true,64));
        assertEquals(1,MaterialSupplyRetryPolicy.requestCount(true,1));
        assertEquals(8,MaterialSupplyRetryPolicy.requestCount(false,8));
        assertEquals(64,MaterialSupplyRetryPolicy.requestCount(false,64));
    }

    @Test void unhookedEasyPlaceRetryIsBounded(){
        assertTrue(MaterialSupplyRetryPolicy.retryWithoutHook(true,false,1,3,100,101));
        assertTrue(MaterialSupplyRetryPolicy.retryWithoutHook(true,false,2,3,100,101));
        assertFalse(MaterialSupplyRetryPolicy.retryWithoutHook(true,false,3,3,100,101));
        assertFalse(MaterialSupplyRetryPolicy.retryWithoutHook(true,true,1,3,100,101));
        assertFalse(MaterialSupplyRetryPolicy.retryWithoutHook(false,false,1,3,100,101));
        assertFalse(MaterialSupplyRetryPolicy.retryWithoutHook(true,false,1,3,101,101));
    }

    @Test void inventoryHandSyncRetryIsBoundedAndNeverReissuesStock(){
        assertTrue(MaterialSupplyRetryPolicy.waitForHand(true,true,true,false,100,101));
        assertTrue(MaterialSupplyRetryPolicy.waitForHand(true,false,false,true,100,101));
        assertFalse(MaterialSupplyRetryPolicy.waitForHand(true,true,true,false,101,101));
        assertFalse(MaterialSupplyRetryPolicy.waitForHand(true,false,false,false,100,101));
        assertFalse(MaterialSupplyRetryPolicy.waitForHand(false,true,true,true,100,101));
        assertFalse(MaterialSupplyRetryPolicy.waitForHand(true,true,false,true,100,101));
    }

    @Test void filtersAreIndependentAndFailClosed(){
        assertFalse(SchematicSupplyFilter.allows("minecraft:diamond_pickaxe",true,1,false,false,
                SchematicSupplyFilterMode.WHITELIST,Collections.singletonList("minecraft:diamond_pickaxe")));
        assertFalse(SchematicSupplyFilter.allows("minecraft:stone",false,64,false,false,
                SchematicSupplyFilterMode.WHITELIST,Collections.emptyList()));
        assertTrue(SchematicSupplyFilter.allows("minecraft:stone",false,64,false,false,
                SchematicSupplyFilterMode.BLACKLIST,Collections.emptyList()));
        assertFalse(SchematicSupplyFilter.allows("minecraft:stone",false,64,false,false,
                SchematicSupplyFilterMode.BLACKLIST,Collections.singletonList("minecraft:stone")));
    }

    @Test void schematicSupplyRequiresEasyPlaceButPrinterRefillRemainsIndependent(){
        assertFalse(MaterialSupplyRetryPolicy.shouldContinueSchematicSupply(true,false,false));
        assertTrue(MaterialSupplyRetryPolicy.shouldContinueSchematicSupply(true,false,true));
        assertTrue(MaterialSupplyRetryPolicy.shouldContinueSchematicSupply(true,true,false));
    }

    @Test void masterSwitchStopsBothPrinterAndSchematicWork(){
        assertFalse(MaterialSupplyRetryPolicy.shouldContinueSchematicSupply(false,false,true));
        assertFalse(MaterialSupplyRetryPolicy.shouldContinueSchematicSupply(false,true,false));
        assertFalse(MaterialSupplyRetryPolicy.shouldContinueSchematicSupply(false,true,true));
    }

    @Test void movingReservedItemsBetweenSlotsDoesNotReleaseThePrinterSyncGuard(){
        int reserve=4;
        assertTrue(MaterialSupplyRetryPolicy.shouldRequestPrinterShortage(
                "MATERIAL_UNAVAILABLE","reserve_limit",false,true));
        assertFalse(MaterialSupplyRetryPolicy.inventoryCountIncreased(reserve,reserve));
        assertTrue(MaterialSupplyRetryPolicy.inventoryCountIncreased(reserve,reserve+1));
    }

}
