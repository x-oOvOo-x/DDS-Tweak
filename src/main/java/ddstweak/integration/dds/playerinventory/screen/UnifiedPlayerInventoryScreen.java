package ddstweak.integration.dds.playerinventory.screen;

import ddstweak.gui.MouseButtonHint;
import ddstweak.DDSTweak;
import ddstweak.integration.dds.playerinventory.*;
import ddstweak.integration.dds.playerinventory.menu.UnifiedPlayerInventoryMirrorMenu;
//#if MC >= 12108
import ddstweak.integration.dds.playerinventory.ItemScrollerDirectTransfer;
//#endif
import ddstweak.gui.tooltip.TooltipLine;
//#if MC >= 12106
import ddstweak.gui.tooltip.TooltipContentComponent;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.gui.screens.inventory.tooltip.DefaultTooltipPositioner;
//#endif
import ddstweak.platform.minecraft.MinecraftCompat;
import ddstweak.platform.minecraft.ScreenRenderCompat;
import ddstweak.playerinventory.PlayerInventoryClientActionState;
//#if MC >= 260100
//$$ import net.minecraft.client.gui.GuiGraphicsExtractor;
//#elseif MC >= 12000
import net.minecraft.client.gui.GuiGraphics;
//#elseif MC >= 11600
//$$ import com.mojang.blaze3d.vertex.PoseStack;
//#endif
import net.minecraft.client.gui.components.EditBox;
//#if MC >= 260400
//$$ import net.minecraft.client.gui.components.inventory.SlotWidget;
//#endif
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
//#if MC >= 12109
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
//#endif
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
//#if MC >= 260102
//$$ import net.minecraft.world.inventory.ContainerInput;
//#else
import net.minecraft.world.inventory.ClickType;
//#endif
import java.util.*;
import java.util.function.BooleanSupplier;

/**
 * Shared player-inventory client UI. Source-specific adapters provide context and action binding; vanilla packets own item/data state.
 * 展示统一玩家背包及远程交互界面。
 */
public class UnifiedPlayerInventoryScreen extends AbstractContainerScreen<UnifiedPlayerInventoryMirrorMenu>{
    private static final boolean TRACE=Boolean.getBoolean("ddstweak.playerinventory.trace");
    private static final org.apache.logging.log4j.Logger TRACE_LOG=
            org.apache.logging.log4j.LogManager.getLogger("ddstweak.playerinventory");
    private static final int IMAGE_WIDTH=176,INVENTORY_HEIGHT=267,FIELD_X=77,FIELD_WIDTH=34,FIELD_HEIGHT=18,FIELD_EDIT_HEIGHT=14,FIELD_EDIT_Y=5,ARROW_X=111,ARROW_WIDTH=9,ARROW_HEIGHT=9,ACTION_RIGHT_X=151,ACTION_STEP=22,ATTACK_Y=7,USE_Y=29,INTERVAL_BUTTON_X=ACTION_RIGHT_X-ACTION_STEP,CONTINUOUS_BUTTON_X=ACTION_RIGHT_X,PERSISTENT_Y=61,STOP_X=ACTION_RIGHT_X-ACTION_STEP*2,DROP_ALL_X=ACTION_RIGHT_X-ACTION_STEP,DISCONNECT_X=ACTION_RIGHT_X,HOTBAR_NUMBER_X=7,HOTBAR_NUMBER_Y=161,HOTBAR_NUMBER_WIDTH=18,HOTBAR_NUMBER_HEIGHT=6;
    private static final int TOOLBAR_HEIGHT=8,ENDER_BUTTON_Y=-3,ENDER_SNEAK_X=7,ENDER_DISCONNECT_X=29;
    private static final int BUTTON_WIDTH=18,BUTTON_HEIGHT=18,BUTTON_RENDER_SIZE=20,BUTTON_RENDER_OFFSET=1,ICON_SIZE=16,ICON_ATLAS_WIDTH=160,ICON_ATTACK_INTERVAL=0,ICON_ATTACK_CONTINUOUS=1,ICON_USE_INTERVAL=2,ICON_USE_CONTINUOUS=3,ICON_STOP=4,ICON_DROP=5,ICON_DISCONNECT=6,ICON_SNEAK=9;
    private static final long ONCE_FEEDBACK_NANOS=220_000_000L;
    private static final Identifier INVENTORY_BACKGROUND=id("textures/gui/container/gca_fake_player_inventory.png"),ENDER_BACKGROUND_3=id("textures/gui/container/gca_fake_player_ender_chest_3.png"),ENDER_BACKGROUND_6=id("textures/gui/container/gca_fake_player_ender_chest_6.png"),BUTTON_NORMAL=id("textures/gui/gca/action_button_normal.png"),BUTTON_HOVER=id("textures/gui/gca/action_button_hover.png"),BUTTON_ACTIVE=id("textures/gui/gca/action_button_active.png"),ACTION_ICONS=id("textures/gui/gca/action_icons.png"),INTERVAL_INPUT=id("textures/gui/gca/interval_input.png"),INTERVAL_INPUT_FOCUSED=id("textures/gui/gca/interval_input_focused.png"),INTERVAL_ARROWS=id("textures/gui/gca/interval_arrows.png"),HOTBAR_NUMBERS=id("textures/gui/gca/hotbar_number_buttons.png"),HOTBAR_SELECTED=id("textures/gui/gca/hotbar_selected.png");
    private final List<ActionButton> buttons=new ArrayList<>();private final String legacyTargetName;private LivingEntity targetEntity;private EditBox attackInterval,useInterval;private int lastAttackInterval=-1,lastUseInterval=-1,pressedStepper=-1;private long attackOnceFeedbackUntil,useOnceFeedbackUntil;private boolean syncingIntervalFields;

    public UnifiedPlayerInventoryScreen(UnifiedPlayerInventoryMirrorMenu menu,Inventory inventory,Component title){
        //#if MC >= 260100
        //$$ super(menu,inventory,title,IMAGE_WIDTH,menu.kind()==PlayerInventoryKind.ENDER_CHEST?enderHeight(menu.visualRows()):INVENTORY_HEIGHT);
        //#else
        super(menu,inventory,title);imageWidth=IMAGE_WIDTH;imageHeight=menu.kind()==PlayerInventoryKind.ENDER_CHEST?enderHeight(menu.visualRows()):INVENTORY_HEIGHT;
        //#endif
        //#if MC >= 11600
        titleLabelX=inventoryLabelX=-10000;titleLabelY=inventoryLabelY=-10000;
        //#endif
        legacyTargetName=title.getString();
    }
    private boolean isInventory(){return menu.kind()!=PlayerInventoryKind.ENDER_CHEST;}private boolean isEnder(){return menu.kind()==PlayerInventoryKind.ENDER_CHEST;}

