package ddstweak.feature.cameraplayerselector;

import com.google.gson.JsonObject;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class CameraCommandProfileInheritanceTest {
    @Test void unmodifiedServerKeysFollowChangingGlobalDefaults(){
        JsonObject defaults=new JsonObject();
        defaults.addProperty("playerFollow","/c follow {player}");
        JsonObject local=new JsonObject();
        local.addProperty("playerTeleport","/tp {player}");

        CameraCommandProfile first=CameraCommandProfileStore.merge(defaults,local);
        assertEquals("/c follow {player}",first.get(CameraCommandProfile.Action.PLAYER_FOLLOW));
        assertFalse(first.overrides(CameraCommandProfile.Action.PLAYER_FOLLOW));

        defaults.addProperty("playerFollow","/follow {player}");
        CameraCommandProfile next=CameraCommandProfileStore.merge(defaults,
                CameraCommandProfileStore.serializeOverrides(first));
        assertEquals("/follow {player}",next.get(CameraCommandProfile.Action.PLAYER_FOLLOW));
        assertEquals("/tp {player}",next.get(CameraCommandProfile.Action.PLAYER_TP));
    }

    @Test void legacyAutoMigratesLazilyWithoutPinningNewCrossServerField(){
        CameraCommandProfile.Action direct=CameraCommandProfile.Action.PLAYER_DIRECT_TP;
        CameraCommandProfile.Action cross=CameraCommandProfile.Action.PLAYER_CROSS_SERVER_TP;
        JsonObject global=new JsonObject();
        global.addProperty(direct.key,"auto");
        JsonObject local=new JsonObject();
        CameraCommandProfile inherited=CameraCommandProfileStore.merge(global,local);
        assertEquals("/tp {player}",inherited.get(direct));
        assertFalse(inherited.overrides(direct));
        assertEquals("/xtp {player}",inherited.get(cross));
        assertFalse(inherited.overrides(cross));
        local.addProperty(direct.key,"auto");
        CameraCommandProfile migrated=CameraCommandProfileStore.merge(global,local);
        assertTrue(migrated.overrides(direct));
        assertEquals("/tp {player}",CameraCommandProfileStore.serializeOverrides(migrated).get(direct.key).getAsString());
        assertFalse(CameraCommandProfileStore.serializeOverrides(migrated).has(cross.key));
        assertEquals("auto",local.get(direct.key).getAsString()); // Input data is not rewritten on load.
    }

    @Test void explicitLegacyTemplatesAndEmptyOverridesArePreserved(){
        CameraCommandProfile.Action direct=CameraCommandProfile.Action.PLAYER_DIRECT_TP;
        CameraCommandProfile.Action cross=CameraCommandProfile.Action.PLAYER_CROSS_SERVER_TP;
        JsonObject global=new JsonObject();
        global.addProperty(direct.key,"/tp {player}");
        global.addProperty(cross.key,"/custom {player}");
        JsonObject local=new JsonObject();
        for(String value:new String[]{"/tp {player}","/xtp {player}","!!tp {player}",""}){
            local.addProperty(direct.key,value);
            CameraCommandProfile profile=CameraCommandProfileStore.merge(global,local);
            assertTrue(profile.overrides(direct));
            assertEquals(value,profile.get(direct));
            assertEquals("/custom {player}",profile.get(cross));
            assertFalse(profile.overrides(cross));
        }
        local.addProperty(cross.key,"");
        CameraCommandProfile profile=CameraCommandProfileStore.merge(global,local);
        assertTrue(profile.overrides(cross));
        assertNull(profile.renderPlayer(cross,"Steve"));
        profile.restore(cross,CameraCommandProfileStore.merge(global,null));
        assertFalse(profile.overrides(cross));
        assertEquals("/custom {player}",profile.get(cross));
    }

    @Test void explicitEmptyStringDisablesInsteadOfInheriting(){
        JsonObject global=new JsonObject();
        global.addProperty("playerFollow","/c follow {player}");
        JsonObject local=new JsonObject();
        local.addProperty("playerFollow","");
        CameraCommandProfile merged=CameraCommandProfileStore.merge(global,local);
        assertTrue(merged.overrides(CameraCommandProfile.Action.PLAYER_FOLLOW));
        assertEquals("",merged.get(CameraCommandProfile.Action.PLAYER_FOLLOW));
        assertEquals("",CameraCommandProfileStore.serializeOverrides(merged).get("playerFollow").getAsString());
        merged.restore(CameraCommandProfile.Action.PLAYER_FOLLOW,
                CameraCommandProfileStore.merge(global,null));
        assertFalse(merged.overrides(CameraCommandProfile.Action.PLAYER_FOLLOW));
        assertFalse(CameraCommandProfileStore.serializeOverrides(merged).has("playerFollow"));
    }

    @Test void legacyFullSnapshotNeverInfersMissingOverridesFromEqualValues(){
        JsonObject global=new JsonObject();
        JsonObject oldServer=new JsonObject();
        CameraCommandProfile defaults=new CameraCommandProfile();
        global.addProperty("spectatorControlMode","TOGGLE");
        oldServer.addProperty("spectatorControlMode","TOGGLE");
        for(CameraCommandProfile.Action action:CameraCommandProfile.Action.values()){
            global.addProperty(action.key,defaults.get(action));
            oldServer.addProperty(action.key,defaults.get(action));
        }
        CameraCommandProfile merged=CameraCommandProfileStore.merge(global,oldServer);
        assertTrue(merged.overridesMode());
        for(CameraCommandProfile.Action action:CameraCommandProfile.Action.values())
            assertTrue(merged.overrides(action));
        assertEquals(oldServer,CameraCommandProfileStore.serializeOverrides(merged));
    }

    @Test void serverIdentityMustNotDisappearOrChangeBeforeSaving(){
        assertDoesNotThrow(()->CameraCommandProfileStore.requireServerIdentity("server:alpha","server:alpha"));
        assertThrows(IllegalStateException.class,
                ()->CameraCommandProfileStore.requireServerIdentity("server:alpha",""));
        assertThrows(IllegalStateException.class,
                ()->CameraCommandProfileStore.requireServerIdentity("server:alpha","server:beta"));
        assertThrows(IllegalStateException.class,
                ()->CameraCommandProfileStore.requireServerIdentity("","server:alpha"));
    }

    @Test void restoringModeDoesNotChangeUnrelatedFields(){
        CameraCommandProfile profile=new CameraCommandProfile();
        CameraCommandProfile global=new CameraCommandProfile();
        profile.set(CameraCommandProfile.Action.PLAYER_TP,"/tp {player}");
        profile.setMode(CameraCommandProfile.Mode.SEPARATE);
        profile.restoreMode(global);
        assertFalse(profile.overridesMode());
        assertTrue(profile.overrides(CameraCommandProfile.Action.PLAYER_TP));
    }
}
