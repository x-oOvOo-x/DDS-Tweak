package ddstweak.feature.carpetrules;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.MinecraftServer;
//#if MC >= 11601
import net.minecraft.world.level.storage.LevelResource;
//#endif
import java.io.File;
import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Read-only integrated-world persisted rules, including Org's separate JSON storage.
 * 只读获取单人存档默认规则，按真实规则归属区分存储来源。
 * Remote servers never expose their files here; unreadable rules remain unknown.
 */
final class CarpetRuleDefaultConfig {
    private static final int MAX_BYTES=256*1024;
    private CarpetRuleDefaultConfig(){}

    static final class ReadResult {
        private final Map<CarpetRuleCatalog.RuleKey,String> values;
        private final Set<CarpetRuleCatalog.RuleKey> rules;
        private final Set<CarpetRuleCatalog.RuleKey> knownRules;
        private final boolean known;

        ReadResult(Map<CarpetRuleCatalog.RuleKey,String> values,
                   Set<CarpetRuleCatalog.RuleKey> knownRules,boolean known){
            this.values=Collections.unmodifiableMap(new HashMap<>(values));
            this.rules=Collections.unmodifiableSet(new HashSet<>(values.keySet()));
            this.knownRules=Collections.unmodifiableSet(new HashSet<>(knownRules));
            this.known=known;
        }
        Map<CarpetRuleCatalog.RuleKey,String> values(){return values;}
        Set<CarpetRuleCatalog.RuleKey> rules(){return rules;}
        Set<CarpetRuleCatalog.RuleKey> knownRules(){return knownRules;}
        boolean known(){return known;}
    }

    static ReadResult readWorld(MinecraftServer server,
                                List<CarpetRuleCatalog.RemoteRule> registered,
                                Map<CarpetRuleCatalog.RuleKey,String> owners){
        try{
            Path world=null;
            // Use the modern mapped path, or ask legacy Carpet where it reads its config.
            // 旧版通过 Carpet 自身的配置文件定位逻辑获取存档目录，避免映射名称差异。
            //#if MC >= 11601
            world=server.getWorldPath(LevelResource.ROOT);
            //#else
            //$$ world=legacyWorldDirectory();
            //#endif
            if(world==null)return unknown();
            Path defaults=FabricLoader.getInstance().getConfigDir().resolve("carpet");
            String orgVersion=FabricLoader.getInstance().getModContainer("carpet-org-addition")
                    .map(mod->mod.getMetadata().getVersion().getFriendlyString()).orElse("");
            return readManagers(world,defaults,registered,owners,orgVersion);
        }catch(RuntimeException ex){
            return unknown();
        }
    }


    /**
     * Resolve the exact save directory used by Carpet 1.14/1.15 itself.
     * 通过旧版 Carpet 的 SettingsManager.getFile() 定位配置文件，不依赖旧版 MinecraftServer 映射。
     */
    private static Path legacyWorldDirectory(){
        try{
            Class<?> carpet=Class.forName("carpet.CarpetServer");
            return managerConfigDirectory(carpet.getField("settingsManager").get(null));
        }catch(ReflectiveOperationException|LinkageError|RuntimeException ignored){
            return null;
        }
    }

    /** Also tested with a manager exposing a private getFile() method. */
    static Path managerConfigDirectory(Object manager){
        if(manager==null)return null;
        for(Class<?> type=manager.getClass();type!=null;type=type.getSuperclass()){
            try{
                Method method=type.getDeclaredMethod("getFile");
                method.setAccessible(true);
                Object file=method.invoke(manager);
                return file instanceof File?((File)file).toPath().getParent():null;
            }catch(NoSuchMethodException ignored){
                // Look for the method in a parent implementation.
            }catch(ReflectiveOperationException|RuntimeException ignored){
                return null;
            }
        }
        return null;
    }

    /** Scan only managers actually registered by Carpet on the integrated server. */
    static ReadResult readManagers(Path world,Path fallbackDir,
                                   List<CarpetRuleCatalog.RemoteRule> registered){
        return readManagers(world,fallbackDir,registered,Collections.emptyMap(),"");
    }

