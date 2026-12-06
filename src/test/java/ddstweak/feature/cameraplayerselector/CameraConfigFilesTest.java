package ddstweak.feature.cameraplayerselector;

import com.google.gson.JsonObject;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

final class CameraConfigFilesTest {
    @TempDir Path directory;

    @Test void existingBrokenJsonIsNeverOverwritten() throws Exception {
        Path path=directory.resolve("quick.json");
        Files.writeString(path,"{broken");
        assertThrows(IllegalStateException.class,()->CameraConfigFiles.read(path));
        assertThrows(IllegalStateException.class,()->CameraConfigFiles.write(path,new JsonObject()));
        assertEquals("{broken",Files.readString(path));
    }

    @Test void replacementKeepsPreviousGoodVersionAsBackup() {
        Path path=directory.resolve("quick.json");
        JsonObject first=new JsonObject();
        first.addProperty("value",1);
        CameraConfigFiles.write(path,first);
        JsonObject second=new JsonObject();
        second.addProperty("value",2);
        CameraConfigFiles.write(path,second);
        assertEquals(2,CameraConfigFiles.read(path).get("value").getAsInt());
        assertEquals(1,CameraConfigFiles.read(path.resolveSibling("quick.json.bak")).get("value").getAsInt());
    }

    @Test void compactLegacyJsonRemainsReadableWithoutBeingRewritten() throws Exception {
        Path path=directory.resolve("profiles.json");
        String compact="{\"schema\":2,\"global\":{\"playerDirectTeleport\":\"auto\"}}";
        Files.writeString(path,compact);

        JsonObject loaded=CameraConfigFiles.read(path);

        assertEquals("auto",loaded.getAsJsonObject("global").get("playerDirectTeleport").getAsString());
        assertEquals(compact,Files.readString(path));
    }

    @Test void writesReadableIndentedUtf8JsonAndPreservesItsContents() throws Exception {
        Path path=directory.resolve("profiles.json");
        JsonObject world=new JsonObject();
        world.addProperty("name","新的世界");
        world.addProperty("command","/xtp {player}");
        JsonObject servers=new JsonObject();
        servers.add("world-folder:新的世界",world);
        JsonObject root=new JsonObject();
        root.add("servers",servers);

        CameraConfigFiles.write(path,root);

        String written=Files.readString(path);
        assertTrue(written.contains("  \"servers\""));
        assertTrue(written.contains("新的世界"));
        assertEquals(root,CameraConfigFiles.read(path));
    }

    @Test void rootTypeCannotBeReset() throws Exception {
        Path path=directory.resolve("quick.json");
        Files.writeString(path,"[]");
        assertThrows(IllegalStateException.class,()->CameraConfigFiles.write(path,new JsonObject()));
        assertEquals("[]",Files.readString(path));
    }
}
