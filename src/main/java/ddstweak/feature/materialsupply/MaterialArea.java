package ddstweak.feature.materialsupply;

import java.util.UUID;

/**
 * A saved material region is only a geometric candidate range, never inventory authority.
 * 材料区域仅表达候选空间范围，不代表仓库所有权或库存授权。
 */
public final class MaterialArea {
    public static final int MAX_SPAN=64, MAX_VOLUME=16384;
    private static final int LEGACY_MAX_SPAN=128, LEGACY_MAX_VOLUME=65536;
    public final String id, name, dimension;
    public final int minX,minY,minZ,maxX,maxY,maxZ;
    public enum Origin { REGION, CONTAINER, LEGACY }
    public final Origin origin;
    public final boolean visible,enabled;
    public final long updatedAt;

    private MaterialArea(String id,String name,String dimension,int x1,int y1,int z1,
                         int x2,int y2,int z2,boolean visible,long updatedAt,Origin origin,boolean enabled){
        if(id==null||!validUuid(id))throw new IllegalArgumentException("Invalid area id");
        if(name==null||name.trim().isEmpty()||name.length()>64)throw new IllegalArgumentException("Invalid area name");
        if(dimension==null||!dimension.matches("[a-z0-9._-]+:[a-z0-9/._-]+"))
            throw new IllegalArgumentException("Invalid dimension id");
        long sx=Math.abs((long)x2-x1)+1, sy=Math.abs((long)y2-y1)+1, sz=Math.abs((long)z2-z1)+1;
        if(sx>LEGACY_MAX_SPAN||sy>LEGACY_MAX_SPAN||sz>LEGACY_MAX_SPAN||sx*sy*sz>LEGACY_MAX_VOLUME)
            throw new IllegalArgumentException("Region exceeds safe bounds");
        if(updatedAt<0)throw new IllegalArgumentException("Invalid update time");
        this.id=id;this.name=name;this.dimension=dimension;
        minX=Math.min(x1,x2);minY=Math.min(y1,y2);minZ=Math.min(z1,z2);
        maxX=Math.max(x1,x2);maxY=Math.max(y1,y2);maxZ=Math.max(z1,z2);
        if(origin==null||(origin==Origin.CONTAINER&&(sx!=1||sy!=1||sz!=1)))
            throw new IllegalArgumentException("Invalid region origin");
        this.origin=origin;
        this.visible=visible;this.enabled=enabled&&withinLimits();this.updatedAt=updatedAt;
    }

    public boolean withinLimits(){
        return withinLimits(minX,minY,minZ,maxX,maxY,maxZ);
    }
    private static boolean withinLimits(int x1,int y1,int z1,int x2,int y2,int z2){
        long x=Math.abs((long)x2-x1)+1,y=Math.abs((long)y2-y1)+1,z=Math.abs((long)z2-z1)+1;
        return x<=MAX_SPAN&&y<=MAX_SPAN&&z<=MAX_SPAN&&x*y*z<=MAX_VOLUME;
    }
    private static void requireCurrentBounds(int x1,int y1,int z1,int x2,int y2,int z2){
        if(!withinLimits(x1,y1,z1,x2,y2,z2))throw new IllegalArgumentException("Region exceeds current bounds");
    }

    public static MaterialArea create(String name,String dimension,int x1,int y1,int z1,
                                      int x2,int y2,int z2){
        requireCurrentBounds(x1,y1,z1,x2,y2,z2);
        return new MaterialArea(UUID.randomUUID().toString(),name,dimension,x1,y1,z1,x2,y2,z2,
                true,System.currentTimeMillis(),Origin.REGION,true);
    }
    public static MaterialArea createContainer(String name,String dimension,int x,int y,int z){
        return new MaterialArea(UUID.randomUUID().toString(),name,dimension,x,y,z,x,y,z,
                true,System.currentTimeMillis(),Origin.CONTAINER,true);
    }
    public boolean isSingleBlockAt(String dimension,int x,int y,int z){
        return this.dimension.equals(dimension)&&minX==x&&maxX==x&&minY==y&&maxY==y&&minZ==z&&maxZ==z;
    }
    public static MaterialArea restore(String id,String name,String dimension,int x1,int y1,int z1,
                                       int x2,int y2,int z2,boolean visible,long updatedAt){
        return restore(id,name,dimension,x1,y1,z1,x2,y2,z2,visible,updatedAt,Origin.LEGACY);
    }
    public static MaterialArea restore(String id,String name,String dimension,int x1,int y1,int z1,
                                       int x2,int y2,int z2,boolean visible,long updatedAt,Origin origin){
        return restore(id,name,dimension,x1,y1,z1,x2,y2,z2,visible,updatedAt,origin,true);
    }
    public static MaterialArea restore(String id,String name,String dimension,int x1,int y1,int z1,
                                       int x2,int y2,int z2,boolean visible,long updatedAt,Origin origin,boolean enabled){
        return new MaterialArea(id,name,dimension,x1,y1,z1,x2,y2,z2,visible,updatedAt,origin,enabled);
    }
    public MaterialArea withName(String value){
        return new MaterialArea(id,value,dimension,minX,minY,minZ,maxX,maxY,maxZ,visible,System.currentTimeMillis(),origin,enabled);
    }
    public MaterialArea withVisible(boolean value){
        return new MaterialArea(id,name,dimension,minX,minY,minZ,maxX,maxY,maxZ,value,System.currentTimeMillis(),origin,enabled);
    }
    public MaterialArea withEnabled(boolean value){
        if(enabled==value||value&&!withinLimits())return this;
        return new MaterialArea(id,name,dimension,minX,minY,minZ,maxX,maxY,maxZ,visible,System.currentTimeMillis(),origin,value);
    }
    /** Bounds edits preserve the area ID, dimension, membership and visibility. */
    public MaterialArea withBounds(int x1,int y1,int z1,int x2,int y2,int z2){
        requireCurrentBounds(x1,y1,z1,x2,y2,z2);
        Origin next=origin==Origin.CONTAINER&&isSingleBlockAt(dimension,x1,y1,z1)
                &&x1==x2&&y1==y2&&z1==z2?origin:Origin.REGION;
        return new MaterialArea(id,name,dimension,x1,y1,z1,x2,y2,z2,visible,System.currentTimeMillis(),next,enabled);
    }
    private static boolean validUuid(String text){
        try{return UUID.fromString(text).toString().equals(text);}catch(IllegalArgumentException e){return false;}
    }
}
