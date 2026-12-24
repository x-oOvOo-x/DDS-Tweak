package ddstweak.integration.dds.fakeplayerdistance;

//#if MC >= 12111
import ddstweak.gui.SharedScreenBackground;
import ddstweak.gui.GuiIconRenderer;
import ddstweak.platform.minecraft.MinecraftCompat;
import ddstweak.platform.minecraft.ScreenRenderCompat;
//#if MC >= 260100
//$$ import net.minecraft.client.gui.GuiGraphicsExtractor;
//#else
import net.minecraft.client.gui.GuiGraphics;
//#endif
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.screens.Screen;

/** Compact, non-pausing editor. Done/Esc never revert accepted edits. */
final class FakePlayerDistanceScreen extends Screen {
    private static final String KEY = "dds-tweak.fakePlayerDistance.";
    private static final String[] FIELDS = {"loading", "simulation"};
    private FakePlayerDistanceClient.Session session;
    private final Button[] controls = new Button[6];
    private final DistanceSlider[] sliders = new DistanceSlider[2];
    private Button reset, previous, next, chooser, preview;
    private EditBox search;
    private final Button[] choices = new Button[5];
    private boolean choosing;
    private int scroll;
    private List<FakePlayerDistanceClient.Target> filterSource = List.of(), filterResult = List.of();
    private String filterQuery = "";
    FakePlayerDistanceScreen(FakePlayerDistanceClient.Session session) {
        super(MinecraftCompat.translatable(KEY + "title"));
        this.session = session;
    }
    void replaceSession(FakePlayerDistanceClient.Session next) {
        session = next;
        choosing = false;
        scroll = 0;
        syncButtons();
    }

    @Override public boolean isPauseScreen() { return false; }
    private int panelWidth() { return Math.min(340, Math.max(160, width - 16)); }
    private int left() { return (width - panelWidth()) / 2; }
    private int top() { return Math.max(4, (height - 254) / 2); }
    private int row(int i) { return top() + 80 + 52 * i; }
    private int trackLeft() { return left() + 24; }
    private int trackRight() { return left() + panelWidth() - 80; }
    private int trackY(int i) { return row(i) + 12; }