    static ReadResult readManagers(Path world,Path fallbackDir,
                                   List<CarpetRuleCatalog.RemoteRule> registered,
                                   Map<CarpetRuleCatalog.RuleKey,String> owners,String orgVersion){
        Path orgPath=null;
        int orgSchema=4;
        if("1.47.0".equals(orgVersion)){
            orgPath=world.resolve("config/carpet-org-addition/rules.json");
            orgSchema=5;
        }else if("1.46.0".equals(orgVersion)){
            orgPath=world.resolve("config/carpet-org-addition/rules.json");
        }else if("1.45.1".equals(orgVersion)||"1.41.5".equals(orgVersion)){
            orgPath=world.resolve("carpetorgaddition/config.json");
        }
        // Org shares Carpet's manager but not its persistence; unknown Org formats stay unknown.
        // Org 与 Carpet 共用管理器但独立存储；未知 Org 格式保持未知。
        List<CarpetRuleCatalog.RemoteRule> standard=new ArrayList<>(),org=new ArrayList<>();
        for(CarpetRuleCatalog.RemoteRule rule:registered){
            if("carpet-org-addition".equals(owners.get(rule.key())))org.add(rule);
            else standard.add(rule);
        }
        Set<String> managers=new HashSet<>();
        for(CarpetRuleCatalog.RemoteRule rule:standard)managers.add(rule.key().manager());
        Set<CarpetRuleCatalog.RuleKey> known=new HashSet<>();
        Map<CarpetRuleCatalog.RuleKey,String> values=new HashMap<>();
        for(String manager:managers){
            // Identifiers are file basenames, not arbitrary filesystem paths.
            if(!manager.matches("[A-Za-z0-9_.-]{1,128}"))continue;
            Path local=world.resolve(manager+".conf");
            Path fallback=fallbackDir.resolve("default_"+manager+".conf");
            try{
                // Files.exists() alone also returns false on unknown access state.
                if(!Files.exists(local)&&!Files.notExists(local))continue;
                Path source=Files.exists(local)?local:fallback;
                ReadResult result=readManager(source,standard,manager);
                if(result.known()){
                    known.addAll(result.knownRules());
                    values.putAll(result.values());
                }
            }catch(SecurityException ignored){
                // Unknown is safer than asserting that this manager has no defaults.
            }
        }
        if(orgPath!=null&&!org.isEmpty()){
            ReadResult result=readOrg(orgPath,orgSchema,org);
            known.addAll(result.knownRules());
            values.putAll(result.values());
        }
        return new ReadResult(values,known,known.size()==registered.size());
    }

    private static ReadResult readOrg(Path config,int schema,List<CarpetRuleCatalog.RemoteRule> registered){
        try{
            if(!Files.isRegularFile(config)||Files.size(config)>MAX_BYTES)return unknown();
            try(java.io.Reader reader=Files.newBufferedReader(config,StandardCharsets.UTF_8)){
                JsonObject root=new JsonParser().parse(reader).getAsJsonObject();
                if(root.get("data_version").getAsInt()!=schema)return unknown();
                JsonObject entries=root.getAsJsonObject("rules");
                Map<CarpetRuleCatalog.RuleKey,String> values=new HashMap<>();
                Set<CarpetRuleCatalog.RuleKey> known=new HashSet<>();
                for(CarpetRuleCatalog.RemoteRule rule:registered){
                    JsonElement entry=entries.get(rule.key().name());
                    if(entry!=null){
                        if(!entry.isJsonPrimitive()||!entry.getAsJsonPrimitive().isString())continue;
                        values.put(rule.key(),entry.getAsString());
                    }
                    known.add(rule.key());
                }
                return new ReadResult(values,known,known.size()==registered.size());
            }
        }catch(IOException|RuntimeException ex){
            return unknown();
        }
    }

    /** Kept for callers and tests covering the core Carpet config. */
    static ReadResult read(Path config,List<CarpetRuleCatalog.RemoteRule> registered){
        return readManager(config,registered,"carpet");
    }

    private static ReadResult readManager(Path config,
                    List<CarpetRuleCatalog.RemoteRule> registered,String manager){
        try{
            if(Files.notExists(config))
                return parseManager(Collections.emptyList(),registered,manager);
            if(!Files.isRegularFile(config)||Files.size(config)>MAX_BYTES)return unknown();
            return parseManager(Files.readAllLines(config,StandardCharsets.UTF_8),
                    registered,manager);
        }catch(IOException|SecurityException ex){
            return unknown();
        }
    }

    static ReadResult parse(List<String> lines,List<CarpetRuleCatalog.RemoteRule> registered){
        return parseManager(lines,registered,"carpet");
    }

    /** Parse with the same split/comment/duplicate semantics as Carpet's config reader. */
    private static ReadResult parseManager(List<String> lines,
                    List<CarpetRuleCatalog.RemoteRule> registered,String manager){
        Set<CarpetRuleCatalog.RuleKey> available=new HashSet<>();
        for(CarpetRuleCatalog.RemoteRule rule:registered)
            if(manager.equals(rule.key().manager()))available.add(rule.key());
        Map<CarpetRuleCatalog.RuleKey,String> values=new HashMap<>();
        for(String raw:lines){
            String line=raw.replaceAll("[\\r\\n]","");
            if("locked".equalsIgnoreCase(line))continue;
            String[] fields=line.split("\\s+",2);
            if(fields.length<2||(values.isEmpty()&&fields[0].startsWith("#"))
                    ||fields[1].startsWith("#"))continue;
            CarpetRuleCatalog.RuleKey key;
            try{key=new CarpetRuleCatalog.RuleKey(manager,fields[0]);}
            catch(IllegalArgumentException ex){continue;}
            if(available.contains(key))values.put(key,fields[1]);
        }
        return new ReadResult(values,available,true);
    }

    private static ReadResult unknown(){
        return new ReadResult(Collections.emptyMap(),Collections.emptySet(),false);
    }
}
