package cn.starfallplain.escapefromblockov;

import cn.starfallplain.escapefromblockov.ModLootInterfaces.SearchStatusQuery;
import cn.starfallplain.escapefromblockov.health.HealthAttachments;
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

        // 注册你自己的物品
        ModItems.register(modEventBus);
        ModBlocks.register(modEventBus);
        //注册搜索时间机制LootSearchHandler
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.register(new LootSearchHandler());
        //搜索战利品test
        ModBlockEntities.register(modEventBus);


        // 保留原本的配置文件注册，免得 Config 类报错
        modContainer.registerConfig(ModConfig.Type.COMMON, Config.SPEC);
    }
<<<<<<< Updated upstream
}
=======
    //接口实例
    public static final SearchStatusQuery SEARCH_QUERY = new LootSearchHandler();
}
>>>>>>> Stashed changes