    @Override protected void init() {
        int x = left(), y = top(), w = panelWidth();
        previous = addRenderableWidget(button(x, y + 23, 20, "<", () -> cycle(-1)));
        chooser = addRenderableWidget(button(x + 24, y + 23, w - 48, session.target.name(), () -> {
            choosing = !choosing;
            scroll = 0;
            if (choosing) search.setValue("");
            syncButtons();
            if (choosing) setFocused(search);
        }));
        next = addRenderableWidget(button(x + w - 20, y + 23, 20, ">", () -> cycle(1)));
        for (int i = 0; i < 2; i++) {
            final int field = i;
            sliders[i] = addRenderableWidget(new DistanceSlider(field));
            controls[i * 3] = addRenderableWidget(button(left(), trackY(i), 20, "-", () -> step(field, -1)));
            controls[i * 3 + 1] = addRenderableWidget(button(trackRight() + 4, trackY(i), 20, "+", () -> step(field, 1)));
            controls[i * 3 + 2] = addRenderableWidget(button(trackRight() + 28, trackY(i), 52,
                    tr("inherit"), () -> FakePlayerDistanceClient.change(session, FIELDS[field], FakePlayerDistanceClient.INHERIT)));
        }
        preview = addRenderableWidget(button(x, y + 198, w, tr("previewOff"), () -> {
            FakePlayerDistancePreview.toggle(minecraft, session.target.tracked(minecraft));
            syncButtons();
        }));
        reset = addRenderableWidget(button(left(), top() + 230, 20, "", () -> {
            if (MinecraftCompat.shiftDown(minecraft)) FakePlayerDistanceClient.change(session, "reset", FakePlayerDistanceClient.INHERIT);
        }));
        addRenderableWidget(button(left() + panelWidth() - 76, top() + 230, 76, tr("done"), this::onClose));
        search = addRenderableWidget(new EditBox(font, x + 24, y + 47, w - 48, 20, MinecraftCompat.literal(tr("search"))));
        search.setMaxLength(64);
        search.setResponder(value -> { scroll = 0; syncButtons(); });
        for (int i = 0; i < choices.length; i++) {
            final int row = i;
            choices[i] = addRenderableWidget(button(x + 24, y + 70 + i * 21, w - 48, "", () -> pick(row)));
        }
        syncButtons();
    }
    private Button button(int x, int y, int w, String label, Runnable action) {
        return Button.builder(MinecraftCompat.literal(label), ignored -> action.run()).bounds(x, y, w, 20).build();
    }
    private List<FakePlayerDistanceClient.Target> filtered() {
        String query = search == null ? "" : search.getValue().toLowerCase(Locale.ROOT);
        var source = FakePlayerDistanceClient.targets(session);
        if (filterSource != source || !filterQuery.equals(query)) {
            filterSource = source;
            filterQuery = query;
            filterResult = source.stream().filter(t -> t.name().toLowerCase(Locale.ROOT).contains(query)).toList();
        }
        return filterResult;
    }
    private void cycle(int offset) {
        List<FakePlayerDistanceClient.Target> list = FakePlayerDistanceClient.targets(session);
        for (int i = 0; i < list.size(); i++) if (session.target.same(list.get(i))) {
            FakePlayerDistanceClient.switchTarget(session, list.get(Math.floorMod(i + offset, list.size())));
            return;
        }
    }
    private void pick(int row) {
        var list = filtered();
        int index = scroll + row;
        if (index >= list.size()) return;
        choosing = false;
        FakePlayerDistanceClient.switchTarget(session, list.get(index));
        syncButtons();
    }
    private String fit(String value, int max) {
        if (font.width(value) <= max) return value;
        return font.plainSubstrByWidth(value, Math.max(0, max - font.width("…"))) + "…";
    }
    private void syncButtons() {
        if (chooser == null || search == null) return;
        boolean ready = session.ready();
        boolean multi = FakePlayerDistanceClient.targets(session).size() > 1;
        previous.active = next.active = ready && multi && !choosing;
        chooser.active = ready && (multi || choosing);
        chooser.setMessage(MinecraftCompat.literal(fit(session.target.name() + (choosing ? "  ▲" : "  ▼"), panelWidth() - 60)));
        for (Button control : controls) if (control != null) { control.active = ready && !choosing; MinecraftCompat.setWidgetVisible(control,!choosing); }
        for (DistanceSlider slider : sliders) if (slider != null) slider.sync(ready && !choosing);
        if (reset != null) reset.active = ready && !choosing && MinecraftCompat.shiftDown(minecraft);
        var player = session.target.tracked(minecraft);
        preview.active = ready && !choosing && FakePlayerDistancePreview.canToggle(player);
        MinecraftCompat.setWidgetVisible(preview,!choosing);
        preview.setMessage(MinecraftCompat.literal(tr(player == null ? "previewUnavailable"
                : FakePlayerDistancePreview.selected(player) ? "previewOn" : "previewOff")));
        MinecraftCompat.setWidgetVisible(search,choosing);
        search.active = choosing;
        if (!choosing) search.setFocused(false);
        var list = choosing ? filtered() : List.<FakePlayerDistanceClient.Target>of();
        scroll = Math.max(0, Math.min(scroll, Math.max(0, list.size() - choices.length)));
        for (int i = 0; i < choices.length; i++) {
            Button choice = choices[i];
            if (choice == null) continue;
            MinecraftCompat.setWidgetVisible(choice,choosing && scroll + i < list.size());
            choice.active = ready && MinecraftCompat.isWidgetVisible(choice);
            if (MinecraftCompat.isWidgetVisible(choice)) {
                var target = list.get(scroll + i);
                choice.setMessage(MinecraftCompat.literal(fit(target.name() + " · " + target.dimension(), panelWidth() - 60)));
            }
        }
    }
    @Override public void tick() { syncButtons(); }
    private void step(int index, int amount) {
        if (!session.ready()) return;
        int value = session.configured(FIELDS[index]);
        if (value == FakePlayerDistanceClient.INHERIT) value = session.projected(FIELDS[index]);
        change(index, value + amount);
    }
    private void change(int index, int value) {
        if (session.ready()) FakePlayerDistanceClient.change(session, FIELDS[index],
                Math.max(session.state.min(), Math.min(session.state.max(), value)));
    }
    private boolean overTrack(int index, double x, double y) {
        return x >= trackLeft() && x < trackRight() && y >= trackY(index) && y < trackY(index) + 20;
    }

