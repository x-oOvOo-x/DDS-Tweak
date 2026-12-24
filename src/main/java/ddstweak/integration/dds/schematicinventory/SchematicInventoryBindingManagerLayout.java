package ddstweak.integration.dds.schematicinventory;

/** DT 风格库存绑定管理器的固定逻辑布局。 */
public final class SchematicInventoryBindingManagerLayout {
    public static final int WIDTH = 960, HEIGHT = 540;
    public static final int ROW_HEIGHT = 36, ROW_GAP = 6, ROW_STRIDE = ROW_HEIGHT + ROW_GAP;

    public final int width = WIDTH, height = HEIGHT;
    public final int leftX = 14, leftWidth = 300;
    public final int rightX = 322, rightWidth = 624;
    public final int headerRuleY = 46;
    public final int panelY = 58, panelHeight = 416;
    public final int panelHeaderRuleY = 86;
    public final int placementListX = 24, placementListY = 96;
    public final int placementListWidth = 280, placementListHeight = 364;
    public final int areaListX = 336, areaListY = 160, areaListWidth = 596, areaListHeight = 300;
    public final int modeX = 336, modeY = placementListY, modeButtonWidth = 194, modeButtonHeight = 22, modeGap = 6;
    public final int descriptionX = 336, descriptionY = 70, descriptionWidth = 596;
    public final int descriptionDetailWidth = 250, descriptionGap = 16;
    public final int areaTitleY = 136, areaListRuleY = 154;
    public final int matchResultY = areaListY;
    public final int footerRuleY = 486, footerY = 498, footerTextX = 14, footerTextY = 506, footerTextWidth = 640;
    public final int applyX = 740, applyWidth = 100, cancelX = 846, cancelWidth = 100, footerButtonHeight = 20;

    private SchematicInventoryBindingManagerLayout() {}

    public static SchematicInventoryBindingManagerLayout of(int screenWidth, int screenHeight) {
        if (screenWidth != WIDTH || screenHeight != HEIGHT)
            throw new IllegalArgumentException("Inventory manager requires the DT virtual canvas");
        return new SchematicInventoryBindingManagerLayout();
    }

    public int modeButtonX(int index) {
        if (index < 0 || index > 2) throw new IndexOutOfBoundsException(index);
        return modeX + index * (modeButtonWidth + modeGap);
    }
}