    //#if MC >= 260400
    //$$ @Override public void init(){
    //$$     super.init();buttons.clear();attackInterval=useInterval=null;
    //$$     if(isEnder()){topPos+=TOOLBAR_HEIGHT;updateSlotWidgets();initEnder();}else initInventory();
    //$$ }
    //$$ @Override public void updateSlotWidgets(){
    //$$     List<SlotWidget> widgets=new ArrayList<>();
    //$$     for(Slot slot:menu.slots){
    //$$         // Keep hidden protocol slots in the menu, but never expose them to GUI focus.
    //$$         // 隐藏协议槽位仍保留原索引，但不参与界面焦点与交互。
    //$$         if(slot.x<0||slot.y<0)continue;
    //$$         widgets.add(new SlotWidget(slot,minecraft,imageWidth,leftPos,topPos,SlotWidget.defaultTooltip(minecraft)));
    //$$     }
    //$$     setSlotWidgets(widgets);
    //$$ }
    //#else
    @Override protected void init(){super.init();buttons.clear();attackInterval=useInterval=null;if(isEnder()){topPos+=TOOLBAR_HEIGHT;initEnder();}else initInventory();}
    //#endif
    private void initInventory(){attackInterval=createIntervalBox(leftPos+FIELD_X,topPos+ATTACK_Y+FIELD_EDIT_Y,tr("dds-tweak.fakeplayer.attack.interval"));useInterval=createIntervalBox(leftPos+FIELD_X,topPos+USE_Y+FIELD_EDIT_Y,tr("dds-tweak.fakeplayer.use.interval"));attackInterval.setResponder(this::onAttackIntervalChanged);
        //#if MC >= 11700
        addRenderableWidget(attackInterval);
        //#else
        //$$ addButton(attackInterval);
        //#endif
        useInterval.setResponder(this::onUseIntervalChanged);
        //#if MC >= 11700
        addRenderableWidget(useInterval);
        //#else
        //$$ addButton(useInterval);
        //#endif
        Component attackIntervalTip=MouseButtonHint.LEFT.label(tr("dds-tweak.fakeplayer.action.attack_interval_hint")),attackContinuousTip=MouseButtonHint.LEFT.label(tr("dds-tweak.fakeplayer.action.attack_continuous_hint"));
        Component useIntervalTip=MouseButtonHint.LEFT.label(tr("dds-tweak.fakeplayer.action.use_interval_hint")),useIntervalActiveTip=MouseButtonHint.LEFT.label(tr("dds-tweak.fakeplayer.action.use_interval_active_hint"));
        Component useContinuousTip=MouseButtonHint.LEFT.label(tr("dds-tweak.fakeplayer.action.use_continuous_hint")),useContinuousActiveTip=MouseButtonHint.LEFT.label(tr("dds-tweak.fakeplayer.action.use_continuous_active_hint"));
        addButton(INTERVAL_BUTTON_X,ATTACK_Y,ICON_ATTACK_INTERVAL,EnumSet.of(PlayerInventoryAction.ATTACK_INTERVAL,PlayerInventoryAction.STOP_ATTACK),menu::isAttackIntervalActive,this::toggleAttackInterval,attackIntervalTip,MouseButtonHint.LEFT.label(tr("dds-tweak.fakeplayer.action.attack_interval_active_hint")));
        addButton(CONTINUOUS_BUTTON_X,ATTACK_Y,ICON_ATTACK_CONTINUOUS,EnumSet.of(PlayerInventoryAction.ATTACK_CONTINUOUS,PlayerInventoryAction.STOP_ATTACK),menu::isAttackContinuousActive,this::toggleAttackContinuous,attackContinuousTip,MouseButtonHint.LEFT.label(tr("dds-tweak.fakeplayer.action.attack_continuous_active_hint")));
        addButton(INTERVAL_BUTTON_X,USE_Y,ICON_USE_INTERVAL,EnumSet.of(PlayerInventoryAction.USE_INTERVAL,PlayerInventoryAction.STOP_USE),menu::isUseIntervalActive,this::toggleUseInterval,useIntervalTip,useIntervalActiveTip);
        addButton(CONTINUOUS_BUTTON_X,USE_Y,ICON_USE_CONTINUOUS,EnumSet.of(PlayerInventoryAction.USE_CONTINUOUS,PlayerInventoryAction.STOP_USE),menu::isUseContinuousActive,this::toggleUseContinuous,useContinuousTip,useContinuousActiveTip);
        addButton(STOP_X,PERSISTENT_Y,ICON_STOP,Collections.singleton(PlayerInventoryAction.STOP_ALL),()->false,this::stopAll,tr("dds-tweak.fakeplayer.action.stop_all"));
        addButton(DROP_ALL_X,PERSISTENT_Y,ICON_DROP,Collections.singleton(PlayerInventoryAction.DROP_ALL),()->false,()->send(PlayerInventoryAction.DROP_ALL,0),tr("dds-tweak.fakeplayer.action.drop_all"));
        addButton(DISCONNECT_X,PERSISTENT_Y,ICON_DISCONNECT,Collections.singleton(PlayerInventoryAction.DISCONNECT),()->false,()->send(PlayerInventoryAction.DISCONNECT,0),tr("dds-tweak.fakeplayer.action.disconnect"));initializeIntervalFields();}
    private void initEnder(){
        addButton(ENDER_SNEAK_X,ENDER_BUTTON_Y,ICON_SNEAK,Collections.singleton(PlayerInventoryAction.TOGGLE_SNEAK),menu::isSneakingActive,this::toggleSneak,tr("dds-tweak.fakeplayer.ender.sneak"),tr("dds-tweak.fakeplayer.ender.unsneak"));
        addButton(ENDER_DISCONNECT_X,ENDER_BUTTON_Y,ICON_DISCONNECT,Collections.singleton(PlayerInventoryAction.DISCONNECT),()->false,()->send(PlayerInventoryAction.DISCONNECT,0),tr("dds-tweak.fakeplayer.action.disconnect"));
    }

    private EditBox createIntervalBox(int x,int y,Component narration){
        //#if MC >= 12108
        EditBox box=new EditBox(font,x,y,FIELD_WIDTH,FIELD_EDIT_HEIGHT,narration);box.setCentered(true);
        //#else
        //$$ EditBox box=new LegacyCenteredEditBox(x,y,narration);
        //#endif
        //#if MC < 260102
        box.setFilter(UnifiedPlayerInventoryScreen::isValidIntervalText);
        //#endif
        box.setMaxLength(10);box.setBordered(false);return box;
    }
    //#if MC < 12108
    //$$ private final class LegacyCenteredEditBox extends EditBox{
    //#if MC >= 11600
    //$$     LegacyCenteredEditBox(int x,int y,Component narration){super(font,x,y,FIELD_WIDTH,FIELD_EDIT_HEIGHT,narration);}
    //#else
    //$$     LegacyCenteredEditBox(int x,int y,Component narration){super(font,x,y,FIELD_WIDTH,FIELD_EDIT_HEIGHT,narration.getString());}
    //#endif
    //$$     private int centerOffset(){return Math.max(0,(getWidth()-font.width(getValue()))/2);}
    //#if MC >= 12000
    //$$     @Override public void renderWidget(GuiGraphics g,int mouseX,int mouseY,float partialTick){int x=getX(),offset=centerOffset();setX(x+offset);try{super.renderWidget(g,mouseX,mouseY,partialTick);}finally{setX(x);}}
    //#elseif MC >= 11904
    //$$     @Override public void renderWidget(PoseStack g,int mouseX,int mouseY,float partialTick){int x=getX(),offset=centerOffset();setX(x+offset);try{super.renderWidget(g,mouseX,mouseY,partialTick);}finally{setX(x);}}
    //#elseif MC >= 11600
    //$$     @Override public void renderButton(PoseStack g,int mouseX,int mouseY,float partialTick){int oldX=this.x,offset=centerOffset();this.x=oldX+offset;try{super.renderButton(g,mouseX,mouseY,partialTick);}finally{this.x=oldX;}}
    //#else
    //$$     @Override public void renderButton(int mouseX,int mouseY,float partialTick){int oldX=this.x,offset=centerOffset();this.x=oldX+offset;try{super.renderButton(mouseX,mouseY,partialTick);}finally{this.x=oldX;}}
    //#endif
    //$$     @Override public void onClick(double mouseX,double mouseY){super.onClick(mouseX-centerOffset(),mouseY);}
    //$$ }
    //#endif

