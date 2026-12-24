package ddstweak.feature.materialsupply;

import ddstweak.config.Configs;
import ddstweak.feature.carpetrules.CarpetRuleScaledScreen;
import ddstweak.feature.carpetrules.CarpetRuleNativeTooltip;
import ddstweak.gui.DdsUiPalette;
import ddstweak.gui.DdsManagerUiStyle;
import ddstweak.gui.DdsListScroll;
import ddstweak.gui.SharedScreenBackground;
import ddstweak.gui.GuiIconRenderer;
import ddstweak.platform.minecraft.MinecraftCompat;
import ddstweak.platform.minecraft.ScreenRenderCompat;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
//#if MC >= 12109
import net.minecraft.client.input.MouseButtonEvent;
//#endif
//#if MC >= 260100
//$$ import net.minecraft.client.gui.GuiGraphicsExtractor;
//#else
//#if MC >= 12000
import net.minecraft.client.gui.GuiGraphics;
//#else
//#if MC >= 11600
//$$ import com.mojang.blaze3d.vertex.PoseStack;
//#endif
//#endif
//#endif
import java.util.ArrayList;
import java.util.List;
import java.util.Collections;

/**
 * Edits only the local material-region profile; server inventory access is not implied.
 * 本界面只管理玩家本地区域与来源组，不代表服务器已允许取材。
 */
public final class MaterialSupplyManagerScreen extends CarpetRuleScaledScreen {
    private enum View { AREAS, GROUPS, MEMBERS }
    private final Screen parent;
    private View view=View.AREAS;
    private String selectedArea,selectedGroup,selectedMember,feedback="",hoverHint="";
    private DdsListScroll listScroll;
    private int mouseX,mouseY;
    private boolean draggingScrollbar;
    private final List<StyledAction> styledActions=new ArrayList<>();
    private MaterialSourceCatalog data;
    private MaterialSupplyManagerLayout layout;
    private EditBox nameBox;
    private boolean editingName,compactDetail,addingMembers,groupsExpanded,assigningGroups;
    private int groupOffset;

    public MaterialSupplyManagerScreen(Screen parent){
        super(MinecraftCompat.translatable("dds-tweak.material_supply.manager.title"));
        this.parent=parent;
    }

    @Override public boolean isPauseScreen(){return false;}

    @Override protected void init(){
        // Share Carpet rule manager's 960x540 virtual canvas: 4x GUI scale
        // changes visual size only, not available widget coordinates.
        initRuleCanvas();
        layout=MaterialSupplyManagerLayout.of(width,height);
        if(listScroll==null)listScroll=new DdsListScroll(layout.rowHeight,layout.rowStep-layout.rowHeight);
        styledActions.clear();
        data=MaterialSupplyClientAreas.snapshot();
        addNative(button(layout.x+layout.w-(layout.compact?89:79),layout.y+(layout.compact?14:12),
                layout.compact?74:62,tr("back"),this::onClose));
        if(data==null)return;

        if(view==View.AREAS&&area()==null&&!data.areas().isEmpty())
            selectedArea=data.areas().get(0).id;
        if(area()==null)assigningGroups=false;
        if(view!=View.AREAS&&group()==null&&!data.groups().isEmpty())
            selectedGroup=data.groups().get(0).id;
        if(group()==null)addingMembers=false;
        if(!layout.compact&&view==View.GROUPS)view=View.MEMBERS;
        if(view==View.MEMBERS&&rows().stream().noneMatch(a->a.id.equals(selectedMember)))
            selectedMember=rows().isEmpty()?null:rows().get(0).id;

        addCompat(button(layout.areaTabX(),layout.areaTabY(),layout.tabWidth(),tr("areas"),()->switchTo(View.AREAS)));
        if(layout.compact)addCompat(button(layout.groupTabX(),layout.groupTabY(),layout.tabWidth(),tr("groups"),()->switchTo(View.GROUPS)));
        if(!layout.compact&&groupsExpanded)initGroupTabs();
        if(editingName){
            if(layout.compact&&compactDetail)compactDetail=false;
            initInlineRename();
        }
        if(layout.compact&&compactDetail){
            addCompat(button(layout.x+207,layout.tabY,Math.min(100,layout.w-221),
                    tr("list_back"),()->{compactDetail=false;editingName=false;refresh();}));
            initDetailActions();
        }else{
            initToolbar();
            initList();
            if(!layout.compact)initDetailActions();
        }

        if(!layout.compact){
            //#if MC >= 12111
            addCompat(button(layout.sidebarX+6,layout.globalToggleY(),layout.sidebarW-12,
                    tr(Configs.Tweaks.MATERIAL_REGIONS_VISIBLE.getBooleanValue()?"render_on":"render_off"),
                    this::toggleRegionRendering));
            //#endif
            addCompat(button(layout.sidebarX+6,layout.smsToggleY(),layout.sidebarW-12,
                    tr(Configs.Tweaks.SCHEMATIC_SUPPLY_ENABLED.getBooleanValue()?"sms_on":"sms_off"),this::toggleSms));
            addCompat(button(layout.sidebarX+6,layout.remoteToggleY(),layout.sidebarW-12,
                    tr(Configs.Tweaks.MATERIAL_REMOTE_RESTOCK_ENABLED.getBooleanValue()
                            ?"remote_toggle_on":"remote_toggle_off"),this::toggleRemoteRestock));
        }else if(!compactDetail){
            int footerButtonW=(layout.w-38)/2;
            addCompat(button(layout.x+16,layout.footerY+11,footerButtonW,
                    tr(Configs.Tweaks.SCHEMATIC_SUPPLY_ENABLED.getBooleanValue()?"sms_on":"sms_off"),this::toggleSms));
            addCompat(button(layout.x+22+footerButtonW,layout.footerY+11,footerButtonW,
                    tr(Configs.Tweaks.MATERIAL_REMOTE_RESTOCK_ENABLED.getBooleanValue()
                            ?"remote_toggle_on":"remote_toggle_off"),this::toggleRemoteRestock));
        }
    }

    private void initGroupTabs(){
        groupOffset=Math.max(0,Math.min(groupOffset,data.groups().size()-layout.groupCapacity()));
        // Child tabs are painted and hit-tested together; scroll within the sidebar.
    }

    private void initToolbar(){
        int right=layout.cardRight();
        int available=layout.compact?layout.leftW-20:Math.min(244,layout.leftW-Math.min(118,layout.leftW/3)-10);
        if(assigningGroups){
            int w=Math.min(140,available);
            addNative(button(right-w,layout.toolY,w,tr("list_back"),this::toggleGroupAssignment));
        }else if(view==View.AREAS){
            //#if MC >= 12111
            int actions=layout.compact?3:2;
            int cell=(available-(actions-1)*6)/actions;
            int x=right-available;
            addNative(button(x,layout.toolY,cell,tr("new_selection"),()->startSelection(null)));
            addNative(button(x+cell+6,layout.toolY,layout.compact?cell:available-cell-6,tr("add_container"),this::addLookedAtContainer));
            if(layout.compact)addCompat(button(x+cell*2+12,layout.toolY,available-cell*2-12,
                    tr(Configs.Tweaks.MATERIAL_REGIONS_VISIBLE.getBooleanValue()?"render_on":"render_off"),
                    this::toggleRegionRendering));
            //#else
            //$$ addNative(button(right-available,layout.toolY,available,tr("add_container"),this::addLookedAtContainer));
            //#endif
        }else if(view==View.GROUPS){
            int w=Math.min(140,available);
            addNative(button(right-w,layout.toolY,w,tr("add_group"),this::addGroup));
        }else if(group()!=null){
            int w=Math.min(140,available);
            addNative(button(right-w,layout.toolY,w,tr(addingMembers?"members":"manage_members"),()->{
                addingMembers=!addingMembers;selectedMember=null;listScroll.reset();refresh();
            }));
        }
    }

