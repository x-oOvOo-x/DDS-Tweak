package ddstweak.feature.materialsupply;

import java.util.List;

/**
 * Bounded enabled-region wire representation, independent of DDS transport.
 * 仅序列化已启用区域，不包含无关区域、源槽或物品操作。
 */
public final class MaterialSupplyProfileWire {
    public static final int FORMAT=2,MAX_ENCODED=8192;
    static final String ENABLED_SET_ID="00000000-0000-4000-8000-000000000001";
    private MaterialSupplyProfileWire(){}

    public static final class Snapshot {
        public final String activeGroupId,regions;
        public final int regionCount;
        private Snapshot(String activeGroupId,String regions,int count){
            this.activeGroupId=activeGroupId;this.regions=regions;regionCount=count;
        }
        public String fingerprint(){return activeGroupId+"|"+regions;}
    }

    /** A remote profile clear is an explicit, validated empty group, not a silent reset. */
    public static Snapshot empty(){return new Snapshot("","",0);}

    public static Snapshot encode(MaterialSourceCatalog catalog){
        if(catalog==null)throw new IllegalArgumentException("Missing material profile");
        List<MaterialArea> active=catalog.activeAreas();
        if(active.isEmpty())return empty();
        if(active.size()>MaterialSourceCatalog.MAX_AREAS)
            throw new IllegalArgumentException("Too many active regions");
        StringBuilder rows=new StringBuilder();
        for(MaterialArea a:active){
            if(rows.length()>0)rows.append(';');
            rows.append(a.id).append(',').append(a.dimension).append(',')
                    .append(a.minX).append(',').append(a.minY).append(',').append(a.minZ).append(',')
                    .append(a.maxX).append(',').append(a.maxY).append(',').append(a.maxZ);
            if(rows.length()>MAX_ENCODED)
                throw new IllegalArgumentException("Material profile exceeds wire budget");
        }
        return new Snapshot(ENABLED_SET_ID,rows.toString(),active.size());
    }
}