    private void addButton(int x,int y,int icon,Set<PlayerInventoryAction> required,BooleanSupplier selected,Runnable action,Component tip){addButton(x,y,icon,required,selected,action,tip,tip);}private void addButton(int x,int y,int icon,Set<PlayerInventoryAction> required,BooleanSupplier selected,Runnable action,Component off,Component on){buttons.add(new ActionButton(leftPos+x,topPos+y,icon,required,selected,action,off,on));}
    //#if MC >= 11700
    @Override protected void containerTick(){super.containerTick();if(isInventory()){syncActionAvailability();syncIntervalFields();}}
    //#else
    //$$ @Override public void tick(){super.tick();if(isInventory()){syncActionAvailability();syncIntervalFields();}}
    //#endif
    //#if MC >= 260400
    //$$ @Override public void extractRenderState(GuiGraphicsExtractor g){super.extractRenderState(g);int mouseX=g.mouseX(),mouseY=g.mouseY();List<TooltipLine> tooltip=controlTooltip(mouseX,mouseY);if(tooltip!=null)renderControlTooltip(g,mouseX,mouseY,tooltip);}
    //$$ @Override public void extractBackground(GuiGraphicsExtractor g){super.extractBackground(g);int mouseX=g.mouseX(),mouseY=g.mouseY();if(isEnder())renderEnderBg(g,mouseX,mouseY);else renderInventoryBg(g,mouseX,mouseY);}
    //#elseif MC >= 260100
    //$$ @Override public void extractRenderState(GuiGraphicsExtractor g,int mouseX,int mouseY,float partialTick){super.extractRenderState(g,mouseX,mouseY,partialTick);List<TooltipLine> tooltip=controlTooltip(mouseX,mouseY);if(tooltip!=null)renderControlTooltip(g,mouseX,mouseY,tooltip);}
    //$$ @Override public void extractBackground(GuiGraphicsExtractor g,int mouseX,int mouseY,float partialTick){super.extractBackground(g,mouseX,mouseY,partialTick);if(isEnder())renderEnderBg(g,mouseX,mouseY);else renderInventoryBg(g,mouseX,mouseY);}
    //#elseif MC >= 12000
    @Override public void render(GuiGraphics g,int mouseX,int mouseY,float partialTick){
        //#if MC < 12002
        //$$ renderBackground(g);
        //#endif
        super.render(g,mouseX,mouseY,partialTick);
        renderTooltip(g,mouseX,mouseY);
        List<TooltipLine> tooltip=controlTooltip(mouseX,mouseY);
        if(tooltip!=null)renderControlTooltip(g,mouseX,mouseY,tooltip);
    }
    @Override protected void renderBg(GuiGraphics g,float partialTick,int mouseX,int mouseY){if(isEnder())renderEnderBg(g,mouseX,mouseY);else renderInventoryBg(g,mouseX,mouseY);}
    //#elseif MC >= 11700
    //$$ @Override public void render(PoseStack g,int mouseX,int mouseY,float partialTick){renderBackground(g);super.render(g,mouseX,mouseY,partialTick);renderTooltip(g,mouseX,mouseY);List<TooltipLine> tooltip=controlTooltip(mouseX,mouseY);if(tooltip!=null)renderControlTooltip(g,mouseX,mouseY,tooltip);}
    //$$ @Override protected void renderBg(PoseStack g,float partialTick,int mouseX,int mouseY){if(isEnder())renderEnderBg(g,mouseX,mouseY);else renderInventoryBg(g,mouseX,mouseY);}
    //#elseif MC >= 11600
    //$$ @Override public void render(PoseStack g,int mouseX,int mouseY,float partialTick){renderBackground(g);super.render(g,mouseX,mouseY,partialTick);renderTooltip(g,mouseX,mouseY);List<TooltipLine> tooltip=controlTooltip(mouseX,mouseY);if(tooltip!=null)renderControlTooltip(g,mouseX,mouseY,tooltip);}
    //$$ @Override protected void renderBg(PoseStack g,float partialTick,int mouseX,int mouseY){if(isEnder())renderEnderBg(g,mouseX,mouseY);else renderInventoryBg(g,mouseX,mouseY);}
    //#else
    //$$ @Override public void render(int mouseX,int mouseY,float partialTick){renderBackground();super.render(mouseX,mouseY,partialTick);renderTooltip(mouseX,mouseY);List<TooltipLine> tooltip=controlTooltip(mouseX,mouseY);if(tooltip!=null)renderControlTooltip(null,mouseX,mouseY,tooltip);}
    //$$ @Override protected void renderBg(float partialTick,int mouseX,int mouseY){if(isEnder())renderEnderBg(null,mouseX,mouseY);else renderInventoryBg(null,mouseX,mouseY);}
    //#endif
    private void renderInventoryBg(
        //#if MC >= 260100
        //$$ GuiGraphicsExtractor g,
        //#elseif MC >= 12000
        GuiGraphics g,
        //#elseif MC >= 11600
        //$$ PoseStack g,
        //#else
        //$$ Object g,
        //#endif
        int mouseX,int mouseY){blit(g,INVENTORY_BACKGROUND,leftPos,topPos,imageWidth,imageHeight);renderInventoryControls(g,mouseX,mouseY);renderTargetPlayer(g,mouseX,mouseY);if(menu.kind()==PlayerInventoryKind.INVENTORY)drawSelectedHotbar(g);renderButtons(g,mouseX,mouseY);renderTargetName(g);}
    private void renderTargetName(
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
        if(menu.targetType()==PlayerInventoryTargetType.FAKE)return;
        String name=menu.context().targetName();
        if(name==null||name.trim().isEmpty())return;
        String label=menu.context().targetState()==PlayerInventoryTargetState.OFFLINE
                ?tr("dds-tweak.playerinventory.offline_name",name).getString():name;
        int max=86;
        if(font.width(label)>max){
            while(!label.isEmpty()&&font.width(label+"…")>max)label=label.substring(0,label.length()-1);
            label+="…";
        }
        ScreenRenderCompat.text(g,font,label,leftPos+78,topPos+18,0x404040,false);
    }
    private void renderEnderBg(
        //#if MC >= 260100
        //$$ GuiGraphicsExtractor g,
        //#elseif MC >= 12000
        GuiGraphics g,
        //#elseif MC >= 11600
        //$$ PoseStack g,
        //#else
        //$$ Object g,
        //#endif
        int mouseX,int mouseY){int panelTop=topPos-TOOLBAR_HEIGHT;Identifier background=menu.visualRows()==6?ENDER_BACKGROUND_6:ENDER_BACKGROUND_3;blitRegion(g,background,leftPos,panelTop,0,0,IMAGE_WIDTH,imageHeight,IMAGE_WIDTH,imageHeight);renderButtons(g,mouseX,mouseY);}
    private void renderInventoryControls(
        //#if MC >= 260100
        //$$ GuiGraphicsExtractor g,
        //#elseif MC >= 12000
        GuiGraphics g,
        //#elseif MC >= 11600
        //$$ PoseStack g,
        //#else
        //$$ Object g,
        //#endif
        int mouseX,int mouseY){if(attackInterval!=null&&MinecraftCompat.isWidgetVisible(attackInterval)){blit(g,attackInterval.isFocused()?INTERVAL_INPUT_FOCUSED:INTERVAL_INPUT,leftPos+FIELD_X,topPos+ATTACK_Y,FIELD_WIDTH,FIELD_HEIGHT);renderArrows(g,ATTACK_Y,0);}if(useInterval!=null&&MinecraftCompat.isWidgetVisible(useInterval)){blit(g,useInterval.isFocused()?INTERVAL_INPUT_FOCUSED:INTERVAL_INPUT,leftPos+FIELD_X,topPos+USE_Y,FIELD_WIDTH,FIELD_HEIGHT);renderArrows(g,USE_Y,2);}if(showHotbarControls())for(int i=0;i<9;i++){int x=leftPos+HOTBAR_NUMBER_X+i*18,y=topPos+HOTBAR_NUMBER_Y,state=menu.selectedTargetHotbarSlot()==i?2:inside(mouseX,mouseY,x,y,HOTBAR_NUMBER_WIDTH,HOTBAR_NUMBER_HEIGHT)?1:0;blitRegion(g,HOTBAR_NUMBERS,x,y,i*HOTBAR_NUMBER_WIDTH,state*HOTBAR_NUMBER_HEIGHT,HOTBAR_NUMBER_WIDTH,HOTBAR_NUMBER_HEIGHT,162,18);}}
    private boolean showHotbarControls(){
        //#if MC >= 12111
        return menu.kind()==PlayerInventoryKind.INVENTORY||menu.kind()==PlayerInventoryKind.CONTROLLER;
        //#else
        //$$ return canUse(PlayerInventoryAction.SELECT_HOTBAR);
        //#endif
    }
    private void renderArrows(
        //#if MC >= 260100
        //$$ GuiGraphicsExtractor g,
        //#elseif MC >= 12000
        GuiGraphics g,
        //#elseif MC >= 11600
        //$$ PoseStack g,
        //#else
        //$$ Object g,
        //#endif
        int rowY,int base){int x=leftPos+ARROW_X,y=topPos+rowY;blitRegion(g,INTERVAL_ARROWS,x,y,pressedStepper==base?ARROW_WIDTH:0,0,ARROW_WIDTH,ARROW_HEIGHT,18,18);blitRegion(g,INTERVAL_ARROWS,x,y+ARROW_HEIGHT,pressedStepper==base+1?ARROW_WIDTH:0,ARROW_HEIGHT,ARROW_WIDTH,ARROW_HEIGHT,18,18);}
    private void renderTargetPlayer(
        //#if MC >= 260100
        //$$ GuiGraphicsExtractor g,
        //#elseif MC >= 12000
        GuiGraphics g,
        //#elseif MC >= 11600
        //$$ PoseStack g,
        //#else
        //$$ Object g,
        //#endif
        int mouseX,int mouseY){LivingEntity target=findTargetPlayer();if(target==null)return;
        //#if MC >= 260400
        //$$ net.minecraft.client.gui.screens.social.EntityPortraitWidget.extractEntityInInventoryFollowsMouse(g,leftPos+26,topPos+8,leftPos+75,topPos+78,30F,0.0625F,target);
        //#elseif MC >= 260100
        //$$ InventoryScreen.extractEntityInInventoryFollowsMouse(g,leftPos+26,topPos+8,leftPos+75,topPos+78,30,0.0625F,mouseX,mouseY,target);
        //#elseif MC >= 12002
        InventoryScreen.renderEntityInInventoryFollowsMouse(g,leftPos+26,topPos+8,leftPos+75,topPos+78,30,0.0625F,mouseX,mouseY,target);
        //#elseif MC >= 11904
        //$$ InventoryScreen.renderEntityInInventoryFollowsMouse(g,leftPos+51,topPos+75,30,(float)(leftPos+51-mouseX),(float)(topPos+25-mouseY),target);
        //#else
        //$$ InventoryScreen.renderEntityInInventory(leftPos+51,topPos+75,30,(float)(leftPos+51-mouseX),(float)(topPos+25-mouseY),target);
        //#endif
    }
    private void renderButtons(
        //#if MC >= 260100
        //$$ GuiGraphicsExtractor g,
        //#elseif MC >= 12000
        GuiGraphics g,
        //#elseif MC >= 11600
        //$$ PoseStack g,
        //#else
        //$$ Object g,
        //#endif
        int mouseX,int mouseY){for(ActionButton b:buttons){if(!visible(b))continue;
        //#if MC >= 12111
        boolean enabled=supported(b),active=b.isSelected(),pulse=onceFeedback(b)&&canUse(onceAction(b)),hovered=enabled&&!active&&!pulse&&b.contains(mouseX,mouseY);
        //#else
        //$$ boolean enabled=supported(b),active=enabled&&b.isSelected(),pulse=enabled&&onceFeedback(b),hovered=enabled&&!active&&!pulse&&b.contains(mouseX,mouseY);
        //#endif
        Identifier background=pulse?(active?BUTTON_NORMAL:BUTTON_ACTIVE):active?BUTTON_ACTIVE:hovered?BUTTON_HOVER:BUTTON_NORMAL;int o=BUTTON_RENDER_OFFSET;blit(g,background,b.x-o,b.y-o,BUTTON_RENDER_SIZE,BUTTON_RENDER_SIZE);renderActionIcon(g,b.icon,b.x+1,b.y+1);}}
    private void drawSelectedHotbar(
        //#if MC >= 260100
        //$$ GuiGraphicsExtractor g
        //#elseif MC >= 12000
        GuiGraphics g
        //#elseif MC >= 11600
        //$$ PoseStack g
        //#else
        //$$ Object g
        //#endif
    ){Slot slot=selectedTargetHotbarSlot();if(slot!=null)blit(g,HOTBAR_SELECTED,leftPos+slot.x-2,topPos+slot.y-2,20,20);}