    private List<MaterialArea> rows(){
        if(view==View.AREAS)return data.areas();
        MaterialSourceCatalog.SourceGroup group=group();
        if(group==null)return Collections.emptyList();
        List<MaterialArea> result=new ArrayList<>();
        if(addingMembers)return data.areas();
        for(String id:group.areaIds)
            for(MaterialArea a:data.areas())if(a.id.equals(id)){result.add(a);break;}
        return result;
    }
    private int listCount(){return assigningGroups||view==View.GROUPS?data.groups().size():rows().size();}
    private int enabledMembers(MaterialSourceCatalog.SourceGroup group){
        int n=0;
        for(MaterialArea a:data.areas())if(a.enabled&&group.areaIds.contains(a.id))n++;
        return n;
    }
    private String groupState(MaterialSourceCatalog.SourceGroup group){
        int n=enabledMembers(group);
        return tr(n==0?"inactive":n==group.areaIds.size()?"active":"partial");
    }
    private int listHeight(){return Math.max(1,layout.contentY+layout.contentH-layout.listY-8);}
    private boolean listAvailable(){return data!=null&&layout!=null&&(!layout.compact||!compactDetail);}
    private void initList(){listScroll.animate(listCount(),listHeight());}
    private boolean insideList(double x,double y){
        return listAvailable()&&x>=layout.cardLeft()&&x<layout.cardRight()+6
                &&y>=layout.listY&&y<layout.listY+listHeight();
    }
    private boolean clickList(double x,double y,int button){
        //#if MC >= 260300
        //$$ if(button!=com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT)return false;
        //#else
        if(button!=0)return false;
        //#endif
        if(clickGroupHeader(x,y)||clickGroupTab(x,y))return true;
        if(!insideList(x,y))return false;
        if(x>=layout.cardRight()){
            if(editingName)return true;
            draggingScrollbar=true;
            dragScrollbar(y);
            return true;
        }
        int index=listScroll.hit(y,layout.listY,listCount(),listHeight());
        if(index<0)return true;
        int top=listScroll.top(layout.listY,index);
        if(assigningGroups){
            if(membershipButtonHit(x,y,top))toggleMembership(data.groups().get(index).id,selectedArea);
        }else if(view==View.GROUPS){
            MaterialSourceCatalog.SourceGroup g=data.groups().get(index);
            if(editingName&&g.id.equals(selectedGroup))return true;
            if(hit(x,y,layout.editX(),layout.actionY(top),18,18)||hit(x,y,layout.deleteX(),layout.actionY(top),18,18)){
                selectedGroup=g.id;
                if(x>=layout.deleteX())deleteGroup(g.id);else beginRename();
            }else selectRow(index);
        }else{
            MaterialArea a=rows().get(index);
            if(addingMembers){
                if(membershipButtonHit(x,y,top))toggleMembership(selectedGroup,a.id);
                return true;
            }
            if(editingName&&view==View.AREAS&&a.id.equals(selectedArea))return true;
            if(view==View.AREAS&&(hit(x,y,layout.editX(),layout.actionY(top),18,18)||hit(x,y,layout.deleteX(),layout.actionY(top),18,18))){
                selectedArea=a.id;
                if(x>=layout.deleteX())deleteArea(a.id);else beginRename();
            }else if(hit(x,y,areaToggleX()-2,layout.switchY(top)-3,37,20)){
                if(!a.withinLimits()){feedback=tr("oversized_region");refresh();}
                else modify(c->c.putArea(a.withEnabled(!a.enabled)));
            }else selectRow(index);
        }
        return true;
    }

    private int areaToggleX(){return view==View.AREAS?layout.toggleX():layout.memberToggleX();}
    private boolean membershipButtonHit(double x,double y,int rowTop){
        return hit(x,y,layout.membershipButtonX(),layout.membershipButtonY(rowTop),
                MaterialSupplyManagerLayout.MEMBERSHIP_BUTTON_WIDTH,MaterialSupplyManagerLayout.MEMBERSHIP_BUTTON_HEIGHT);
    }

    private static boolean hit(double x,double y,int left,int top,int w,int h){
        return x>=left&&x<left+w&&y>=top&&y<top+h;
    }

    private boolean clickGroupHeader(double x,double y){
        if(layout.compact||data==null||!hit(x,y,layout.groupTabX(),layout.groupTabY(),layout.tabWidth(),20))return false;
        if(hit(x,y,layout.groupAddX(),layout.groupTabY()+1,18,18)){
            groupsExpanded=true;addGroup();
        }else{
            groupsExpanded=!groupsExpanded;
            if(groupsExpanded&&view==View.AREAS)switchTo(View.MEMBERS);
            else{editingName=false;refresh();}
        }
        return true;
    }

    private boolean clickGroupTab(double x,double y){
        if(layout.compact||!groupsExpanded||data==null)return false;
        int left=layout.sidebarX+11,right=layout.sidebarX+layout.sidebarW-6;
        if(x<left||x>=right||y<layout.groupFirstY())return false;
        int row=(int)((y-layout.groupFirstY())/21);
        if(row>=layout.groupCapacity()||row+groupOffset>=data.groups().size())return false;
        if(y-layout.groupFirstY()-row*21>=19)return true;
        String id=data.groups().get(row+groupOffset).id;
        if(editingName&&view!=View.AREAS&&id.equals(selectedGroup))return true;
        editingName=false;
        view=View.MEMBERS;selectedGroup=id;selectedMember=null;addingMembers=false;assigningGroups=false;listScroll.reset();
        if(hit(x,y,right-20,layout.groupFirstY()+row*21,18,18))deleteGroup(id);
        else if(hit(x,y,right-40,layout.groupFirstY()+row*21,18,18))beginRename();
        else {editingName=false;feedback="";refresh();}
        return true;
    }

