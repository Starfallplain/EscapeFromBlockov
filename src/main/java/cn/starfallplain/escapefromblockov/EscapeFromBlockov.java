package cn.starfallplain.escapefromblockov;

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
        // 注册你自己的物品
        ModItems.register(modEventBus);
        ModBlocks.register(modEventBus);

        // 保留原本的配置文件注册，免得 Config 类报错
        modContainer.registerConfig(ModConfig.Type.COMMON, Config.SPEC);
    }
}