    // The preprocess root is 1.21.11 (GLFW: left=0, right=1).
    // Minecraft 26.3 uses SDL mouse ids (left=1, right=3).
    private static boolean leftClick(int button){
        //#if MC >= 260300
        //$$ return button==1;
        //#else
        return button==0;
        //#endif
    }
    private static boolean rightClick(int button){
        //#if MC >= 260300
        //$$ return button==3;
        //#else
        return button==1;
        //#endif
    }

    /**
     * Handle the menu's native QUICK_MOVE gesture for equipment transfer.
     * Shift+左键由容器屏幕解析为 QUICK_MOVE；在这里按真实菜单槽位处理，
     * 不再依赖鼠标坐标、按钮编号或事件修饰键的二次判断。
     */
    public boolean ddsTweak$tryManualEquipmentQuickMove(int sourceId){
        if(menu.kind()!=PlayerInventoryKind.INVENTORY
                ||menu.targetType()==PlayerInventoryTargetType.REAL
                ||menu.context().targetState()==PlayerInventoryTargetState.OFFLINE
                ||minecraft.player==null||minecraft.gameMode==null
                ||minecraft.player.containerMenu!=menu
                ||!MinecraftCompat.carried(menu,minecraft.player).isEmpty()
                ||sourceId<0||sourceId>=menu.slots.size())return false;

        Slot source=menu.getSlot(sourceId);
        if(!source.hasItem()||!source.mayPickup(minecraft.player))return false;

        PlayerInventorySlotRole role=menu.slotRole(sourceId);
        ItemStack stack=source.getItem();
        int destinationId=-1;
        boolean equipping=PlayerInventorySlotPolicy.isQuickEquipSourceRole(role);
        if(equipping){
            destinationId=PlayerInventorySlotPolicy.equipmentMenuSlot(
                    menu.context().layoutId(),equipmentIndex(stack));
            if(destinationId<0||destinationId>=menu.slots.size()
                    ||menu.slotRole(destinationId)!=PlayerInventorySlotRole.EQUIPMENT)return false;
            Slot destination=menu.getSlot(destinationId);
            if(destination.hasItem()||!destination.mayPlace(stack))return false;
        }else if(role==PlayerInventorySlotRole.EQUIPMENT){
            // Unequip to the viewing player's own inventory, never to a control slot.
            for(int id=menu.viewerMainStart();id<menu.viewerEnd();id++){
                PlayerInventorySlotRole viewerRole=menu.slotRole(id);
                if(viewerRole!=PlayerInventorySlotRole.VIEWER_MAIN
                        &&viewerRole!=PlayerInventorySlotRole.VIEWER_HOTBAR)continue;
                Slot candidate=menu.getSlot(id);
                if(!candidate.hasItem()&&candidate.mayPlace(stack)){
                    destinationId=id;
                    break;
                }
            }
            if(destinationId<0)return false;
        }else return false;

        boolean returnRemainder=equipping&&stack.getCount()>1;
        if(TRACE)TRACE_LOG.info("quick_equip_transfer source={} target={} role={} equip={} layout={} item_count={}",
                sourceId,destinationId,role,equipping,menu.context().layoutId(),stack.getCount());
        // Use the same vanilla PICKUP packet path as the existing direct-transfer adapter.
        pickup(sourceId,0);
        pickup(destinationId,returnRemainder?1:0);
        if(returnRemainder)pickup(sourceId,0);
        return true;
    }

    private int equipmentIndex(ItemStack stack){
        if(stack.getItem()==Items.SHIELD)return 4;
        net.minecraft.world.entity.EquipmentSlot slot=
                MinecraftCompat.equipmentSlotForItem(stack,minecraft.player);
        switch(slot){
            case HEAD:return 0;
            case CHEST:return 1;
            case LEGS:return 2;
            case FEET:return 3;
            default:return -1;
        }
    }

    private void pickup(int menuId,int button){
        //#if MC >= 260102
        //$$ minecraft.gameMode.handleContainerInput(menu.containerId,menuId,button,ContainerInput.PICKUP,minecraft.player);
        //#else
        minecraft.gameMode.handleInventoryMouseClick(menu.containerId,menuId,button,ClickType.PICKUP,minecraft.player);
        //#endif
    }

    private boolean blocksInvalidEquipmentPlacement(Slot slot,int button,boolean swap){
        if(slot==null||minecraft.player==null)return false;
        int slotId=menu.slots.indexOf(slot);
        if(slotId<0||menu.slotRole(slotId)!=PlayerInventorySlotRole.EQUIPMENT)return false;
        if(swap){
            if(button<0||button>40)return true;
            ItemStack incoming=MinecraftCompat.playerInventory(minecraft).getItem(button);
            return !incoming.isEmpty()&&!slot.mayPlace(incoming);
        }
        ItemStack carried=MinecraftCompat.carried(menu,minecraft.player);
        return !carried.isEmpty()&&!slot.mayPlace(carried);
    }