    private void beginRename(){
        editingName=true;feedback="";
        compactDetail=false;
        refresh();
    }
    private void dragScrollbar(double y){
        int height=listHeight(),thumb=listScroll.thumbHeight(listCount(),height,height);
        listScroll.scrollToFraction((y-layout.listY-thumb/2.0)/Math.max(1,height-thumb),listCount(),height);
    }
    //#if MC >= 12109
    @Override public boolean mouseDragged(MouseButtonEvent e,double dx,double dy){
        if(draggingScrollbar&&listAvailable()){dragScrollbar(virtualMouseY(e.y()));return true;}
        return super.mouseDragged(e,dx,dy);
    }
    @Override public boolean mouseReleased(MouseButtonEvent e){
        if(draggingScrollbar){draggingScrollbar=false;return true;}
        return super.mouseReleased(e);
    }
    //#else
    //$$ @Override public boolean mouseDragged(double x,double y,int button,double dx,double dy){
    //$$     if(draggingScrollbar&&listAvailable()){dragScrollbar(virtualMouseY(y));return true;}
    //$$     return super.mouseDragged(x,y,button,dx,dy);
    //$$ }
    //$$ @Override public boolean mouseReleased(double x,double y,int button){
    //$$     if(draggingScrollbar){draggingScrollbar=false;return true;}
    //$$     return super.mouseReleased(x,y,button);
    //$$ }
    //#endif
    private boolean scrollList(double x,double y,double amount){
        if(editingName&&amount!=0&&layout!=null&&(insideList(x,y)||
                (!layout.compact&&x>=layout.sidebarX&&x<layout.sidebarX+layout.sidebarW)))return true;
        if(data!=null&&layout!=null&&amount!=0&&!layout.compact&&groupsExpanded&&x>=layout.sidebarX
                &&x<layout.sidebarX+layout.sidebarW&&y>=layout.groupFirstY()&&y<layout.globalToggleY()-27){
            int next=Math.max(0,Math.min(Math.max(0,data.groups().size()-layout.groupCapacity()),
                    groupOffset+(amount>0?-1:1)));
            if(next!=groupOffset){groupOffset=next;refresh();}
            return true;
        }
        if(amount==0||!insideList(x,y))return false;
        listScroll.wheel(amount,listCount(),listHeight());
        return true;
    }

    private void initDetailActions(){
        MaterialArea area=area();
        MaterialSourceCatalog.SourceGroup group=group();
        int x=layout.rightX+10,w=layout.rightW-20,y=layout.detailActionY();
        if(view==View.AREAS&&area==null||view!=View.AREAS&&group==null)return;
        if(editingName)return;
        if(view==View.AREAS){
            addVisibilitySwitch(area);
            addNative(button(x,y-24,w,tr(assigningGroups?"list_back":"manage_groups"),this::toggleGroupAssignment));
            //#if MC >= 12111
            addNative(button(x,y,w,tr("reselect"),()->startSelection(area.id)));
            //#endif
        }else{
            if(addingMembers)return;
            MaterialArea member=selectedMemberArea();
            if(member!=null)addVisibilitySwitch(member);
            int half=(w-6)/2;
            int bulkY=view==View.GROUPS||selectedMember!=null?y-24:y;
            addNative(button(x,bulkY,half,tr("enable_all"),()->modify(c->c.setGroupEnabled(group.id,true))));
            addNative(button(x+half+6,bulkY,w-half-6,tr("disable_all"),()->modify(c->c.setGroupEnabled(group.id,false))));
            if(view==View.GROUPS){
                addNative(button(x,y,w,tr("members"),()->switchTo(View.MEMBERS)));
            }else if(selectedMember!=null){
                int third=(w-12)/3;
                addNative(button(x,y,third,tr("remove_member"),this::toggleMember));
                addNative(button(x+third+6,y,third,tr("move_up"),()->moveMember(-1)));
                addNative(button(x+third*2+12,y,w-third*2-12,tr("move_down"),()->moveMember(1)));
            }
        }
    }

    private void addVisibilitySwitch(MaterialArea area){
        int x=layout.rightX+10,w=layout.rightW-20,y=layout.detailVisibilityY();
        //#if MC >= 12111
        addCompat(button(x,y,w,tr("show_short"),()->modify(c->c.putArea(area.withVisible(!area.visible)))));
        //#else
        //$$ addNative(button(x,y,w,tr(area.visible?"hide":"show"),()->modify(c->c.putArea(area.withVisible(!area.visible)))));
        //#endif
    }

    private void initInlineRename(){
        MaterialArea area=area();
        MaterialSourceCatalog.SourceGroup group=group();
        boolean region=view==View.AREAS;
        if(region?area==null:group==null){editingName=false;return;}
        String initial=region?area.name:group.name;
        Runnable save=region?()->renameArea(area.id):()->renameGroup(group.id);
        int x,y,w;
        if(!region&&!layout.compact){
            int index=data.groups().indexOf(group);
            if(!groupsExpanded||index<groupOffset||index>=groupOffset+layout.groupCapacity()){editingName=false;return;}
            x=layout.sidebarX+15;y=layout.groupFirstY()+(index-groupOffset)*21;
            w=layout.sidebarX+layout.sidebarW-8-x;
        }else{
            int index=region?rows().indexOf(area):data.groups().indexOf(group);
            if(index<0){editingName=false;return;}
            int height=listHeight(),limit=listScroll.max(listCount(),height);
            int offset=(int)Math.round(listScroll.position());
            offset=Math.max(index*layout.rowStep+Math.min(layout.rowHeight,height)-height,
                    Math.min(offset,index*layout.rowStep));
            listScroll.scrollToFraction(limit==0?0:(double)offset/limit,listCount(),height);
            x=layout.cardLeft()+9;y=listScroll.top(layout.listY,index)+2;
            w=(region?layout.toggleX()-2:layout.editX())-x-5;
        }
        String saveLabel=tr("save_name"),cancelLabel=tr("cancel_edit");
        int buttonW=Math.min(Math.max(font.width(saveLabel),font.width(cancelLabel))+10,(w-32)/2);
        //#if MC >= 11600
        nameBox=new EditBox(font,x,y,w-buttonW*2-6,18,MinecraftCompat.literal(""));
        //#else
        //$$ nameBox=new EditBox(font,x,y,w-buttonW*2-6,18,"");
        //#endif
        nameBox.setMaxLength(64);
        nameBox.setValue(initial);
        addCompat(nameBox);
        addNative(button(x+w-buttonW*2-3,y,buttonW,18,saveLabel,save));
        addNative(button(x+w-buttonW,y,buttonW,18,cancelLabel,()->{editingName=false;refresh();}));
        setFocused(nameBox);
    }

    private Button button(int x,int y,int w,String label,Runnable action){
        return button(x,y,w,20,label,action);
    }