    /** Vanilla owns mouse capture and focus; the existing colored track stays custom.
     * 原版控件负责拖动及焦点，保留原有彩色轨道。 */
    private final class DistanceSlider extends AbstractSliderButton {
        private final int field;

        DistanceSlider(int field) {
            super(trackLeft(), trackY(field), trackRight() - trackLeft(), 20,
                    MinecraftCompat.literal(tr(FIELDS[field])), 0);
            this.field = field;
        }

        void sync(boolean enabled) {
            active = enabled;
            visible = enabled;
            if (!enabled) {
                setFocused(false);
                return;
            }
            int configured = session.configured(FIELDS[field]);
            int shown = configured == FakePlayerDistanceClient.INHERIT ? session.projected(FIELDS[field]) : configured;
            value = Math.max(0, Math.min(1, (double) (shown - session.state.min())
                    / (session.state.max() - session.state.min())));
            updateMessage();
        }

        @Override protected void applyValue() {
            if (!session.ready() || choosing) return;
            change(field, session.state.min() + (int) Math.round(value * (session.state.max() - session.state.min())));
        }

        @Override protected void updateMessage() {
            setMessage(MinecraftCompat.literal(tr(FIELDS[field]) + " " +
                    (session.state == null ? "" : Integer.toString(session.configured(FIELDS[field])))));
        }