    //#if MC >= 260400
    //$$ @Override public void slotClicked(SlotWidget widget,int slotId,int button,ContainerInput type){
    //$$     Slot slot=widget==null?null:widget.slot();
    //$$     if(TRACE&&type==ContainerInput.QUICK_MOVE)TRACE_LOG.info(
    //$$             "quick_move_slot_click slot={} role={} layout={} menu_active={} carried_empty={}",
    //$$             slotId,slotId>=0&&slotId<menu.slots.size()?menu.slotRole(slotId):PlayerInventorySlotRole.UNKNOWN,
    //$$             menu.context().layoutId(),minecraft.player!=null&&minecraft.player.containerMenu==menu,
    //$$             minecraft.player!=null&&MinecraftCompat.carried(menu,minecraft.player).isEmpty());
    //$$     if(type==ContainerInput.QUICK_MOVE&&button==0&&MinecraftCompat.shiftDown(minecraft)&&ddsTweak$tryManualEquipmentQuickMove(slotId))return;
    //$$     if(blocksInvalidEquipmentPlacement(slot,button,type==ContainerInput.SWAP))return;
    //$$     super.slotClicked(widget,slotId,button,type);
    //$$ }
    //#elseif MC >= 260102
    //$$ @Override protected void slotClicked(Slot slot,int slotId,int button,ContainerInput type){
    //$$     if(TRACE&&type==ContainerInput.QUICK_MOVE)TRACE_LOG.info(
    //$$             "quick_move_slot_click slot={} role={} layout={} menu_active={} carried_empty={}",
    //$$             slotId,slotId>=0&&slotId<menu.slots.size()?menu.slotRole(slotId):PlayerInventorySlotRole.UNKNOWN,
    //$$             menu.context().layoutId(),minecraft.player!=null&&minecraft.player.containerMenu==menu,
    //$$             minecraft.player!=null&&MinecraftCompat.carried(menu,minecraft.player).isEmpty());
    //$$     if(type==ContainerInput.QUICK_MOVE&&button==0&&MinecraftCompat.shiftDown(minecraft)&&ddsTweak$tryManualEquipmentQuickMove(slotId))return;
    //$$     if(blocksInvalidEquipmentPlacement(slot,button,type==ContainerInput.SWAP))return;
    //$$     super.slotClicked(slot,slotId,button,type);
    //$$ }
    //#else
    @Override protected void slotClicked(Slot slot,int slotId,int button,ClickType type){
        if(TRACE&&type==ClickType.QUICK_MOVE)TRACE_LOG.info(
                "quick_move_slot_click slot={} role={} layout={} menu_active={} carried_empty={}",
                slotId,slotId>=0&&slotId<menu.slots.size()?menu.slotRole(slotId):PlayerInventorySlotRole.UNKNOWN,
                menu.context().layoutId(),minecraft.player!=null&&minecraft.player.containerMenu==menu,
                minecraft.player!=null&&MinecraftCompat.carried(menu,minecraft.player).isEmpty());
        if(type==ClickType.QUICK_MOVE&&button==0&&MinecraftCompat.shiftDown(minecraft)&&ddsTweak$tryManualEquipmentQuickMove(slotId))return;
        if(blocksInvalidEquipmentPlacement(slot,button,type==ClickType.SWAP))return;
        super.slotClicked(slot,slotId,button,type);
    }
    //#endif

    //#if MC >= 12109
    @Override public boolean mouseClicked(MouseButtonEvent e,boolean doubleClick){
        if(TRACE)TRACE_LOG.info("ui_pointer source={} target={} x={} y={} button={} shift={} hovered_slot={} focused={}",
                menu.context().source(),menu.context().targetName(),e.x(),e.y(),e.button(),
                //#if MC >= 260400
                //$$ e.hasShiftDown(),getHoveredSlot()==null?-1:menu.slots.indexOf(getHoveredSlot().slot()),isIntervalFieldEditing());
                //#else
                e.hasShiftDown(),hoveredSlot==null?-1:menu.slots.indexOf(hoveredSlot),isIntervalFieldEditing());
                //#endif
        //#if MC >= 12108
        ItemScrollerDirectTransfer.cancelOnManualClick(menu);
        //#endif
        int button=e.button();
        if(leftClick(button)&&isInventory()&&(pressIntervalStepper(e.x(),e.y())||pressHotbarNumber(e.x(),e.y())))return true;
        if((leftClick(button)||rightClick(button))&&pressActionButton(e.x(),e.y(),button))return true;
        return super.mouseClicked(e,doubleClick);
    }@Override public boolean mouseReleased(MouseButtonEvent e){if(leftClick(e.button()))pressedStepper=-1;return super.mouseReleased(e);}@Override public boolean keyPressed(KeyEvent e){if(isInventory()&&isIntervalFieldEditing())return super.keyPressed(e);if(isInventory()&&trySelectHotbar(e))return true;return super.keyPressed(e);}
    //#if MC >= 260400
    //$$ private boolean trySelectHotbar(KeyEvent e){if(getHoveredSlot()!=null||getFocusedSlotWidget()!=null||!canUse(PlayerInventoryAction.SELECT_HOTBAR))return false;for(int i=0;i<minecraft.options.keyHotbarSlots.length;i++)if(minecraft.options.keyHotbarSlots[i].matches(e)){selectHotbar(i);return true;}return false;}
    //#else
    private boolean trySelectHotbar(KeyEvent e){if(hoveredSlot!=null||!canUse(PlayerInventoryAction.SELECT_HOTBAR))return false;for(int i=0;i<minecraft.options.keyHotbarSlots.length;i++)if(minecraft.options.keyHotbarSlots[i].matches(e)){selectHotbar(i);return true;}return false;}
    //#endif
    //#else
    //$$ @Override public boolean mouseClicked(double x,double y,int button){
    //$$     if(TRACE)TRACE_LOG.info("ui_pointer source={} target={} x={} y={} button={} shift={} hovered_slot={} focused={}",
    //$$             menu.context().source(),menu.context().targetName(),x,y,button,
    //$$             MinecraftCompat.shiftDown(minecraft),hoveredSlot==null?-1:menu.slots.indexOf(hoveredSlot),isIntervalFieldEditing());
    //#if MC >= 12108
    //$$     ItemScrollerDirectTransfer.cancelOnManualClick(menu);
    //#endif
    //$$     if(leftClick(button)&&isInventory()&&(pressIntervalStepper(x,y)||pressHotbarNumber(x,y)))return true;
    //$$     if((leftClick(button)||rightClick(button))&&pressActionButton(x,y,button))return true;
    //$$     return super.mouseClicked(x,y,button);
    //$$ }
    //$$ @Override public boolean mouseReleased(double x,double y,int button){
    //$$     if(leftClick(button))pressedStepper=-1;
    //$$     return super.mouseReleased(x,y,button);
    //$$ }
    //$$ @Override public boolean keyPressed(int key,int scan,int modifiers){
    //$$     if(isInventory()&&isIntervalFieldEditing())return super.keyPressed(key,scan,modifiers);
    //$$     if(isInventory()&&trySelectHotbar(key,scan))return true;
    //$$     return super.keyPressed(key,scan,modifiers);
    //$$ }
    //$$ private boolean trySelectHotbar(int key,int scan){if(hoveredSlot!=null||!canUse(PlayerInventoryAction.SELECT_HOTBAR))return false;for(int i=0;i<minecraft.options.keyHotbarSlots.length;i++)if(minecraft.options.keyHotbarSlots[i].matches(key,scan)){selectHotbar(i);return true;}return false;}
    //#endif

