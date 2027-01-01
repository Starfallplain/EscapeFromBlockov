package cn.starfallplain.escapefromblockov.client.debug;

import cn.starfallplain.escapefromblockov.raid.RaidNetwork;
import cn.starfallplain.escapefromblockov.ui.ClientUiContext;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

/** A snapshot lives only as long as the current screen. No global cache across servers. */
public final class RaidAdminScreen extends Screen {
    private static final int ROW_HEIGHT = 32;
    private final Screen parent;
    private RaidNetwork.Page page;
    private int left, top, panelWidth, rows, refreshIn;
    private Button previous, next, start;

    RaidAdminScreen(Screen parent) {
        super(Component.literal("对局管理"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        rows = Math.clamp((height - 104) / ROW_HEIGHT, 1, RaidNetwork.MAX_ROWS);
        panelWidth = Math.min(540, width - 24);
        left = (width - panelWidth) / 2;
        top = (height - 80 - rows * ROW_HEIGHT) / 2;
        int y = top + 50 + rows * ROW_HEIGHT;
        int w = (panelWidth - 28) / 4;
        previous = button("上一页", left + 8, y, w, () -> query(page.index() - 1));
        next = button("下一页", left + 12 + w, y, w, () -> query(page.index() + 1));
        start = button("新开演示", left + 16 + w * 2, y, w, this::toggleDemo);
        button("返回", left + 20 + w * 3, y, w, this::onClose);
        previous.active = next.active = start.active = false;
        page = null;
        query(0);
    }

    private Button button(String label, int x, int y, int w, Runnable action) {
        return addRenderableWidget(Button.builder(Component.literal(label), ignored -> action.run())
                .bounds(x, y, w, 20).build());
    }

    private void toggleDemo() {
        if (!ClientUiContext.isGameplaySession(minecraft)) return;
        minecraft.setScreen(null);
        minecraft.player.connection.sendCommand(page.inRaid() ? "efbraid leave" : "efbraid start");
    }

    private void query(int index) {
        if (!ClientUiContext.isGameplaySession(minecraft)) return;
        previous.active = next.active = false;
        refreshIn = 40;
        PacketDistributor.sendToServer(new RaidNetwork.Query(index, rows));
    }

    public static void receive(RaidNetwork.Page page) {
        if (Minecraft.getInstance().screen instanceof RaidAdminScreen screen) {
            screen.page = page;
            screen.previous.active = page.index() > 0;
            screen.next.active = page.index() + 1 < page.pages();
            screen.start.active = page.allowed();
            screen.start.setMessage(Component.literal(page.inRaid() ? "退出演示" : "新开演示"));
        }
    }

    @Override
    public void tick() {
        if (--refreshIn <= 0 && (page == null || page.allowed())) query(page == null ? 0 : page.index());
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(g, mouseX, mouseY, partialTick);
        int right = left + panelWidth;
        int bottom = top + 80 + rows * ROW_HEIGHT;
        g.fill(left, top, right, bottom, 0xF2181C24);
        g.fill(left, top, right, top + 25, 0xFF263041);
        g.fill(left, top, left + 3, top + 25, 0xFF67DDD2);
        g.drawString(font, title, left + 10, top + 8, 0xFFFFFFFF, false);
        if (page == null || !page.allowed()) {
            String message = page == null ? "正在读取对局…" : "仅单机房主或 OP 可查看对局";
            g.drawCenteredString(font, message, width / 2, height / 2, 0xFFFFD37A);
            return;
        }
        String counts = "进行中 " + page.total() + "    " + (page.index() + 1) + " / " + page.pages();
        g.drawString(font, counts, right - font.width(counts) - 10, top + 8, 0xFF95E4D9, false);
        g.drawString(font, "每 2 秒刷新  ·  悬停查看完整维度 ID", left + 10, top + 31, 0xFFA5B3C5, false);
        if (page.total() == 0) {
            g.drawCenteredString(font, "暂无进行中的对局", width / 2, height / 2, 0xFFC3CEDB);
        }
        for (int i = 0; i < Math.min(rows, page.raids().size()); i++) {
            var raid = page.raids().get(i);
            int y = top + 44 + i * ROW_HEIGHT;
            boolean hover = mouseX >= left + 8 && mouseX < right - 8 && mouseY >= y && mouseY < y + 30;
            g.fill(left + 8, y, right - 8, y + 30, hover ? 0xFF334358 : 0xFF232D3B);
            g.fill(left + 8, y, left + 10, y + 30, raid.extracting() > 0 ? 0xFF7FE6A1 : 0xFF6986A1);
            int seconds = raid.secondsLeft();
            String timer = String.format(Locale.ROOT, "%02d:%02d", seconds / 60, seconds % 60);
            String stats = "货场 #" + raid.id() + "    " + raid.players() + " 人    " + raid.extracting() + " 人撤离中";
            g.drawString(font, stats, left + 15, y + 5, 0xFFE5EDF7, false);
            g.drawString(font, timer, right - 15 - font.width(timer), y + 5,
                    seconds < 60 ? 0xFFFFC16B : 0xFF97EAD9, false);
            String key = raid.dimension().toString();
            g.drawString(font, font.plainSubstrByWidth(key, panelWidth - 30), left + 15, y + 17, 0xFFA5B3C5, false);
            if (hover) g.renderTooltip(font, Component.literal(key), mouseX, mouseY);
        }
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
