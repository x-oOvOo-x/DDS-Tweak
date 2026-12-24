package ddstweak.feature.materialsupply;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import ddstweak.config.DdsTweakJsonFiles;
import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Per-profile local area/group catalog. Callers must select a player-and-server-scoped path.
 * 按玩家和服务器独立保存区域/来源组；调用方负责隔离配置路径。
 */
public final class MaterialSourceCatalog {
    public static final int FORMAT=2,MAX_AREAS=32,MAX_GROUPS=16;
    private final Map<String,MaterialArea> areas=new LinkedHashMap<>();
    private final Map<String,SourceGroup> groups=new LinkedHashMap<>();


    public static final class SourceGroup {
        public final String id,name;
        public final List<String> areaIds;
        private SourceGroup(String id,String name,List<String> areaIds){
            if(id==null||!validUuid(id)||name==null||name.trim().isEmpty()||name.length()>64)
                throw new IllegalArgumentException("Invalid source group");
            this.id=id;this.name=name;
            if(areaIds==null||areaIds.size()>MAX_AREAS||new LinkedHashSet<>(areaIds).size()!=areaIds.size())
                throw new IllegalArgumentException("Invalid group members");
            this.areaIds=Collections.unmodifiableList(new ArrayList<>(areaIds));
        }
    }

    public List<MaterialArea> areas(){return Collections.unmodifiableList(new ArrayList<>(areas.values()));}
    public List<SourceGroup> groups(){return Collections.unmodifiableList(new ArrayList<>(groups.values()));}


    public void putArea(MaterialArea area){
        if(area==null||!areas.containsKey(area.id)&&areas.size()>=MAX_AREAS)
            throw new IllegalArgumentException("Area limit reached");
        areas.put(area.id,area);
    }
    /** Explicit shortcut bindings only; never remove hand-drawn or unknown legacy regions. */
    public List<String> containerBindingsAt(String dimension,int x,int y,int z){
        List<String> ids=new ArrayList<>();
        for(MaterialArea area:areas.values())
            if(area.origin==MaterialArea.Origin.CONTAINER&&area.isSingleBlockAt(dimension,x,y,z))
                ids.add(area.id);
        return ids;
    }
    public boolean hasLegacySingleBlockAt(String dimension,int x,int y,int z){
        for(MaterialArea area:areas.values())
            if(area.origin==MaterialArea.Origin.LEGACY&&area.isSingleBlockAt(dimension,x,y,z))return true;
        return false;
    }
    public void removeArea(String id){
        if(areas.remove(id)==null)return;
        for(SourceGroup group:new ArrayList<>(groups.values())){
            if(!group.areaIds.contains(id))continue;
            List<String> members=new ArrayList<>(group.areaIds);
            members.remove(id);
            groups.put(group.id,new SourceGroup(group.id,group.name,members));
        }
    }
    public String createManagerGroup(String name){
        List<String> members=groups.isEmpty()&&!areas.isEmpty()
                ?Collections.singletonList(areas.values().iterator().next().id):Collections.emptyList();
        return createGroup(name,members);
    }
    public String createGroup(String name,List<String> areaIds){
        if(groups.size()>=MAX_GROUPS)throw new IllegalArgumentException("Group limit reached");
        String id=UUID.randomUUID().toString();
        putGroup(id,name,areaIds);
        return id;
    }
    public void putGroup(String id,String name,List<String> areaIds){
        if(!groups.containsKey(id)&&groups.size()>=MAX_GROUPS)
            throw new IllegalArgumentException("Group limit reached");
        SourceGroup group=new SourceGroup(id,name,areaIds);
        for(String member:group.areaIds)if(!areas.containsKey(member))
            throw new IllegalArgumentException("Unknown area in source group");
        groups.put(group.id,group);
    }
    public void removeGroup(String id){groups.remove(id);}
    public void toggleMembership(String groupId,String areaId){
        SourceGroup group=groups.get(groupId);
        if(group==null||!areas.containsKey(areaId))throw new IllegalArgumentException("Unknown group or area");
        List<String> members=new ArrayList<>(group.areaIds);
        if(!members.remove(areaId))members.add(areaId);
        putGroup(group.id,group.name,members);
    }
    public void setGroupEnabled(String id,boolean enabled){
        SourceGroup group=groups.get(id);
        if(group==null)throw new IllegalArgumentException("Unknown source group");
        for(String member:group.areaIds)putArea(areas.get(member).withEnabled(enabled));
    }
    /** Every enabled area is used once, regardless of classification membership. */
    public List<MaterialArea> activeAreas(){
        List<MaterialArea> result=new ArrayList<>();
        for(MaterialArea area:areas.values())if(area.enabled)result.add(area);
        return Collections.unmodifiableList(result);
    }

    public List<MaterialArea> activeAreas(String dimension){
        if(dimension==null)return Collections.emptyList();
        List<MaterialArea> result=new ArrayList<>();
        for(MaterialArea area:activeAreas())if(dimension.equals(area.dimension))result.add(area);
        return Collections.unmodifiableList(result);
    }