    private boolean pressIntervalStepper(double x,double y){return attackInterval!=null&&attackInterval.active&&pressStepper(x,y,ATTACK_Y,true,0)||useInterval!=null&&useInterval.active&&pressStepper(x,y,USE_Y,false,2);}private boolean pressStepper(double mx,double my,int rowY,boolean attack,int base){int x=leftPos+ARROW_X,y=topPos+rowY;if(inside(mx,my,x,y,ARROW_WIDTH,ARROW_HEIGHT)){pressedStepper=base;stepInterval(attack,1);return true;}if(inside(mx,my,x,y+ARROW_HEIGHT,ARROW_WIDTH,ARROW_HEIGHT)){pressedStepper=base+1;stepInterval(attack,-1);return true;}return false;}
    private void stepInterval(boolean attack,int delta){EditBox box=attack?attackInterval:useInterval;long next=(long)readInterval(box)+delta;int v=(int)Math.max(PlayerInventoryBehaviorV1.MIN_INTERVAL,Math.min((long)PlayerInventoryBehaviorV1.MAX_INTERVAL,next));setFieldValue(box,v);rememberInterval(attack,v);if(attack)lastAttackInterval=v;else lastUseInterval=v;}private boolean pressHotbarNumber(double mx,double my){if(!canUse(PlayerInventoryAction.SELECT_HOTBAR))return false;for(int i=0;i<9;i++)if(inside(mx,my,leftPos+HOTBAR_NUMBER_X+i*18,topPos+HOTBAR_NUMBER_Y,HOTBAR_NUMBER_WIDTH,HOTBAR_NUMBER_HEIGHT)){selectHotbar(i);return true;}return false;}private boolean pressActionButton(double mx,double my,int button){
        for(ActionButton b:buttons){
            if(!visible(b)||!b.contains(mx,my))continue;
            if(TRACE){
                PlayerInventoryAction action=leftClick(button)?buttonAction(b):onceAction(b);
                TRACE_LOG.info("ui_click source={} kind={} target={} identity={} mouse_button={} icon={} selected={} action={} menu_supported={} carpet_supported={} transport={} attack_mode={} use_mode={}",
                        menu.context().source(),menu.kind(),menu.context().targetName(),menu.targetType(),button,b.icon,
                        b.isSelected(),action,action!=null&&menu.supports(action),
                        action!=null&&ddstweak.integration.carpet.playerinventory.CarpetPlayerCommandBridge.supports(action),
                        menu.canSendActions(),menu.attackMode(),menu.useMode());
            }
            if(leftClick(button)){if(supported(b))b.press();return true;}
            PlayerInventoryAction once=onceAction(b);
            if(once!=null&&canUse(once))sendOnce(once);
            return true;
        }
        return false;
    }private static PlayerInventoryAction onceAction(ActionButton b){if(b==null)return null;return b.icon==ICON_ATTACK_CONTINUOUS?PlayerInventoryAction.ATTACK_ONCE:b.icon==ICON_USE_CONTINUOUS?PlayerInventoryAction.USE_ONCE:null;}private void sendOnce(PlayerInventoryAction action){if(!send(action,0))return;long until=System.nanoTime()+ONCE_FEEDBACK_NANOS;if(action==PlayerInventoryAction.ATTACK_ONCE){attackOnceFeedbackUntil=until;menu.predictAttackOnce();}else if(action==PlayerInventoryAction.USE_ONCE){useOnceFeedbackUntil=until;menu.predictUseOnce();}}private boolean onceFeedback(ActionButton button){long now=System.nanoTime();return button.icon==ICON_ATTACK_CONTINUOUS?now<attackOnceFeedbackUntil:button.icon==ICON_USE_CONTINUOUS&&now<useOnceFeedbackUntil;}
    private boolean isIntervalFieldEditing(){return attackInterval!=null&&attackInterval.canConsumeInput()||useInterval!=null&&useInterval.canConsumeInput();}private void selectHotbar(int slot){if(send(PlayerInventoryAction.SELECT_HOTBAR,slot+1))menu.predictSelectedHotbar(slot);}
    private List<TooltipLine> controlTooltip(int mx,int my){
        if(isInventory()){
            if(attackInterval!=null&&MinecraftCompat.isWidgetVisible(attackInterval)&&inside(mx,my,leftPos+FIELD_X,topPos+ATTACK_Y,FIELD_WIDTH,FIELD_HEIGHT))return Collections.singletonList(TooltipLine.description(intervalFieldTooltip(true)));
            if(useInterval!=null&&MinecraftCompat.isWidgetVisible(useInterval)&&inside(mx,my,leftPos+FIELD_X,topPos+USE_Y,FIELD_WIDTH,FIELD_HEIGHT))return Collections.singletonList(TooltipLine.description(intervalFieldTooltip(false)));
            for(int y:new int[]{ATTACK_Y,USE_Y}){
                if(y==ATTACK_Y&&(attackInterval==null||!MinecraftCompat.isWidgetVisible(attackInterval))||y==USE_Y&&(useInterval==null||!MinecraftCompat.isWidgetVisible(useInterval)))continue;
                int x=leftPos+ARROW_X,py=topPos+y;
                if(inside(mx,my,x,py,ARROW_WIDTH,ARROW_HEIGHT))return Collections.singletonList(TooltipLine.description(tr("dds-tweak.fakeplayer.interval.increase")));
                if(inside(mx,my,x,py+ARROW_HEIGHT,ARROW_WIDTH,ARROW_HEIGHT))return Collections.singletonList(TooltipLine.description(tr("dds-tweak.fakeplayer.interval.decrease")));
            }
            if(canUse(PlayerInventoryAction.SELECT_HOTBAR))for(int i=0;i<9;i++)
                if(inside(mx,my,leftPos+HOTBAR_NUMBER_X+i*18,topPos+HOTBAR_NUMBER_Y,HOTBAR_NUMBER_WIDTH,HOTBAR_NUMBER_HEIGHT))
                    return commandTooltip(tr("dds-tweak.fakeplayer.hotbar.select",i+1),PlayerInventoryAction.SELECT_HOTBAR,i+1);
        }
        for(ActionButton b:buttons)if(visible(b)&&b.contains(mx,my)){
            //#if MC >= 12111
            return supported(b)||b.isSelected()||onceAction(b)!=null&&canUse(onceAction(b))
                    ?actionTooltip(b):Arrays.asList(TooltipLine.description(b.tooltip()),TooltipLine.description(unavailableReason(buttonAction(b))));
            //#else
            //$$ return supported(b)?actionTooltip(b):Arrays.asList(TooltipLine.description(b.tooltip()),TooltipLine.description(MinecraftCompat.grayTranslatable("dds-tweak.fakeplayer.action.unavailable")));
            //#endif
        }
        return null;
    }

    private void renderControlTooltip(
        //#if MC >= 260100
        //$$ GuiGraphicsExtractor graphics,
        //#elseif MC >= 12000
        GuiGraphics graphics,
        //#elseif MC >= 11600
        //$$ PoseStack graphics,
        //#else
        //$$ Object graphics,
        //#endif
        int mouseX,int mouseY,List<TooltipLine> lines){
        if(lines==null||lines.isEmpty())return;
        List<Component> legacy=TooltipLine.components(lines);
        //#if MC >= 12106
        boolean hasCommand=false;
        for(TooltipLine line:lines)if(line.kind==TooltipLine.Kind.COMMAND){hasCommand=true;break;}
        if(hasCommand){
            TooltipContentComponent content=new TooltipContentComponent(lines,font);
            if(content.getHeight(font)+8<=height){
                graphics.nextStratum();
                List<ClientTooltipComponent> components=Collections.singletonList(content);
                //#if MC >= 260400
                //$$ graphics.tooltip(font,components,mouseX,mouseY,DefaultTooltipPositioner.INSTANCE,null,0);
                //#elseif MC >= 260300
                //$$ graphics.tooltip(font,components,mouseX,mouseY,DefaultTooltipPositioner.INSTANCE,null,false);
                //#elseif MC >= 260100
                //$$ graphics.tooltip(font,components,mouseX,mouseY,DefaultTooltipPositioner.INSTANCE,null);
                //#else
                graphics.renderTooltip(font,components,mouseX,mouseY,DefaultTooltipPositioner.INSTANCE,null);
                //#endif
                return;
            }
        }
        //#endif
        //#if MC >= 260100
        //$$ graphics.setTooltipForNextFrame(font,legacy,Optional.empty(),mouseX,mouseY);
        //#elseif MC >= 12106
        List<ClientTooltipComponent> fallbackComponents=new ArrayList<>();
        for(Component line:legacy)fallbackComponents.add(ClientTooltipComponent.create(line.getVisualOrderText()));
        graphics.nextStratum();
        graphics.renderTooltip(font,fallbackComponents,mouseX,mouseY,DefaultTooltipPositioner.INSTANCE,null);
        //#elseif MC >= 12000
        //$$ graphics.renderTooltip(font,legacy,Optional.<net.minecraft.world.inventory.tooltip.TooltipComponent>empty(),mouseX,mouseY);
        //#elseif MC >= 11700
        //$$ renderTooltip(graphics,legacy,Optional.empty(),mouseX,mouseY);
        //#elseif MC >= 11600
        //$$ renderComponentTooltip(graphics,legacy,mouseX,mouseY);
        //#else
        //$$ renderTooltip(legacyTooltip(lines),mouseX,mouseY);
        //#endif
    }

