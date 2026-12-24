package ddstweak.integration.dds;

import ddstweak.integration.dds.fakeplayer.client.DdsBuiltinResourcePackCompat;
import ddstweak.feature.shulkerrestock.ShulkerRestockClientNetwork;
//#if MC >= 12111
import ddstweak.feature.materialsupply.MaterialSupplyProfileClient;
import ddstweak.feature.materialsupply.MaterialSupplySmsClient;
import ddstweak.integration.dds.schematicinventory.InventoryQueryClient;
import ddstweak.integration.dds.schematicinventory.SchematicInventoryData;
//#endif
import ddstweak.integration.dds.undoredo.DdsUndoRedoClientNetwork;
import ddstweak.integration.dds.qca.DdsQcaClientNetwork;
import ddstweak.integration.dds.fakeplayer.DdsFakePlayerIdentityClient;
//#if MC >= 12111
import ddstweak.integration.dds.fakeplayerdistance.FakePlayerDistanceClient;
//#endif
import ddstweak.integration.dds.fakeplayer.DdsFakePlayerClientNetwork;
import ddstweak.integration.org.playerinventory.OrgFakePlayerIdentityClient;
import ddstweak.network.ownership.DdsLocalOwnershipResolver;
import ddstweak.network.ownership.DdsLocalOwnershipDecision;
import ddstweak.network.DdsClientNetwork;
import ddstweak.network.DdsClientSessionHooks;
import ddstweak.playerinventory.PlayerInventorySessionState;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;

/**
 * Registers DDS protocol slices that still require a DDS server. Player-inventory UI is intentionally not one of them.
 * 在基础初始化后注册 DDS 专用客户端集成。
 */
public final class DdsIntegrationBootstrap {
    private static boolean initialized;
    private DdsIntegrationBootstrap(){}
    public static synchronized void initialize(){
        if(initialized)return;
        PlayerInventorySessionState.initialize();
        DdsBuiltinResourcePackCompat.register();
        ShulkerRestockClientNetwork.initialize();
        //#if MC >= 12111
        MaterialSupplyProfileClient.initialize();
        SchematicInventoryData.initialize();
        MaterialSupplySmsClient.initialize();
        InventoryQueryClient.initialize();
        //#endif
        DdsFakePlayerIdentityClient.initialize();
        //#if MC >= 12111
        FakePlayerDistanceClient.initialize();
        //#endif
        OrgFakePlayerIdentityClient.initialize();
        DdsLocalOwnershipDecision ownership=DdsLocalOwnershipResolver.current();
        if(ownership.tweakOwnsFeatureClient()){
            DdsFakePlayerClientNetwork.initializeExtension();
            DdsQcaClientNetwork.initialize();
            DdsUndoRedoClientNetwork.initialize();
        }else{
            //#if MC >= 11904
            // CDA still owns the legacy QCA/Undo client, but does not implement
            // feature-client protocol on legacy ownership paths. Register only the
            // negotiated Extension sidecar, not duplicate QCA/Undo packet handlers.
            if(ownership==DdsLocalOwnershipDecision.LEGACY_COMPAT){
                DdsFakePlayerClientNetwork.initializeExtension();
                DdsClientSessionHooks.registerResetHook(DdsQcaClientNetwork::resetSession);
            }
            //#endif
        }
        ClientTickEvents.END_CLIENT_TICK.register(client->{
            DdsClientNetwork.onClientTick();
            //#if MC >= 12111
            FakePlayerDistanceClient.onClientTick();
            //#endif
            ShulkerRestockClientNetwork.onClientTick();
            //#if MC >= 12111
            MaterialSupplyProfileClient.onClientTick();
            MaterialSupplySmsClient.onClientTick();
            InventoryQueryClient.onClientTick();
            SchematicInventoryData.onClientTick(client);
            //#endif
            DdsFakePlayerClientNetwork.onClientTick();
            DdsQcaClientNetwork.onClientTick();
        });
        initialized=true;
    }
}