    public JsonObject toJson(){
        JsonObject root=new JsonObject();root.addProperty("format",FORMAT);

        JsonArray areaArray=new JsonArray();
        for(MaterialArea a:areas.values()){
            JsonObject item=new JsonObject();
            item.addProperty("id",a.id);item.addProperty("name",a.name);
            item.addProperty("dimension",a.dimension);item.addProperty("visible",a.visible);item.addProperty("enabled",a.enabled);
            item.addProperty("updatedAt",a.updatedAt);item.addProperty("origin",a.origin.name());
            item.addProperty("minX",a.minX);item.addProperty("minY",a.minY);item.addProperty("minZ",a.minZ);
            item.addProperty("maxX",a.maxX);item.addProperty("maxY",a.maxY);item.addProperty("maxZ",a.maxZ);
            areaArray.add(item);
        }
        root.add("areas",areaArray);
        JsonArray groupArray=new JsonArray();
        for(SourceGroup g:groups.values()){
            JsonObject item=new JsonObject();item.addProperty("id",g.id);item.addProperty("name",g.name);
            JsonArray members=new JsonArray();
            for(String member:g.areaIds)members.add(member);
            item.add("areas",members);groupArray.add(item);
        }
        root.add("groups",groupArray);
        return root;
    }
    public static MaterialSourceCatalog fromJson(JsonObject root){
        if(root==null||root.get("format")==null)
            throw new IllegalArgumentException("Missing material catalog format");
        int format=root.get("format").getAsInt();
        if(format!=1&&format!=FORMAT)throw new IllegalArgumentException("Unsupported material catalog format");
        MaterialSourceCatalog result=new MaterialSourceCatalog();
        JsonArray savedAreas=root.getAsJsonArray("areas"),savedGroups=root.getAsJsonArray("groups");
        if(savedAreas==null||savedGroups==null||savedAreas.size()>MAX_AREAS||savedGroups.size()>MAX_GROUPS)
            throw new IllegalArgumentException("Invalid material catalog arrays");
        for(JsonElement element:savedAreas){
            JsonObject a=element.getAsJsonObject();
            MaterialArea restored=MaterialArea.restore(
                    a.get("id").getAsString(),a.get("name").getAsString(),a.get("dimension").getAsString(),
                    a.get("minX").getAsInt(),a.get("minY").getAsInt(),a.get("minZ").getAsInt(),
                    a.get("maxX").getAsInt(),a.get("maxY").getAsInt(),a.get("maxZ").getAsInt(),
                    a.get("visible").getAsBoolean(),a.get("updatedAt").getAsLong(),
                    a.has("origin")?MaterialArea.Origin.valueOf(a.get("origin").getAsString()):MaterialArea.Origin.LEGACY,
                    format==1?false:requiredEnabled(a));
            if(result.areas.containsKey(restored.id))throw new IllegalArgumentException("Duplicate area");
            result.putArea(restored);
        }
        for(JsonElement element:savedGroups){
            JsonObject g=element.getAsJsonObject();
            List<String> members=new ArrayList<>();
            for(JsonElement id:g.getAsJsonArray("areas"))members.add(id.getAsString());
            String id=g.get("id").getAsString();
            if(result.groups.containsKey(id))throw new IllegalArgumentException("Duplicate source group");
            result.putGroup(id,g.get("name").getAsString(),members);
        }
        // Preserve the old effective set and search order; never enable formerly inactive warehouses.
        if(format==1&&root.has("activeGroup")){
            SourceGroup group=result.groups.get(root.get("activeGroup").getAsString());
            if(group==null)throw new IllegalArgumentException("Unknown legacy active group");
            Map<String,MaterialArea> ordered=new LinkedHashMap<>();
            for(String id:group.areaIds)ordered.put(id,result.areas.get(id).withEnabled(true));
            for(MaterialArea area:result.areas.values())ordered.putIfAbsent(area.id,area);
            result.areas.clear();result.areas.putAll(ordered);
        }
        return result;
    }
    private static boolean requiredEnabled(JsonObject area){
        JsonElement value=area.get("enabled");
        if(value==null||!value.isJsonPrimitive()||!value.getAsJsonPrimitive().isBoolean())
            throw new IllegalArgumentException("Missing region enabled flag");
        return value.getAsBoolean();
    }
    public static MaterialSourceCatalog load(Path path)throws IOException{
        if(!Files.exists(path))return new MaterialSourceCatalog();
        try(Reader reader=Files.newBufferedReader(path,StandardCharsets.UTF_8)){
            try{
                JsonElement element=new JsonParser().parse(reader);
                if(element==null||!element.isJsonObject())throw new IOException("Invalid material catalog JSON");
                return fromJson(element.getAsJsonObject());
            }catch(RuntimeException error){
                throw new IOException("Invalid material catalog (original retained)",error);
            }
        }
    }
    public void save(Path path)throws IOException{
        Files.createDirectories(path.getParent());
        Path temp=Files.createTempFile(path.getParent(),".material-supply-",".tmp");
        try{
            Files.write(temp, DdsTweakJsonFiles.prettyPrint(toJson()).getBytes(StandardCharsets.UTF_8));
            try{Files.move(temp,path,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}
            catch(AtomicMoveNotSupportedException ex){Files.move(temp,path,StandardCopyOption.REPLACE_EXISTING);}
        }finally{Files.deleteIfExists(temp);}
    }
    private static boolean validUuid(String value){
        try{return UUID.fromString(value).toString().equals(value);}catch(IllegalArgumentException e){return false;}
    }
}