    private Button button(int x,int y,int w,int h,String label,Runnable action){
        //#if MC >= 12111
        Button widget=Button.builder(MinecraftCompat.literal(label),b->action.run()).bounds(x,y,w,h).build();
        styledActions.add(new StyledAction(widget,x,y,w,h,label));
        return widget;
        //#elseif MC >= 11903
        //$$ return Button.builder(MinecraftCompat.literal(label),b->action.run()).bounds(x,y,w,h).build();
        //#elseif MC >= 11600
        //$$ return new Button(x,y,w,h,MinecraftCompat.literal(label),b->action.run());
        //#else
        //$$ return new Button(x,y,w,h,label,b->action.run());
        //#endif
    }
    private void addNative(Button widget){
        //#if MC >= 12111
        styledActions.removeIf(a->a.widget==widget);
        //#endif
        //#if MC >= 11700
        addRenderableWidget(widget);
        //#else
        //$$ addButton(widget);
        //#endif
    }
    private <T extends AbstractWidget> void addCompat(T widget){
        //#if MC >= 12111
        if(widget instanceof Button)addWidget(widget);else addRenderableWidget(widget);
        //#elseif MC >= 11700
        //$$ addRenderableWidget(widget);
        //#else
        //$$ addButton(widget);
        //#endif
    }
    private static final class StyledAction{
        final Button widget;
        final int x,y,w,h;
        final String label;
        StyledAction(Button widget,int x,int y,int w,int h,String label){
            this.widget=widget;this.x=x;this.y=y;this.w=w;this.h=h;this.label=label;
        }
    }
    private MaterialArea area(){
        if(data==null||selectedArea==null)return null;
        for(MaterialArea a:data.areas())if(a.id.equals(selectedArea))return a;
        return null;
    }
    private MaterialSourceCatalog.SourceGroup group(){
        if(data==null||selectedGroup==null)return null;
        for(MaterialSourceCatalog.SourceGroup g:data.groups())if(g.id.equals(selectedGroup))return g;
        return null;
    }
    private void selectRow(int index){
        if(view==View.AREAS)selectedArea=data.areas().get(index).id;
        else if(view==View.GROUPS)selectedGroup=data.groups().get(index).id;
        else selectedMember=rows().get(index).id;
        feedback="";editingName=false;
        if(layout.compact)compactDetail=true;
        refresh();
    }
    private void switchTo(View next){
        if(next==View.AREAS)groupsExpanded=false;
        view=next;listScroll.reset();feedback="";editingName=false;addingMembers=false;assigningGroups=false;compactDetail=false;refresh();
    }
    private void modify(java.util.function.Consumer<MaterialSourceCatalog> change){
        feedback=tr(MaterialSupplyClientAreas.edit(change)?"saved":"save_failed");
        editingName=false;refresh();
    }
    private void toggleSms(){
        boolean previous=Configs.Tweaks.SCHEMATIC_SUPPLY_ENABLED.getBooleanValue();
        Configs.Tweaks.SCHEMATIC_SUPPLY_ENABLED.setBooleanValue(!previous);
        try{new Configs().save();}
        catch(RuntimeException error){
            Configs.Tweaks.SCHEMATIC_SUPPLY_ENABLED.setBooleanValue(previous);
            feedback=tr("save_failed");
        }
        refresh();
    }
    private void toggleRemoteRestock(){
        boolean previous=Configs.Tweaks.MATERIAL_REMOTE_RESTOCK_ENABLED.getBooleanValue();
        Configs.Tweaks.MATERIAL_REMOTE_RESTOCK_ENABLED.setBooleanValue(!previous);
        try{
            new Configs().save();
        }catch(RuntimeException error){
            Configs.Tweaks.MATERIAL_REMOTE_RESTOCK_ENABLED.setBooleanValue(previous);
            feedback=tr("save_failed");
            refresh();
            return;
        }
        MaterialSupplyProfileClient.onProfileEdited();
        feedback=tr(previous?"remote_disabled":"remote_enabled");
        refresh();
    }

    private void toggleRegionRendering(){
        boolean previous=Configs.Tweaks.MATERIAL_REGIONS_VISIBLE.getBooleanValue();
        Configs.Tweaks.MATERIAL_REGIONS_VISIBLE.setBooleanValue(!previous);
        try{
            new Configs().save();
        }catch(RuntimeException error){
            Configs.Tweaks.MATERIAL_REGIONS_VISIBLE.setBooleanValue(previous);
            feedback=tr("save_failed");
        }
        refresh();
    }

    private void startSelection(String id){
        if(MaterialSupplyClientAreas.beginSelection(id))MinecraftCompat.setScreen(minecraft,null);
        else{feedback=tr("selection_unavailable");refresh();}
    }

    private void addLookedAtContainer(){
        String result=MaterialSupplyClientAreas.addLookedAtContainer();
        feedback=MinecraftCompat.translatable(
                "dds-tweak.material_supply.status."+result).getString();
        if("container_bound".equals(result)){
            MaterialSourceCatalog catalog=MaterialSupplyClientAreas.snapshot();
            if(catalog!=null&&!catalog.areas().isEmpty())
                selectedArea=catalog.areas().get(catalog.areas().size()-1).id;
        }
        refresh();
    }

    private void addGroup(){
        String name=tr("default_group",data.groups().size()+1);
        final String[] id={null};
        boolean ok=MaterialSupplyClientAreas.edit(c->id[0]=c.createManagerGroup(name));
        if(ok){
            selectedGroup=id[0];selectedMember=null;addingMembers=false;assigningGroups=false;editingName=false;listScroll.reset();
            if(!layout.compact){view=View.MEMBERS;groupsExpanded=true;}
            groupOffset=Math.max(0,data.groups().size()+1-layout.groupCapacity());
        }
        feedback=tr(ok?"saved":"save_failed");refresh();
    }
    private void renameArea(String id){
        String name=nameBox.getValue().trim();
        modify(c->{for(MaterialArea a:c.areas())if(a.id.equals(id)){c.putArea(a.withName(name));return;}
            throw new IllegalArgumentException("Unknown area");});
    }
    private void renameGroup(String id){
        String name=nameBox.getValue().trim();
        modify(c->{for(MaterialSourceCatalog.SourceGroup g:c.groups())if(g.id.equals(id)){
            c.putGroup(id,name,g.areaIds);return;}
            throw new IllegalArgumentException("Unknown group");});
    }
    private void deleteArea(String id){
        if(!MinecraftCompat.shiftDown(minecraft)){feedback=tr("shift_delete");refresh();return;}
        selectedArea=null;modify(c->c.removeArea(id));
    }
    private void deleteGroup(String id){
        if(!MinecraftCompat.shiftDown(minecraft)){feedback=tr("shift_delete");refresh();return;}
        selectedGroup=null;selectedMember=null;addingMembers=false;modify(c->c.removeGroup(id));
    }
    private MaterialArea selectedMemberArea(){
        if(view!=View.MEMBERS||selectedMember==null)return null;
        for(MaterialArea a:rows())if(a.id.equals(selectedMember))return a;
        return null;
    }
    private void toggleGroupAssignment(){
        assigningGroups=!assigningGroups;compactDetail=false;editingName=false;listScroll.reset();refresh();
    }
    private void toggleMembership(String groupId,String areaId){
        modify(c->c.toggleMembership(groupId,areaId));
    }
    private void toggleMember(){
        if(group()!=null&&selectedMember!=null)toggleMembership(selectedGroup,selectedMember);
    }
    private void moveMember(int direction){
        MaterialSourceCatalog.SourceGroup group=group();
        if(group==null||selectedMember==null)return;
        int index=group.areaIds.indexOf(selectedMember),other=index+direction;
        if(index<0||other<0||other>=group.areaIds.size())return;
        modify(c->{
            List<String> ids=new ArrayList<>(group.areaIds);
            Collections.swap(ids,index,other);
            c.putGroup(group.id,group.name,ids);
        });
    }

    private void refresh(){
        MaterialSupplyManagerScreen next=new MaterialSupplyManagerScreen(parent);
        next.view=view;next.selectedArea=selectedArea;next.selectedGroup=selectedGroup;
        next.selectedMember=selectedMember;next.groupOffset=groupOffset;next.addingMembers=addingMembers;next.assigningGroups=assigningGroups;
        next.listScroll=listScroll;next.feedback=feedback;
        next.editingName=editingName;next.compactDetail=compactDetail;next.groupsExpanded=groupsExpanded;
        MinecraftCompat.setScreen(minecraft,next);
    }
    private String fit(String text,int maxWidth){
        if(font.width(text)<=maxWidth)return text;
        while(!text.isEmpty()&&font.width(text+"…")>maxWidth)text=text.substring(0,text.length()-1);
        return text+"…";
    }
    // Map pointer events to the same logical canvas used for rendering widgets.
    //#if MC >= 12109
    @Override public boolean mouseClicked(MouseButtonEvent event,boolean doubleClick){
        MouseButtonEvent e=virtualMouse(event);
        if(super.mouseClicked(e,doubleClick))return true;
        return clickList(e.x(),e.y(),e.button());
    }
    //#else
    //$$ @Override public boolean mouseClicked(double x,double y,int button){
    //$$     x=virtualMouseX(x);y=virtualMouseY(y);
    //$$     if(super.mouseClicked(x,y,button))return true;
    //$$     return clickList(x,y,button);
    //$$ }
    //#endif

