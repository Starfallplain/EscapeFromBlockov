package cn.starfallplain.escapefromblockov.raid;

import cn.starfallplain.escapefromblockov.EscapeFromBlockov;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** Saved with the player so logging out of a disposable dimension cannot strand them. */
final class RaidReturn {
    private static final String KEY = EscapeFromBlockov.MODID + ":raid_return";

    private RaidReturn() {}

    static boolean pending(ServerPlayer player) {
        return player.getPersistentData().contains(KEY, Tag.TAG_COMPOUND);
    }

    static void remember(ServerPlayer player) {
        var tag = new CompoundTag();
        tag.putString("level", player.level().dimension().location().toString());
        tag.putDouble("x", player.getX());
        tag.putDouble("y", player.getY());
        tag.putDouble("z", player.getZ());
        tag.putFloat("yaw", player.getYRot());
        tag.putFloat("pitch", player.getXRot());
        player.getPersistentData().put(KEY, tag);
    }

    static void forget(ServerPlayer player) {
        player.getPersistentData().remove(KEY);
    }

    static boolean restore(ServerPlayer player) {
        CompoundTag tag = player.getPersistentData().getCompound(KEY);
        ResourceLocation id = ResourceLocation.tryParse(tag.getString("level"));
        ServerLevel target = id == null ? null : player.server.getLevel(ResourceKey.create(Registries.DIMENSION, id));
        Vec3 pos = new Vec3(tag.getDouble("x"), tag.getDouble("y"), tag.getDouble("z"));
        if (target == null) {
            target = player.server.overworld();
            pos = Vec3.atBottomCenterOf(target.getSharedSpawnPos()).add(0, 1, 0);
        }
        player.teleportTo(target, pos.x, pos.y, pos.z, tag.getFloat("yaw"), tag.getFloat("pitch"));
        if (player.serverLevel() != target) return false; // Another mod vetoed travel.
        player.fallDistance = 0;
        forget(player);
        return true;
    }
}
