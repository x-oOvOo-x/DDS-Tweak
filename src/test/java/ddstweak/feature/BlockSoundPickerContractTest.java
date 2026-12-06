package ddstweak.feature;

import org.junit.jupiter.api.Test;
import java.nio.file.Files;
import java.nio.file.Path;
import static org.junit.jupiter.api.Assertions.*;

final class BlockSoundPickerContractTest {
    private static String source(String path) throws Exception {
        return Files.readString(Path.of(path));
    }

    @Test void soundFiltersSelectExactBlockRegistryIds() throws Exception {
        String bindings = source("src/main/java/ddstweak/gui/itempicker/ItemPickerConfigBindings.java");
        String kinds = source("src/main/java/ddstweak/gui/itempicker/ItemPickerKind.java");
        String config = source("src/main/java/ddstweak/config/Configs.java");
        String mixin = source("src/main/java/ddstweak/mixin/feature/dropconfirmation/DropConfirmStringListButtonMixin.java");

        assertTrue(kinds.contains("BLOCK_REGISTRY"));
        for (String type : new String[]{"BLACKLIST", "WHITELIST"}) {
            assertTrue(bindings.contains("Configs.Visual.BLOCK_SOUND_BLOCK_" + type + ", ItemPickerKind.BLOCK_REGISTRY"), type);
            assertTrue(config.contains("BLOCK_SOUND_BLOCK_" + type + "=MalilibCompat.stringList("), type);
        }
        assertTrue(bindings.contains("Configs.Visual.REDSTONE_INSPECTOR_INCLUDE, ItemPickerKind.BLOCK_REGISTRY"));
        assertTrue(bindings.contains("Configs.Visual.REDSTONE_INSPECTOR_EXCLUDE, ItemPickerKind.BLOCK_REGISTRY"));
        assertFalse(bindings.contains("Configs.Visual.BLOCK_SOUND_WHITELIST, ItemPickerKind.SOUND"));
        assertFalse(bindings.contains("Configs.Visual.BLOCK_SOUND_BLACKLIST, ItemPickerKind.SOUND"));
        assertTrue(mixin.contains("ItemPickerConfigBindings.open(GuiUtils.getCurrentScreen(),config)"));
    }

    @Test void registryPickerIncludesItemlessBlocksAndPersistsExactIds() throws Exception {
        String picker = source("src/main/java/ddstweak/feature/dropconfirmation/DropConfirmationItemScreen.java");

        assertTrue(picker.contains("if(kind==ItemPickerKind.BLOCK||kind==ItemPickerKind.BLOCK_REGISTRY)return item instanceof BlockItem;"));
        assertTrue(picker.contains("if((kind==ItemPickerKind.BLOCK||kind==ItemPickerKind.BLOCK_REGISTRY)&&item instanceof BlockItem)"));
        assertTrue(picker.contains("BuiltInRegistries.BLOCK.getKey(((BlockItem)item).getBlock()).toString()"));
        assertTrue(picker.contains("for(Block block:BuiltInRegistries.BLOCK)"));
        assertTrue(picker.contains("itemlessBlockIcons.put(id,id.equals(\"minecraft:tripwire\")?Items.TRIPWIRE_HOOK:Items.BARRIER)"));
        assertTrue(picker.contains("if(kind==ItemPickerKind.BLOCK_REGISTRY&&(searching||active.isAll()))"));
        assertTrue(picker.contains("String id=filteredItemlessBlocks.get(i-filtered.size())"));
        assertTrue(picker.contains("if(kind==ItemPickerKind.BLOCK_REGISTRY){"));
        assertTrue(picker.contains("if(id!=null){toggleId(id);refresh();return true;}"));
        assertTrue(picker.contains("if(icon!=null)stack=ItemRegistryCompat.stack(icon)"));
        assertTrue(picker.contains("if(target!=null)new Configs().save()"));
        assertTrue(picker.contains("setMultiValues(next)"));
    }

    @Test void registryPickerRejectsUnknownIdsAndTagsWithoutBreakingBlockTags() throws Exception {
        String picker = source("src/main/java/ddstweak/feature/dropconfirmation/DropConfirmationItemScreen.java");

        assertTrue(picker.contains("if(searchField==null||!searchField.isFocused())return false;"));
        assertTrue(picker.contains("if(kind!=ItemPickerKind.BLOCK&&kind!=ItemPickerKind.BLOCK_REGISTRY&&kind!=ItemPickerKind.SOUND)return false;"));
        assertTrue(picker.contains("if(kind==ItemPickerKind.BLOCK_REGISTRY&&value.startsWith(\"#\"))return false;"));
        assertTrue(picker.contains("if(kind==ItemPickerKind.BLOCK_REGISTRY&&!byId.containsKey(id)&&!itemlessBlockIcons.containsKey(id))return false;"));
        assertTrue(picker.contains("if(!validRawId(id))return false;"));
        assertTrue(picker.contains("if(!next.contains(value)){next.add(value);setMultiValues(next);}"));
    }
}