    //#if MC >= 12002
    @Override public boolean mouseScrolled(double x,double y,double horizontal,double vertical){
        x=virtualMouseX(x);y=virtualMouseY(y);
        return scrollList(x,y,vertical)||super.mouseScrolled(x,y,horizontal,vertical);
    }
    //#else
    //$$ @Override public boolean mouseScrolled(double x,double y,double vertical){
    //$$     x=virtualMouseX(x);y=virtualMouseY(y);
    //$$     return scrollList(x,y,vertical)||super.mouseScrolled(x,y,vertical);
    //$$ }
    //#endif

    //#if MC >= 260400
    //$$ @Override public void extractRenderState(GuiGraphicsExtractor g){
    //$$     int mx=g.mouseX(),my=g.mouseY();
    //$$     renderRuleCanvas(g,()->{
    //$$         paintPanel(g);
    //$$         draw(g,virtualMouseX(mx),virtualMouseY(my));
    //$$         ScreenRenderCompat.withExtractorMouse(g,virtualMouseX(mx),virtualMouseY(my),()->super.extractRenderState(g));
    //$$         drawHoverHint(g);
    //$$     });
    //$$ }
    //#elseif MC >= 260100
    //$$ @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float pt){
    //$$     renderRuleCanvas(g,()->{
    //$$         paintPanel(g);
    //$$         draw(g,virtualMouseX(mx),virtualMouseY(my));
    //$$         super.extractRenderState(g,virtualMouseX(mx),virtualMouseY(my),pt);
    //$$         drawHoverHint(g);
    //$$     });
    //$$ }
    //#elseif MC >= 12000
    @Override public void render(GuiGraphics g,int mx,int my,float pt){
        renderRuleCanvas(g,()->{
            paintPanel(g);
            draw(g,virtualMouseX(mx),virtualMouseY(my));
            super.render(g,virtualMouseX(mx),virtualMouseY(my),pt);
            drawHoverHint(g);
        });
    }
    //#elseif MC >= 11600
    //$$ @Override public void render(PoseStack g,int mx,int my,float pt){
    //$$     renderRuleCanvas(g,()->{
    //$$         paintPanel(g);
    //$$         draw(g,virtualMouseX(mx),virtualMouseY(my));
    //$$         super.render(g,virtualMouseX(mx),virtualMouseY(my),pt);
    //$$         drawHoverHint(g);
    //$$     });
    //$$ }
    //#else
    //$$ @Override public void render(int mx,int my,float pt){
    //$$     renderRuleCanvas(null,()->{
    //$$         paintPanel(null);
    //$$         draw(null,virtualMouseX(mx),virtualMouseY(my));
    //$$         super.render(virtualMouseX(mx),virtualMouseY(my),pt);
    //$$         drawHoverHint(null);
    //$$     });
    //$$ }
    //#endif

    private void paintPanel(
        //#if MC >= 260100
        //$$ GuiGraphicsExtractor g
        //#elseif MC >= 12000
        GuiGraphics g
        //#elseif MC >= 11600
        //$$ PoseStack g
        //#else
        //$$ Object g
        //#endif
    ){
        if(layout==null)return;
        int x=layout.x,y=layout.y,w=layout.w,h=layout.h;
        if(layout.compact){
            DdsManagerUiStyle.rounded(g,x,y,x+w,y+h,9,DdsUiPalette.PANEL);
            SharedScreenBackground.rule(g,x+16,y+95,w-32);
            int footerLine=layout.compact&&compactDetail?y+h-23:layout.footerY-6;
            SharedScreenBackground.rule(g,x+16,footerLine,w-32);
        }
        if(data==null)return;
        if(!layout.compact)pane(g,layout.sidebarX,layout.contentY,layout.sidebarW,layout.contentH);
        if(!layout.compact||!compactDetail)
            pane(g,layout.leftX,layout.contentY,layout.leftW,layout.contentH);
        if(!layout.compact||compactDetail)
            pane(g,layout.rightX,layout.contentY,layout.rightW,
                    layout.contentH+(layout.compact?11:0));
    }

    private void pane(
        //#if MC >= 260100
        //$$ GuiGraphicsExtractor g,
        //#elseif MC >= 12000
        GuiGraphics g,
        //#elseif MC >= 11600
        //$$ PoseStack g,
        //#else
        //$$ Object g,
        //#endif
        int x,int y,int w,int h){
        DdsManagerUiStyle.rounded(g,x,y,x+w,y+h,9,DdsUiPalette.PANEL);
    }

    private void border(
        //#if MC >= 260100
        //$$ GuiGraphicsExtractor g,
        //#elseif MC >= 12000
        GuiGraphics g,
        //#elseif MC >= 11600
        //$$ PoseStack g,
        //#else
        //$$ Object g,
        //#endif
        int x,int y,int w,int h,int color){
        ScreenRenderCompat.fill(g,x,y,x+w,y+1,color);
        ScreenRenderCompat.fill(g,x,y+h-1,x+w,y+h,color);
        ScreenRenderCompat.fill(g,x,y+1,x+1,y+h-1,color);
        ScreenRenderCompat.fill(g,x+w-1,y+1,x+w,y+h-1,color);
    }

    private void draw(
        //#if MC >= 260100
        //$$ GuiGraphicsExtractor g
        //#elseif MC >= 12000
        GuiGraphics g
        //#elseif MC >= 11600
        //$$ PoseStack g
        //#else
        //$$ Object g
        //#endif
        ,int mx,int my
    ){
        if(layout==null)return;
        mouseX=mx;mouseY=my;hoverHint="";
        drawActions(g);
        int x=layout.x,y=layout.y,w=layout.w;
        if(layout.compact){
            ScreenRenderCompat.scaledText(g,font,fit(tr("title"),(w-155)*2/3),
                    x+16,y+15,0xFFFFFFFF,1.5f);
        }else ScreenRenderCompat.text(g,font,fit(tr("title"),w-155),x+14,y+17,0xFFFFFFFF,false);
        String sync=data==null?tr("unavailable"):tr("sync_"+MaterialSupplyProfileClient.statusKey());
        ScreenRenderCompat.text(g,font,fit(sync,w-155),x+(layout.compact?16:14),
                y+(layout.compact?39:32),0xFFAAAAAA,false);
        if(data==null)return;
        if(!layout.compact){drawGroupHeader(g);if(groupsExpanded)drawGroupTabs(g);}
        if(!layout.compact||!compactDetail)drawList(g);
        if(!layout.compact||compactDetail)drawDetails(g);
        drawFooter(g);
        drawFeedback(g);
    }

