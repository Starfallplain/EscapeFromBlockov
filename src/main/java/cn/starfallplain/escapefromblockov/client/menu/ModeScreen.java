package cn.starfallplain.escapefromblockov.client.menu;

import cn.starfallplain.escapefromblockov.EscapeFromBlockov;
import cn.starfallplain.escapefromblockov.ui.ClientUiContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.multiplayer.SafetyScreen;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.client.event.ScreenEvent;

@EventBusSubscriber(modid = EscapeFromBlockov.MODID, value = Dist.CLIENT)
public final class ModeScreen extends Screen {
    private final TitleScreen vanilla;
    private int left, top;

    private ModeScreen(TitleScreen vanilla) {
        super(Component.literal("Escape From Blockov"));
        this.vanilla = vanilla;
    }

    @SubscribeEvent
    public static void opening(ScreenEvent.Opening event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.getNewScreen() instanceof TitleScreen title && title.getClass() == TitleScreen.class
                && !(event.getCurrentScreen() instanceof ModeScreen) && !mc.isDemo()
                && ClientUiContext.isMainMenu(mc)) {
            event.setNewScreen(new ModeScreen(title));
        }
    }

    @SubscribeEvent
    public static void vanillaShortcut(ScreenEvent.Init.Post event) {
        if (event.getScreen() instanceof TitleScreen title && !Minecraft.getInstance().isDemo()
                && ClientUiContext.isMainMenu(Minecraft.getInstance())) {
            event.addListener(Button.builder(Component.literal("Blockov"),
                    b -> Minecraft.getInstance().setScreen(new ModeScreen(title))).bounds(6, 6, 62, 20).build());
        }
    }

    @Override
    protected void init() {
        left = Math.max(16, width / 9);
        top = (height - (FMLEnvironment.production ? 172 : 210)) / 2;
        boolean online = minecraft.allowsMultiplayer();
        addMode(0, "PvE   /   本地行动", "独立存档  ·  关闭玩家伤害",
                0xFF8EDCC4, b -> LocalCampaign.PVE.open(minecraft, this));
        addMode(1, "PvP   /   多人对战", online ? "选择服务器  ·  进度保存在服务端" : "当前账号不可联机",
                0xFFFFBB74, b -> minecraft.setScreen(minecraft.options.skipMultiplayerWarning
                        ? new JoinMultiplayerScreen(this) : new SafetyScreen(this))).active = online;
        if (!FMLEnvironment.production) {
            addMode(2, "PvP   /   调试服", "仅本机  ·  退出关服，保留独立存档",
                    0xFFA8BDD9, b -> LocalCampaign.DEBUG.open(minecraft, this)).active = online;
        }
        int bottom = top + (FMLEnvironment.production ? 152 : 190);
        addRenderableWidget(Button.builder(Component.literal("Minecraft 菜单"), b -> onClose())
                .bounds(left, bottom, 122, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("menu.quit"), b -> minecraft.stop())
                .bounds(left + 126, bottom, 60, 20).build());
    }

    private Button addMode(int row, String label, String detail, int accent, Button.OnPress press) {
        return addRenderableWidget(new Button(left, top + 68 + row * 38, 186, 34, Component.literal(label),
                press, text -> text.get()) {
            @Override
            protected void renderWidget(GuiGraphics g, int mx, int my, float partial) {
                int x = getX(), y = getY();
                boolean focus = active && isHoveredOrFocused();
                g.fill(x, y, x + getWidth(), y + getHeight(), focus ? 0xFF304047 : 0xEF101D24);
                g.fill(x, y, x + 3, y + getHeight(), active ? accent : 0xFF53616A);
                g.drawString(font, label, x + 11, y + 6, active ? accent : 0xFF84929C, false);
                g.drawString(font, detail, x + 11, y + 20, 0xFFCED5D6, false);
                if (focus) g.drawString(font, ">", x + 172, y + 6, accent, false);
            }
        });
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float partial) {
        g.fillGradient(0, 0, width, height, 0xFF152735, 0xFFBD7354);
        int horizon = height * 2 / 3;
        int sunX = width * 4 / 5, sunY = height * 2 / 5;
        int radius = Math.min(width / 10, height / 7);
        for (int dy = -radius; dy <= radius; dy += 2) {
            int dx = (int) Math.sqrt(radius * radius - dy * dy);
            g.fill(sunX - dx, sunY + dy, sunX + dx, sunY + dy + 2, 0xFFFFC481);
        }
        for (int x = 0; x < width; x += 19) {
            int roof = horizon - 5 - Math.floorMod(x * 13, 26);
            g.fill(x, roof, x + 19, horizon, 0xFF3C3840);
            if (x % 3 == 0) g.fill(x + 3, roof + 4, x + 9, roof + 6, 0xFFDB9559);
        }
        int steel = 0xFF17222B;
        int tower = width * 7 / 10, arm = horizon - height / 3;
        g.fill(tower, arm, tower + 8, horizon, steel);
        g.fill(tower - 24, arm, tower + width / 4, arm + 6, steel);
        g.fill(tower - 16, arm - 8, tower + 10, arm, steel);
        g.fill(tower + 2, arm - 25, tower + 5, arm, steel);
        for (int i = 0; i < 18; i++) {
            g.fill(tower + 4 + i * 4, arm - 21 + i, tower + 9 + i * 4, arm - 19 + i, steel);
        }
        int hook = tower + width / 5;
        g.fill(hook, arm, hook + 1, arm + 40, steel);
        g.fill(hook - 5, arm + 39, hook + 6, arm + 45, steel);
        g.fillGradient(0, horizon, width, height, steel, 0xFF090F15);
        g.fillGradient(0, 0, left + 206, height, 0xB00B161F, 0x300B161F);
        g.drawString(font, "E S C A P E    F R O M", left, top + 3, 0xFFA5DFD3, false);
        g.pose().pushPose();
        g.pose().translate(left - 1, top + 17, 0);
        g.pose().scale(3.5F, 3.5F, 1);
        g.drawString(font, "BLOCKOV", 0, 0, 0xFFF0EBD9, false);
        g.pose().popPose();
        g.drawString(font, "选择行动模式", left, top + 52, 0xFFE5E9E8, false);
    }

    @Override
    public void onClose() {
        minecraft.setScreen(vanilla);
    }
}