    private List<TooltipLine> actionTooltip(ActionButton button){
        PlayerInventoryAction action;
        switch(button.icon){
            case ICON_ATTACK_INTERVAL:action=buttonAction(button);break;
            case ICON_ATTACK_CONTINUOUS:action=buttonAction(button);break;
            case ICON_USE_INTERVAL:action=buttonAction(button);break;
            case ICON_USE_CONTINUOUS:action=buttonAction(button);break;
            case ICON_STOP:action=PlayerInventoryAction.STOP_ALL;break;
            case ICON_DROP:action=isEnder()?null:PlayerInventoryAction.DROP_ALL;break;
            case ICON_DISCONNECT:action=PlayerInventoryAction.DISCONNECT;break;
            case ICON_SNEAK:action=PlayerInventoryAction.TOGGLE_SNEAK;break;
            default:action=null;
        }
        int value;
        switch(button.icon){
            case ICON_ATTACK_INTERVAL:value=currentInterval(true);break;
            case ICON_USE_INTERVAL:value=currentInterval(false);break;
            case ICON_SNEAK:value=menu.isSneakingActive()?0:1;break;
            default:value=0;
        }
        List<TooltipLine> lines=new ArrayList<>();
        //#if MC >= 12111
        boolean noExactStop=button.isSelected()
                &&(action==PlayerInventoryAction.STOP_ATTACK||action==PlayerInventoryAction.STOP_USE)
                &&!canUse(action);
        lines.add(TooltipLine.description(noExactStop?tr(canUse(PlayerInventoryAction.STOP_ALL)
                ?"dds-tweak.fakeplayer.action.active_stop_all_only"
                :"dds-tweak.fakeplayer.action.active_no_stop"):button.tooltip()));
        if(!supported(button)&&!noExactStop)lines.add(TooltipLine.description(unavailableReason(action)));
        //#else
        //$$ lines.add(TooltipLine.description(button.tooltip()));
        //#endif
        PlayerInventoryAction once=onceAction(button);
        if(once!=null&&canUse(once)){
            PlayerInventoryAction continuous=button.icon==ICON_ATTACK_CONTINUOUS?PlayerInventoryAction.ATTACK_CONTINUOUS:PlayerInventoryAction.USE_CONTINUOUS;
            //#if MC >= 12111
            appendCommandTooltip(lines,noExactStop?PlayerInventoryAction.STOP_ALL:button.isSelected()?action:continuous,0);
            //#else
            //$$ appendCommandTooltip(lines,button.isSelected()?action:continuous,0);
            //#endif
            lines.add(TooltipLine.spacer());
            if(button.icon==ICON_USE_CONTINUOUS)
                lines.add(TooltipLine.description(MouseButtonHint.RIGHT.label(tr("dds-tweak.fakeplayer.action.use_once_hint"))));
            else
                lines.add(TooltipLine.description(MouseButtonHint.RIGHT.label(tr("dds-tweak.fakeplayer.action.attack_once_hint"))));
            appendCommandTooltip(lines,once,0);
            return lines;
        }
        //#if MC >= 12111
        appendCommandTooltip(lines,noExactStop?PlayerInventoryAction.STOP_ALL:action,value);
        //#else
        //$$ appendCommandTooltip(lines,action,value);
        //#endif
        return lines;
    }
    private Component unavailableReason(PlayerInventoryAction action){
        //#if MC >= 12111
        if(menu.context().targetState()==PlayerInventoryTargetState.OFFLINE)
            return MinecraftCompat.grayTranslatable("dds-tweak.fakeplayer.action.target_offline");
        if(!ddstweak.integration.carpet.playerinventory.CarpetPlayerCommandBridge.validTargetName(menu.context().targetName()))
            return MinecraftCompat.grayTranslatable("dds-tweak.fakeplayer.action.target_unresolved");
        if((action==PlayerInventoryAction.STOP_ATTACK||action==PlayerInventoryAction.STOP_USE)
                &&!ddstweak.integration.carpet.playerinventory.CarpetPlayerCommandBridge.supports(action))
            return MinecraftCompat.grayTranslatable("dds-tweak.fakeplayer.action.exact_stop_unavailable");
        //#endif
        return MinecraftCompat.grayTranslatable("dds-tweak.fakeplayer.action.unavailable");
    }

    private List<TooltipLine> commandTooltip(Component base,PlayerInventoryAction action,int value){
        List<TooltipLine> lines=new ArrayList<>();lines.add(TooltipLine.description(base));appendCommandTooltip(lines,action,value);return lines;
    }
    private void appendCommandTooltip(List<TooltipLine> lines,PlayerInventoryAction action,int value){
        if(action==null||!ddstweak.integration.carpet.playerinventory.CarpetPlayerCommandBridge.supports(action))return;
        String command=ddstweak.integration.carpet.playerinventory.CarpetPlayerCommandBridge.commandFor(menu.context().targetName(),action,value);
        if(command!=null)lines.add(TooltipLine.command(MinecraftCompat.grayLiteral("/"+command)));
    }
    private Slot selectedTargetHotbarSlot(){int i=menu.selectedTargetHotbarSlot();return i>=0&&i<=8?menu.getSlot(menu.targetHotbarStart()+i):null;}private static boolean inside(double mx,double my,int x,int y,int w,int h){return mx>=x&&mx<x+w&&my>=y&&my<y+h;}

