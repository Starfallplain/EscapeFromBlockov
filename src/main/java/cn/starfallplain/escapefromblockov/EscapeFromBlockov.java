package cn.starfallplain.escapefromblockov;

import cn.starfallplain.escapefromblockov.ModLootInterfaces.SearchStatusQuery;
import cn.starfallplain.escapefromblockov.ModMusic.ModSounds;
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
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;
import cn.starfallplain.escapefromblockov.ModPayload.ClientSearchState;
import cn.starfallplain.escapefromblockov.ModPayload.SearchStatusPayload;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

@Mod(EscapeFromBlockov.MODID)
public class EscapeFromBlockov {
    public static final String MODID = "escapefromblockov";
    public static final Logger LOGGER = LogUtils.getLogger();

    public static final LootSearchHandler SEARCH_HANDLER = new LootSearchHandler();
    public static final SearchStatusQuery SEARCH_QUERY = SEARCH_HANDLER;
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
    //注册搜索时间机制LootSearchHandler
        NeoForge.EVENT_BUS.register(SEARCH_HANDLER);

        //搜索战利品test
        ModBlockEntities.register(modEventBus);

        modEventBus.addListener(this::registerPayloads);

        // 保留原本的配置文件注册，免得 Config 类报错
        modContainer.registerConfig(ModConfig.Type.COMMON, Config.SPEC);
        //注册音乐事件
        ModSounds.register(modEventBus);



    }
    private void registerPayloads(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(
                SearchStatusPayload.TYPE,
                SearchStatusPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> {
                    cn.starfallplain.escapefromblockov.EscapeFromBlockov.LOGGER.info(
                        "[Payload] received searching={} ticksLeft={} pos={}",
                        payload.searching(), payload.ticksLeft(), payload.pos());
                    if (payload.searching()) {
                        if (!ClientSearchState.searching) {
                            ClientSearchState.start(payload.totalTicks(), payload.pos());
                        }
                        ClientSearchState.update(payload.ticksLeft());
                    } else {
                        ClientSearchState.stop();
                    }
                })
        );
    }
}