    private void drawActions(
        //#if MC >= 260100
        //$$ GuiGraphicsExtractor g
        //#elseif MC >= 12000
        GuiGraphics g
        //#elseif MC >= 11600
        //$$ PoseStack g
        //#else
        //$$ Object g
        //#endif
    ){
        //#if MC >= 12111
        for(StyledAction a:styledActions){
            boolean hover=mouseX>=a.x&&mouseX<a.x+a.w&&mouseY>=a.y&&mouseY<a.y+a.h;
            boolean areaTab=a.x==layout.areaTabX()&&a.y==layout.areaTabY();
            boolean groupTab=a.x==layout.groupTabX()&&a.y==layout.groupTabY();
            boolean tab=areaTab||groupTab;
            boolean selected=tab&&(areaTab?view==View.AREAS:view!=View.AREAS);
            boolean regionToggle=a.label.equals(tr("render_on"))||a.label.equals(tr("render_off"));
            boolean remoteToggle=a.label.equals(tr("remote_toggle_on"))||a.label.equals(tr("remote_toggle_off"));
            boolean smsToggle=a.label.equals(tr("sms_on"))||a.label.equals(tr("sms_off"));
            boolean visibilityToggle=a.label.equals(tr("show_short"));
            if(visibilityToggle){
                MaterialArea target=view==View.AREAS?area():selectedMemberArea();
                if(target!=null){
                    DdsManagerUiStyle.rounded(g,a.x,a.y,a.x+a.w,a.y+a.h,5,hover?DdsUiPalette.HOVER:DdsUiPalette.ROW);
                    ScreenRenderCompat.text(g,font,a.label,a.x+7,DdsManagerUiStyle.visualTextY(a.y,a.h,font.lineHeight),0xFFE8F0F2,true);
                    DdsManagerUiStyle.drawToggle(g,a.x+a.w-39,a.y+(a.h-14)/2,33,14,target.visible,false,hover);
                }
            }else if(regionToggle||remoteToggle||smsToggle){
                DdsManagerUiStyle.rounded(g,a.x,a.y,a.x+a.w,a.y+a.h,5,hover?DdsUiPalette.HOVER:DdsUiPalette.ROW);
                ScreenRenderCompat.text(g,font,fit(a.label,a.w-50),a.x+7,a.y+(a.h-font.lineHeight)/2,0xFFE8F0F2,true);
                DdsManagerUiStyle.drawToggle(g,a.x+a.w-39,a.y+(a.h-14)/2,33,14,
                        regionToggle?Configs.Tweaks.MATERIAL_REGIONS_VISIBLE.getBooleanValue():smsToggle?Configs.Tweaks.SCHEMATIC_SUPPLY_ENABLED.getBooleanValue():
                                Configs.Tweaks.MATERIAL_REMOTE_RESTOCK_ENABLED.getBooleanValue(),false,hover);
            }else if(tab&&!layout.compact){
                DdsManagerUiStyle.tabBackground(g,a.x,a.y,a.x+a.w,a.h,6,selected,hover,DdsUiPalette.ROW);
                ScreenRenderCompat.text(g,font,fit(a.label,a.w-18),a.x+9,
                        DdsManagerUiStyle.visualTextY(a.y,a.h,font.lineHeight),0xFFE8F0F2,true);
            }else{
                DdsManagerUiStyle.toolbarButton(g,font,a.label,a.x,a.y,a.w,a.h,hover||a.widget.isFocused(),a.widget.active,selected);
                if(a.label.equals(tr("rename_edit"))||a.label.equals(tr("delete"))||a.label.equals(tr("confirm_delete"))){
                    GuiIconRenderer.draw(g,a.label.equals(tr("rename_edit"))?GuiIconRenderer.PLAN_EDIT:GuiIconRenderer.PLAN_DELETE,
                            a.x+5,a.y+3,14,14,0xFFFFFFFF);
                }
            }
        }
        //#endif
    }

    private void drawGroupHeader(
        //#if MC >= 260100
        //$$ GuiGraphicsExtractor g
        //#elseif MC >= 12000
        GuiGraphics g
        //#elseif MC >= 11600
        //$$ PoseStack g
        //#else
        //$$ Object g
        //#endif
    ){
        int x=layout.groupTabX(),y=layout.groupTabY(),right=x+layout.tabWidth();
        boolean hovered=hit(mouseX,mouseY,x,y,layout.tabWidth(),20);
        DdsManagerUiStyle.tabBackground(g,x,y,right,20,6,view!=View.AREAS,hovered,DdsUiPalette.ROW);
        ScreenRenderCompat.text(g,font,fit(tr("groups"),layout.tabWidth()-58),x+9,
                DdsManagerUiStyle.visualTextY(y,20,font.lineHeight),0xFFE8F0F2,true);
        DdsManagerUiStyle.disclosureArrow(g,right-15,y+6,groupsExpanded,0xFFC4C8D6);
        int addX=layout.groupAddX();
        boolean addHover=hit(mouseX,mouseY,addX,y+1,18,18);
        if(addHover){DdsManagerUiStyle.rounded(g,addX,y+1,addX+18,y+19,4,0xA0356B52);hoverHint=tr("add_group");}
        DdsManagerUiStyle.glyph(g,"plus",addX+3,y+4,0xFFF6E8FF);
    }

    private void iconAction(
        //#if MC >= 260100
        //$$ GuiGraphicsExtractor g,
        //#elseif MC >= 12000
        GuiGraphics g,
        //#elseif MC >= 11600
        //$$ PoseStack g,
        //#else
        //$$ Object g,
        //#endif
        String icon,int x,int y,String hint,boolean allowHover){
        boolean hovered=allowHover&&hit(mouseX,mouseY,x,y,18,18);
        if(hovered){DdsManagerUiStyle.rounded(g,x,y,x+18,y+18,4,0x994B535A);hoverHint=hint;}
        GuiIconRenderer.draw(g,icon,x+2,y+2,14,14,hovered?0xFFFFFFFF:0xFFDCE4E7);
    }

    private void drawGroupTabs(
        //#if MC >= 260100
        //$$ GuiGraphicsExtractor g
        //#elseif MC >= 12000
        GuiGraphics g
        //#elseif MC >= 11600
        //$$ PoseStack g
        //#else
        //$$ Object g
        //#endif
    ){
        int left=layout.sidebarX+11,right=layout.sidebarX+layout.sidebarW-6;
        for(int i=0;i<layout.groupCapacity()&&i+groupOffset<data.groups().size();i++){
            MaterialSourceCatalog.SourceGroup group=data.groups().get(i+groupOffset);
            int top=layout.groupFirstY()+i*21;
            boolean hover=mouseX>=left&&mouseX<right&&mouseY>=top&&mouseY<top+19;
            DdsManagerUiStyle.tabBackground(g,left,top,right,19,5,group.id.equals(selectedGroup),hover,DdsUiPalette.ROW);
            if(!(editingName&&view!=View.AREAS&&group.id.equals(selectedGroup))){
                ScreenRenderCompat.text(g,font,fit(group.name,right-left-46),left+6,top+5,0xFFE8F0F2,false);
                iconAction(g,GuiIconRenderer.PLAN_EDIT,right-40,top,tr("rename_edit"),hover);
                iconAction(g,GuiIconRenderer.PLAN_DELETE,right-20,top,tr("shift_delete"),hover);
            }
        }
    }