    private void onAttackIntervalChanged(String s){onIntervalChanged(s,true);}private void onUseIntervalChanged(String s){onIntervalChanged(s,false);}
    private void onIntervalChanged(String text,boolean attack){
        if(syncingIntervalFields)return;
        //#if MC >= 260102
        //$$ if(!isValidIntervalText(text)){EditBox box=attack?attackInterval:useInterval;String clean=digitsOnly(text);syncingIntervalFields=true;try{if(box!=null&&!clean.equals(box.getValue()))box.setValue(clean);}finally{syncingIntervalFields=false;}return;}
        //#endif
        Integer v=parseInterval(text);if(v==null)return;rememberInterval(attack,v);if(attack)lastAttackInterval=v;else lastUseInterval=v;int mode=attack?menu.attackMode():menu.useMode();if(mode!=PlayerInventoryBehaviorV1.MODE_NONE)selectInterval(attack,v);
    }
    private void toggleAttackInterval(){toggleInterval(true);}private void toggleUseInterval(){toggleInterval(false);}
    private void toggleInterval(boolean attack){
        if(attack?menu.isAttackIntervalActive():menu.isUseIntervalActive()){stopActive(attack);return;}
        selectInterval(attack,currentInterval(attack));
    }
    private void toggleAttackContinuous(){toggleContinuous(true);}private void toggleUseContinuous(){toggleContinuous(false);}
    private void toggleContinuous(boolean attack){
        if(attack?menu.isAttackContinuousActive():menu.isUseContinuousActive()){stopActive(attack);return;}
        PlayerInventoryAction action=attack?PlayerInventoryAction.ATTACK_CONTINUOUS:PlayerInventoryAction.USE_CONTINUOUS;
        if(send(action,0)){if(attack)menu.predictAttackContinuous();else menu.predictUseContinuous();}
    }
    private void stopActive(boolean attack){
        PlayerInventoryAction action=stopAction(attack);
        if(!canUse(action)||!send(action,0))return;
        if(attack)menu.predictStopAttack();
        else menu.predictStopUse();
    }
    private void selectInterval(boolean attack,int interval){int v=PlayerInventoryBehaviorV1.clampInterval(interval);PlayerInventoryAction action=attack?PlayerInventoryAction.ATTACK_INTERVAL:PlayerInventoryAction.USE_INTERVAL;if(send(action,v)){if(attack)menu.predictAttackInterval(v);else menu.predictUseInterval(v);}}private void stopAll(){if(send(PlayerInventoryAction.STOP_ALL,0))menu.predictStopAll();}private void toggleSneak(){boolean next=!menu.isSneakingActive();if(send(PlayerInventoryAction.TOGGLE_SNEAK,next?1:0))menu.predictSneaking(next);}
    private void syncActionAvailability(){
        boolean transport=menu.canSendActions();
        //#if MC >= 12111
        // Tick values are local editor settings. Editing them does not send a
        // command; starting an interval still requires a valid target and server
        // authorization. Never disable the editor because Brigadier hid a command.
        boolean editable=menu.context().targetState()!=PlayerInventoryTargetState.OFFLINE;
        //#endif
        if(attackInterval!=null){
            //#if MC >= 12111
            MinecraftCompat.setWidgetVisible(attackInterval,true);
            attackInterval.active=editable;
            //#else
            //$$ boolean enabled=transport&&menu.supports(PlayerInventoryAction.ATTACK_INTERVAL);
            //$$ MinecraftCompat.setWidgetVisible(attackInterval,enabled);
            //$$ attackInterval.active=enabled;
            //#endif
        }
        if(useInterval!=null){
            //#if MC >= 12111
            MinecraftCompat.setWidgetVisible(useInterval,true);
            useInterval.active=editable;
            //#else
            //$$ boolean enabled=transport&&menu.supports(PlayerInventoryAction.USE_INTERVAL);
            //$$ MinecraftCompat.setWidgetVisible(useInterval,enabled);
            //$$ useInterval.active=enabled;
            //#endif
        }
    }
    private void initializeIntervalFields(){syncActionAvailability();syncingIntervalFields=true;try{lastAttackInterval=initialInterval(true);lastUseInterval=initialInterval(false);setFieldValue(attackInterval,lastAttackInterval);setFieldValue(useInterval,lastUseInterval);}finally{syncingIntervalFields=false;}}
    private int initialInterval(boolean attack){return PlayerInventoryBehaviorV1.clampInterval(attack?menu.attackInterval():menu.useInterval());}
    private void syncIntervalFields(){syncingIntervalFields=true;try{lastAttackInterval=syncIntervalField(attackInterval,true,lastAttackInterval);lastUseInterval=syncIntervalField(useInterval,false,lastUseInterval);}finally{syncingIntervalFields=false;}}
    private int syncIntervalField(EditBox box,boolean attack,int old){if(box==null||box.isFocused()||!(attack?menu.isAttackIntervalActive():menu.isUseIntervalActive()))return old;int v=PlayerInventoryBehaviorV1.clampInterval(attack?menu.attackInterval():menu.useInterval());if(v!=old)setFieldValue(box,v);return v;}
    private Component intervalFieldTooltip(boolean attack){return tr("dds-tweak.fakeplayer.interval.tooltip",PlayerInventoryBehaviorV1.MIN_INTERVAL,PlayerInventoryBehaviorV1.MAX_INTERVAL);}
    private static void setFieldValue(EditBox box,int v){if(box!=null)box.setValue(Integer.toString(v));}private static int readInterval(EditBox box){if(box==null)return PlayerInventoryBehaviorV1.DEFAULT_INTERVAL;Integer v=parseInterval(box.getValue());return v==null?PlayerInventoryBehaviorV1.DEFAULT_INTERVAL:v;}private static Integer parseInterval(String text){if(!isValidIntervalText(text)||text.isEmpty())return null;try{return PlayerInventoryBehaviorV1.clampInterval(Integer.parseInt(text));}catch(NumberFormatException ignored){return null;}}private static boolean isValidIntervalText(String text){if(text==null||text.length()>10)return false;for(int i=0;i<text.length();i++)if(!Character.isDigit(text.charAt(i)))return false;return true;}private static String digitsOnly(String text){if(text==null||text.isEmpty())return "";StringBuilder out=new StringBuilder(Math.min(10,text.length()));for(int i=0;i<text.length()&&out.length()<10;i++){char c=text.charAt(i);if(Character.isDigit(c))out.append(c);}return out.toString();}
    private int currentInterval(boolean attack){EditBox box=attack?attackInterval:useInterval;return box==null?PlayerInventoryBehaviorV1.clampInterval(attack?menu.attackInterval():menu.useInterval()):readInterval(box);}
    private void rememberInterval(boolean attack,int value){PlayerInventoryClientActionState.State state=PlayerInventoryClientActionState.forContext(menu.context());if(attack)state.rememberAttackInterval(value);else state.rememberUseInterval(value);}
    private boolean canUse(PlayerInventoryAction action){return menu.canSendActions()&&menu.supports(action);}
    private boolean visible(ActionButton button){
        //#if MC >= 12111
        // A recognized Provider menu owns the same controls for REAL/FAKE/UNKNOWN.
        // Render even when identity or online state is unresolved; supports() and
        // the server decide if an operation can execute. Offline remains disabled.
        return true;
        //#else
        //$$ return menu.targetType()==PlayerInventoryTargetType.FAKE&&(isEnder()||supported(button));
        //#endif
    }
    private boolean supported(ActionButton button){
        //#if MC >= 12111
        return canUse(buttonAction(button));
        //#else
        //$$ if(!menu.canSendActions())return false;
        //$$ for(PlayerInventoryAction action:button.required)if(!menu.supports(action))return false;
        //$$ return true;
        //#endif
    }
    /** A selected action can only be toggled off by a genuinely supported exact-stop route. */
    private PlayerInventoryAction stopAction(boolean attack){
        return attack?PlayerInventoryAction.STOP_ATTACK:PlayerInventoryAction.STOP_USE;
    }
    /** Start and cancel have independent capabilities. */
    private PlayerInventoryAction buttonAction(ActionButton button){
        switch(button.icon){
            case ICON_ATTACK_INTERVAL:return button.isSelected()?stopAction(true):PlayerInventoryAction.ATTACK_INTERVAL;
            case ICON_ATTACK_CONTINUOUS:return button.isSelected()?stopAction(true):PlayerInventoryAction.ATTACK_CONTINUOUS;
            case ICON_USE_INTERVAL:return button.isSelected()?stopAction(false):PlayerInventoryAction.USE_INTERVAL;
            case ICON_USE_CONTINUOUS:return button.isSelected()?stopAction(false):PlayerInventoryAction.USE_CONTINUOUS;
            default:return button.required.iterator().next();
        }
    }
    private LivingEntity findTargetPlayer(){if(targetEntity!=null)return targetEntity;if(minecraft==null||minecraft.level==null)return null;PlayerInventoryContext c=menu.context();UUID id=c.targetUuid();String name=c.targetName();if(id!=null)for(Player p:minecraft.level.players())if(id.equals(p.getUUID()))return targetEntity=p;if(!name.trim().isEmpty())for(Player p:minecraft.level.players())if(p.getName().getString().equals(name)||p.getDisplayName().getString().equals(name))return targetEntity=p;for(Player p:minecraft.level.players())if(p.getName().getString().equals(legacyTargetName))return targetEntity=p;return null;}private boolean send(PlayerInventoryAction action,int value){
        boolean acceptedForSending=menu.send(action,value);
        if(TRACE)TRACE_LOG.info("ui_send source={} target={} action={} value={} sent={} attack_mode={} use_mode={}",
                menu.context().source(),menu.context().targetName(),action,value,acceptedForSending,
                menu.attackMode(),menu.useMode());
        return acceptedForSending;
    }
    private static int enderHeight(int rows){return 114+rows*18+TOOLBAR_HEIGHT;}
    private static List<String> legacyTooltip(List<TooltipLine> tooltip){List<String> lines=new ArrayList<String>(tooltip.size());for(TooltipLine line:tooltip)if(line.kind!=TooltipLine.Kind.SPACER&&line.kind!=TooltipLine.Kind.DIVIDER)lines.add(line.component.getString());return lines;}
    private static Component tr(String key,Object...args){return MinecraftCompat.translatable(key,args);}

    private static void blit(
        //#if MC >= 260100
        //$$ GuiGraphicsExtractor g,
        //#elseif MC >= 12000
        GuiGraphics g,
        //#elseif MC >= 11600
        //$$ PoseStack g,
        //#else
        //$$ Object g,
        //#endif
        Identifier t,int x,int y,int w,int h){
        ScreenRenderCompat.blit(g,t,x,y,0,0,w,h,w,h);
    }
    private static void blitRegion(
        //#if MC >= 260100
        //$$ GuiGraphicsExtractor g,
        //#elseif MC >= 12000
        GuiGraphics g,
        //#elseif MC >= 11600
        //$$ PoseStack g,
        //#else
        //$$ Object g,
        //#endif
        Identifier t,int x,int y,int u,int v,int w,int h,int tw,int th){
        ScreenRenderCompat.blit(g,t,x,y,u,v,w,h,tw,th);
    }
    private static void renderActionIcon(
        //#if MC >= 260100
        //$$ GuiGraphicsExtractor g,
        //#elseif MC >= 12000
        GuiGraphics g,
        //#elseif MC >= 11600
        //$$ PoseStack g,
        //#else
        //$$ Object g,
        //#endif
        int icon,int x,int y){if(icon<0||icon*ICON_SIZE>=ICON_ATLAS_WIDTH)return;blitRegion(g,ACTION_ICONS,x,y,icon*ICON_SIZE,0,ICON_SIZE,ICON_SIZE,ICON_ATLAS_WIDTH,ICON_SIZE);}private static Identifier id(String path){return MinecraftCompat.id(DDSTweak.MOD_ID,path);}
    private static final class ActionButton{final int x,y,icon;final Set<PlayerInventoryAction> required;private final BooleanSupplier selected;private final Runnable action;private final Component inactiveTooltip,activeTooltip;ActionButton(int x,int y,int icon,Set<PlayerInventoryAction> required,BooleanSupplier selected,Runnable action,Component inactiveTooltip,Component activeTooltip){this.x=x;this.y=y;this.icon=icon;this.required=Collections.unmodifiableSet(EnumSet.copyOf(required));this.selected=selected;this.action=action;this.inactiveTooltip=inactiveTooltip;this.activeTooltip=activeTooltip;}boolean contains(double mouseX,double mouseY){return mouseX>=x&&mouseX<x+BUTTON_WIDTH&&mouseY>=y&&mouseY<y+BUTTON_HEIGHT;}boolean isSelected(){return selected.getAsBoolean();}Component tooltip(){return isSelected()?activeTooltip:inactiveTooltip;}void press(){action.run();}}
}