        //#if MC >= 260400
        //$$ @Override public void extractWidgetRenderState(GuiGraphicsExtractor graphics) {
        //$$     int mouseX=graphics.mouseX(),mouseY=graphics.mouseY();
        //#elseif MC >= 260100
        //$$ @Override public void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        //#else
        @Override public void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        //#endif
            int l = getX(), r = l + getWidth(), ty = getY();
            int knob = l + (int) Math.round(value * (getWidth() - 8));
            int color = field == 0 ? FakePlayerDistanceOverlay.loadingRgb() : FakePlayerDistanceOverlay.simulationRgb();
            ScreenRenderCompat.fill(graphics, l + 1, ty + 8, r - 1, ty + 12, 0xFF5C6268);
            ScreenRenderCompat.fill(graphics, l + 1, ty + 8, knob + 4, ty + 12, color);
            ScreenRenderCompat.fill(graphics, knob, ty + 3, knob + 8, ty + 17, color);
        }
    }

    @Override public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        if (choosing && vertical != 0 && x >= left() && x < left() + panelWidth()) {
            scroll += vertical > 0 ? -1 : 1;
            syncButtons();
            return true;
        }
        if (session.ready() && !choosing && vertical != 0) for (int i = 0; i < 2; i++) {
            if (overTrack(i, x, y)) { step(i, vertical > 0 ? 1 : -1); return true; }
        }
        return super.mouseScrolled(x, y, horizontal, vertical);
    }
    @Override public void onClose() { MinecraftCompat.setScreen(minecraft, null); }
    @Override public void removed() { FakePlayerDistanceClient.close(session); super.removed(); }

    //#if MC >= 260400
    //$$ @Override public void extractBackground(GuiGraphicsExtractor graphics) {
    //$$     if (minecraft.level != null) extractBlurredBackground(graphics);
    //$$ }
    //$$ @Override public void extractRenderState(GuiGraphicsExtractor graphics) {
    //$$     draw(graphics); syncButtons(); super.extractRenderState(graphics);
    //$$     drawReset(graphics, graphics.mouseX(), graphics.mouseY());
    //$$ }
    //#elseif MC >= 260100
    //$$ @Override public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
    //$$     if (minecraft.level != null) extractBlurredBackground(graphics);
    //$$ }
    //$$ @Override public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
    //$$     draw(graphics); syncButtons(); super.extractRenderState(graphics, mouseX, mouseY, partialTick);
    //$$     drawReset(graphics, mouseX, mouseY);
    //$$ }
    //#else
    @Override public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {}
    @Override public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        if (minecraft.level != null) renderBlurredBackground(graphics);
        draw(graphics); syncButtons(); super.render(graphics, mouseX, mouseY, partialTick);
        drawReset(graphics, mouseX, mouseY);
    }
    //#endif

    private void drawReset(
            //#if MC >= 260100
            //$$ GuiGraphicsExtractor graphics,
            //#else
            GuiGraphics graphics,
            //#endif
            int mouseX, int mouseY) {
        int x = left(), y = top() + 230;
        GuiIconRenderer.draw(graphics, GuiIconRenderer.RESET, x + 2, y + 2, 16, 16,
                reset != null && reset.active ? 0xFFFFFFFF : 0xFF999999);
        if (mouseX >= x && mouseX < x + 20 && mouseY >= y && mouseY < y + 20)
            ScreenRenderCompat.text(graphics, font, tr("reset"), x + 26, y + 6, 0xFFDDDDDD, true);
    }

    private void draw(
            //#if MC >= 260100
            //$$ GuiGraphicsExtractor graphics
            //#else
            GuiGraphics graphics
            //#endif
    ) {
        int x = left(), y = top(), w = panelWidth();
        SharedScreenBackground.draw(graphics, width, height, y - 4, y + 254, 0x60000000);
        String title = tr("title");
        ScreenRenderCompat.text(graphics, font, title, (width - font.width(title)) / 2, y + 3, 0xFFFFFFFF, true);
        SharedScreenBackground.rule(graphics, x, y + 19, w);
        SharedScreenBackground.rule(graphics, x, y + 224, w);
        if (choosing) {
            int count = filtered().size();
            String status = session.directoryTotal > session.directory.size()
                    ? MinecraftCompat.translatable(KEY + "directoryLimited", session.directory.size(), session.directoryTotal).getString()
                    : MinecraftCompat.translatable(KEY + "directoryCount", count).getString();
            ScreenRenderCompat.text(graphics, font, fit(status, w), x + 24, y + 193, 0xFFBBBBBB, true);
            return;
        }
        var target = session.target;
        var entity = target.tracked(minecraft);
        var pos = entity == null ? null : entity.blockPosition();
        String coords = target.dimension() + " · " + (pos == null ? target.x() : pos.getX()) + " / "
                + (pos == null ? target.y() : pos.getY()) + " / " + (pos == null ? target.z() : pos.getZ());
        ScreenRenderCompat.text(graphics, font, fit(coords, w), x, y + 53, 0xFFBBBBBB, true);
        if (!session.ready()) {
            String status = tr(session.switchTo != null ? "pending" : session.status.isEmpty() ? "waiting" : session.status);
            ScreenRenderCompat.text(graphics, font, status, (width - font.width(status)) / 2, y + 82, 0xFFFFD080, true);
            return;
        }
        SharedScreenBackground.rule(graphics, x, y + 69, w);
        for (int i = 0; i < 2; i++) {
            String field = FIELDS[i];
            int configured = session.configured(field), effective = session.projected(field);
            int cap = i == 0 ? session.state.loadingServer() : session.state.simulationServer();
            String value = configured == FakePlayerDistanceClient.INHERIT ? tr("inherit") : Integer.toString(configured);
            int side = FakePlayerDistanceRange.widthInChunks(effective);
            String label = tr(field) + "  " + MinecraftCompat.translatable(KEY + "values", value, effective, cap).getString()
                    + " (" + side + "×" + side + ")";
            ScreenRenderCompat.text(graphics, font, label, x, row(i),
                    i == 0 ? FakePlayerDistanceOverlay.loadingRgb() : FakePlayerDistanceOverlay.simulationRgb(), true);

        }
        String reference = tr("rangeReference");
        ScreenRenderCompat.text(graphics, font, fit(reference, w), x, y + 175, 0xFFBBBBBB, true);
        String hint = tr(session.hasPendingEdits() ? "pending" : "saved");
        ScreenRenderCompat.text(graphics, font, hint, (width - font.width(hint)) / 2, y + 187, 0xFFBBBBBB, true);
    }
    private static String tr(String key) { return MinecraftCompat.translatable(KEY + key).getString(); }
}
//#endif