    private void drawList(
        //#if MC >= 260100
        //$$ GuiGraphicsExtractor g
        //#elseif MC >= 12000
        GuiGraphics g
        //#elseif MC >= 11600
        //$$ PoseStack g
        //#else
        //$$ Object g
        //#endif
    ){
        int x=layout.leftX,y=layout.contentY;
        int count=listCount();
        String title=tr(assigningGroups?"manage_groups":view==View.AREAS?"areas":view==View.GROUPS?"groups":addingMembers?"manage_members":"members");
        int titleWidth=layout.compact?layout.leftW-24:
                assigningGroups||addingMembers?layout.leftW-165:Math.min(118,layout.leftW/3)-16;
        ScreenRenderCompat.text(g,font,fit(title+" ("+count+")",titleWidth),x+12,y+11,0xFFE8F0F2,true);
        int height=listHeight();
        listScroll.animate(count,height);
        int first=Math.max(0,(int)(listScroll.position()/layout.rowStep));
        int max=Math.min(count,first+height/layout.rowStep+3);
        ScreenRenderCompat.beginScissor(g,layout.cardLeft()-2,layout.listY,layout.cardRight()+2,layout.listY+height);
        for(int i=first;i<max;i++){
            int ry=listScroll.top(layout.listY,i);
            if(ry+layout.rowHeight<=layout.listY||ry>=layout.listY+height)continue;
            boolean selected=assigningGroups?data.groups().get(i).areaIds.contains(selectedArea):addingMembers?group().areaIds.contains(rows().get(i).id):
                    view==View.AREAS?data.areas().get(i).id.equals(selectedArea)
                    :view==View.GROUPS?data.groups().get(i).id.equals(selectedGroup)
                    :rows().get(i).id.equals(selectedMember);
            int left=layout.cardLeft(),width=layout.cardRight()-left;
            boolean hovered=insideList(mouseX,mouseY)&&mouseX<left+width&&mouseY>=ry&&mouseY<ry+layout.rowHeight;
            DdsManagerUiStyle.ruleCardBackground(g,left,ry,left+width,layout.rowHeight,selected,hovered);
            if(assigningGroups){
                MaterialSourceCatalog.SourceGroup target=data.groups().get(i);
                ScreenRenderCompat.text(g,font,fit(target.name,layout.membershipTextRight()-left-10),left+10,
                        DdsManagerUiStyle.visualTextY(ry,layout.rowHeight,font.lineHeight),0xFFFFFFFF,true);
                membershipControl(g,ry,target.areaIds.contains(selectedArea),hovered);
            }else if(view==View.GROUPS){
                MaterialSourceCatalog.SourceGroup target=data.groups().get(i);
                if(!(editingName&&selected)){
                    ScreenRenderCompat.text(g,font,fit(target.name,layout.editX()-left-16),left+10,ry+7,0xFFFFFFFF,true);
                    iconAction(g,GuiIconRenderer.PLAN_EDIT,layout.editX(),layout.actionY(ry),tr("rename_edit"),hovered);
                    iconAction(g,GuiIconRenderer.PLAN_DELETE,layout.deleteX(),layout.actionY(ry),tr("shift_delete"),hovered);
                }
                ScreenRenderCompat.scaledText(g,font,groupState(target)+" | "+target.areaIds.size(),
                        left+10,ry+23,0xFFAEBAC1,0.85F);
            }else{
                MaterialArea area=rows().get(i);
                int titleY=ry+7,swatchY=titleY+(font.lineHeight-8)/2;
                int textRight=addingMembers?layout.membershipTextRight():areaToggleX()-8;
                boolean renaming=editingName&&view==View.AREAS&&selected;
                if(!renaming){
                    DdsManagerUiStyle.rounded(g,left+9,swatchY,left+17,swatchY+8,2,
                            0xFF000000|MaterialAreaRenderPolicy.colorRgb(area.id));
                    ScreenRenderCompat.text(g,font,fit(area.name,textRight-left-23),left+23,titleY,0xFFFFFFFF,true);
                }
                String range=(area.maxX-area.minX+1)+" × "+(area.maxY-area.minY+1)+" × "+(area.maxZ-area.minZ+1);
                ScreenRenderCompat.scaledText(g,font,fit(area.dimension+" | "+range,(int)((textRight-left-10)/0.85F)),
                        left+10,ry+23,0xFFAEBAC1,0.85F);
                if(addingMembers){
                    membershipControl(g,ry,group().areaIds.contains(area.id),hovered);
                }else if(!renaming){
                    int tx=areaToggleX(),ty=layout.switchY(ry);
                    boolean overToggle=hovered&&hit(mouseX,mouseY,tx-2,ty-3,37,20);
                    DdsManagerUiStyle.drawToggle(g,tx,ty,33,14,area.enabled,false,overToggle);
                    if(overToggle)hoverHint=tr(area.withinLimits()?"use_short":"oversized_region");
                    if(view==View.AREAS){
                        iconAction(g,GuiIconRenderer.PLAN_EDIT,layout.editX(),layout.actionY(ry),tr("rename_edit"),hovered);
                        iconAction(g,GuiIconRenderer.PLAN_DELETE,layout.deleteX(),layout.actionY(ry),tr("shift_delete"),hovered);
                    }
                }
            }
        }
        if(count==0)
            ScreenRenderCompat.text(g,font,fit(tr(assigningGroups?"membership_empty_groups":"empty_list"),layout.leftW-24),
                    x+12,layout.listY+14,0xFFBFC3CC,false);
        ScreenRenderCompat.endScissor(g);
        if(listScroll.max(count,height)>0){
            int left=layout.cardRight()+2;
            DdsManagerUiStyle.rounded(g,left,layout.listY,left+4,layout.listY+height,2,0x553B4449);
            int top=listScroll.thumbTop(layout.listY,count,height,height);
            DdsManagerUiStyle.rounded(g,left,top,left+4,top+listScroll.thumbHeight(count,height,height),2,0xFF859A90);
        }
    }

    private void membershipControl(
        //#if MC >= 260100
        //$$ GuiGraphicsExtractor g,
        //#elseif MC >= 12000
        GuiGraphics g,
        //#elseif MC >= 11600
        //$$ PoseStack g,
        //#else
        //$$ Object g,
        //#endif
        int y,boolean member,boolean hovered){
        int x=layout.membershipButtonX(),top=layout.membershipButtonY(y);
        boolean overButton=hovered&&membershipButtonHit(mouseX,mouseY,y);
        String status=fit(tr(member?"member_joined":"member_not_joined"),85);
        ScreenRenderCompat.text(g,font,status,x-8-font.width(status),
                DdsManagerUiStyle.visualTextY(y,layout.rowHeight,font.lineHeight),
                member?0xFFADDDBF:0xFFBFC3CC,false);
        DdsManagerUiStyle.toolbarButton(g,font,tr(member?"leave_group_action":"join_group_action"),
                x,top,MaterialSupplyManagerLayout.MEMBERSHIP_BUTTON_WIDTH,
                MaterialSupplyManagerLayout.MEMBERSHIP_BUTTON_HEIGHT,overButton,true,false);
    }

