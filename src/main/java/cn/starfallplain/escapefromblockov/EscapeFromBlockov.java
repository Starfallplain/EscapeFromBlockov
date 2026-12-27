package cn.starfallplain.escapefromblockov;

import cn.starfallplain.escapefromblockov.health.HealthAttachments;
import cn.starfallplain.escapefromblockov.economy.EconomyAttachments;
import cn.starfallplain.escapefromblockov.warehouse.StashAttachments;
import cn.starfallplain.escapefromblockov.hideout.HideoutRegistrar;
import cn.starfallplain.escapefromblockov.economy.trader.TraderRegistrar;
import cn.starfallplain.escapefromblockov.item.api.ItemUseApi;
import cn.starfallplain.escapefromblockov.item.inventory.TacticalInventoryAttachments;
import cn.starfallplain.escapefromblockov.item.inventory.TacticalInventoryMenus;
import cn.starfallplain.escapefromblockov.stamina.StaminaAttachments;
import cn.starfallplain.escapefromblockov.survival.SurvivalAttachments;
import com.mojang.logging.LogUtils;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import org.slf4j.Logger;

@Mod(EscapeFromBlockov.MODID)
public class EscapeFromBlockov {
    public static final String MODID = "escapefromblockov";
    public static final Logger LOGGER = LogUtils.getLogger();

    public EscapeFromBlockov(IEventBus modEventBus, ModContainer modContainer) {
        // 健康系统：注册玩家健康数据附件（持久化 + 自动同步）
        HealthAttachments.register(modEventBus);
        StaminaAttachments.register(modEventBus);
        SurvivalAttachments.register(modEventBus);
        EconomyAttachments.register(modEventBus);
        StashAttachments.register(modEventBus);
        HideoutRegistrar.register(modEventBus);
        TraderRegistrar.register(modEventBus);
        ItemUseApi.register(modEventBus);
        TacticalInventoryAttachments.register(modEventBus);
        TacticalInventoryMenus.register(modEventBus);

        // 注册你自己的物品
        ModItems.register(modEventBus);
        ModBlocks.register(modEventBus);
        ModBlockEntities.register(modEventBus);

        // 战利品箱搜索计时器
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.register(new LootSearchHandler());

        // 保留原本的配置文件注册，免得 Config 类报错
        modContainer.registerConfig(ModConfig.Type.COMMON, Config.SPEC);
    }
}