    private void drawDetails(
        //#if MC >= 260100
        //$$ GuiGraphicsExtractor g
        //#elseif MC >= 12000
        GuiGraphics g
        //#elseif MC >= 11600
        //$$ PoseStack g
        //#else
        //$$ Object g
        //#endif
    ){
        int x=layout.rightX+10,y=layout.contentY,w=layout.rightW-20;
        ScreenRenderCompat.text(g,font,tr(view==View.AREAS?"area_details":
                "group_details"),
                x+2,y+11,0xFFE8F0F2,true);
        MaterialArea area=area();
        MaterialSourceCatalog.SourceGroup group=group();
        if(view==View.AREAS&&area==null||view!=View.AREAS&&group==null){
            ScreenRenderCompat.text(g,font,tr("empty"),x+2,y+48,0xFFBBCAD3,false);
            return;
        }
        if(editingName&&layout.compact)return;
        if(view==View.AREAS){
            String coords="["+area.minX+","+area.minY+","+area.minZ+"] → ["
                    +area.maxX+","+area.maxY+","+area.maxZ+"]";
            if(layout.compact&&layout.h<270){
                detailLine(g,x,y+23,w,tr("name_label"),area.name,0xFFE8F0F2);
            }else{
                detailLine(g,x,y+38,w,tr("name_label"),area.name,0xFFE8F0F2);
                detailLine(g,x,y+61,w,tr("dimension_label"),area.dimension,0xFFBFC3CC);
            }
            if(!layout.compact||layout.h>=300){
                if(layout.compact)detailLine(g,x,y+84,w,tr("bounds_label"),coords,0xFFBFC3CC);
                else{
                    detailLine(g,x,y+84,w,tr("bounds_min_label"),area.minX+", "+area.minY+", "+area.minZ,0xFFBFC3CC);
                    detailLine(g,x,y+107,w,tr("bounds_max_label"),area.maxX+", "+area.maxY+", "+area.maxZ,0xFFBFC3CC);
                    detailLine(g,x,y+153,w,tr("use_label"),tr(!area.withinLimits()?"oversized_region":area.enabled?"active":"inactive"),
                            area.enabled?0xFFADDDBF:0xFFD1B1B1);
                    List<String> names=new ArrayList<>();
                    for(MaterialSourceCatalog.SourceGroup target:data.groups())if(target.areaIds.contains(area.id))names.add(target.name);
                    detailLine(g,x,y+179,w,tr("groups")+":",names.isEmpty()?tr("no_groups"):String.join(" | ",names),0xFFBFC3CC);
                }
            }
        }else{
            detailLine(g,x,y+(layout.compact&&layout.h<270?23:38),w,tr("name_label"),group.name,0xFFE8F0F2);
            if(!layout.compact||layout.h>=270)
                detailLine(g,x,y+61,w,tr("member_count_label"),Integer.toString(group.areaIds.size()),0xFFBFC3CC);
            if(!layout.compact||layout.h>=300)
                detailLine(g,x,y+84,w,tr("group_state_label"),groupState(group),0xFFADDDBF);
            if(!addingMembers&&view==View.MEMBERS&&selectedMember!=null)
                for(MaterialArea member:rows())if(member.id.equals(selectedMember)){
                    detailLine(g,x,y+107,w,tr("member_details"),member.name,0xFFBFC3CC);break;
                }
        }
        if(view==View.AREAS&&!layout.compact)
            //#if MC >= 12111
            ScreenRenderCompat.text(g,font,fit(tr("visibility_local"),w),x,
                    y+205,0xFFBFC3CC,false);
            //#else
            //$$ ScreenRenderCompat.text(g,font,fit(tr("visibility_pending"),w),x,
            //$$         y+205,0xFFBFC3CC,false);
            //#endif
        if(assigningGroups||addingMembers)ScreenRenderCompat.text(g,font,fit(tr("membership_hint"),w),x,
                y+(view==View.AREAS?224:109),0xFFADDDBF,false);
    }

    private void drawFeedback(
        //#if MC >= 260100
        //$$ GuiGraphicsExtractor g
        //#elseif MC >= 12000
        GuiGraphics g
        //#elseif MC >= 11600
        //$$ PoseStack g
        //#else
        //$$ Object g
        //#endif
    ){
        if(feedback.isEmpty())return;
        int x=layout.rightX+10,w=layout.rightW-20;
        int y=layout.detailActionY()-font.lineHeight-6;
        if(!editingName&&(view==View.AREAS||(!addingMembers&&group()!=null&&(view==View.GROUPS||selectedMember!=null))))y-=24;
        if(layout.compact&&!compactDetail)y=layout.footerY-font.lineHeight-4;
        ScreenRenderCompat.text(g,font,fit(feedback,w),x,y,0xFFFFD183,false);
    }

    private void drawHoverHint(
        //#if MC >= 260100
        //$$ GuiGraphicsExtractor g
        //#elseif MC >= 12000
        GuiGraphics g
        //#elseif MC >= 11600
        //$$ PoseStack g
        //#else
        //$$ Object g
        //#endif
    ){
        if(hoverHint.isEmpty())return;
        //#if MC >= 12000
        CarpetRuleNativeTooltip.draw(g,font,Collections.singletonList(MinecraftCompat.literal(hoverHint)),mouseX,mouseY,width,height);
        //#elseif MC >= 11600
        //$$ renderComponentTooltip(g,Collections.singletonList(MinecraftCompat.literal(hoverHint)),mouseX,mouseY);
        //#else
        //$$ renderTooltip(Collections.singletonList(hoverHint),mouseX,mouseY);
        //#endif
    }

    private void detailLine(
        //#if MC >= 260100
        //$$ GuiGraphicsExtractor g,
        //#elseif MC >= 12000
        GuiGraphics g,
        //#elseif MC >= 11600
        //$$ PoseStack g,
        //#else
        //$$ Object g,
        //#endif
        int x,int y,int w,String label,String value,int color){
        int labelW=font.width(label)+7;
        ScreenRenderCompat.text(g,font,label,x+3,y,0xFFBFC3CC,false);
        ScreenRenderCompat.text(g,font,fit(value,Math.max(1,w-labelW-7)),
                x+labelW,y,color,false);
        ScreenRenderCompat.fill(g,x,y+14,x+w,y+15,0x665B676D);
    }

    private void drawFooter(
        //#if MC >= 260100
        //$$ GuiGraphicsExtractor g
        //#elseif MC >= 12000
        GuiGraphics g
        //#elseif MC >= 11600
        //$$ PoseStack g
        //#else
        //$$ Object g
        //#endif
    ){
        String remote=tr("remote_state_"+MaterialSupplyProfileClient.remoteStatusKey());
        if(!layout.compact){
            ScreenRenderCompat.text(g,font,fit(remote,layout.sidebarW-16),layout.sidebarX+8,
                    layout.globalToggleY()-18,0xFFBFC3CC,false);
        }else if(!compactDetail){
            ScreenRenderCompat.text(g,font,fit(remote,layout.w-38),layout.x+19,
                    layout.footerY-2,0xFFBFC3CC,false);
        }
    }

    private static String tr(String key,Object...args){
        return MinecraftCompat.translatable("dds-tweak.material_supply.manager."+key,args).getString();
    }
    @Override public void onClose(){
        if(editingName){
            editingName=false;refresh();
        }else if(assigningGroups){
            toggleGroupAssignment();
        }else if(addingMembers){
            addingMembers=false;selectedMember=null;listScroll.reset();refresh();
        }else if(layout.compact&&compactDetail){
            compactDetail=false;refresh();
        }else if(layout.compact&&view==View.MEMBERS){
            switchTo(View.GROUPS);
        }else MinecraftCompat.setScreen(minecraft,parent);
    }
}
