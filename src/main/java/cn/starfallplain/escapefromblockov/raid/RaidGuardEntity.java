package cn.starfallplain.escapefromblockov.raid;

import cn.starfallplain.escapefromblockov.ModEntities;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Small server-authoritative patrol guard. It hears gunshots/footsteps, takes cover, investigates
 * or chases a same-raid player, and disengages when the target is lost.
 */
public final class RaidGuardEntity extends Zombie {
    public enum State { PATROL, COVER, INVESTIGATE, CHASE, RETURN }

    private static final int GUNSHOT_HEARING_RADIUS = 32;
    private static final int FOOTSTEP_HEARING_RADIUS = 8;

    private UUID raidId;
    private BlockPos home = BlockPos.ZERO;
    private BlockPos patrolA = BlockPos.ZERO;
    private BlockPos patrolB = BlockPos.ZERO;
    private int patrolIndex;
    private State state = State.PATROL;
    private int stateTicks;
    private int lostTicks;
    private int attackCooldown;
    private BlockPos investigatePos;
    private BlockPos coverPos;
    private ListTag guardLoot = new ListTag();

    public RaidGuardEntity(EntityType<? extends Zombie> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        setCanPickUpLoot(false);
    }

    @Override
    protected void registerGoals() {
        // The guard uses its deterministic, testable state machine in tickBrain().
    }

    @Override
    protected boolean isSunSensitive() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    public void configureRaid(UUID raidId, BlockPos home, BlockPos patrolA, BlockPos patrolB,
                             List<ItemStack> loot) {
        this.raidId = raidId;
        this.home = home == null ? blockPosition() : home.immutable();
        this.patrolA = patrolA == null ? this.home : patrolA.immutable();
        this.patrolB = patrolB == null ? this.home : patrolB.immutable();
        this.patrolIndex = 0;
        this.state = State.PATROL;
        this.stateTicks = 0;
        this.guardLoot = new ListTag();
        if (loot != null) {
            for (ItemStack stack : loot) {
                if (stack != null && !stack.isEmpty()) {
                    guardLoot.add(stack.copy().save(level().registryAccess()));
                }
            }
        }
    }

    public UUID raidId() {
        return raidId;
    }

    public State guardState() {
        return state;
    }

    public boolean isAlerted() {
        return state != State.PATROL;
    }

    public int stateTicksForTest() {
        return stateTicks;
    }

    public BlockPos coverPos() {
        return coverPos;
    }

    public List<ItemStack> guardLoot() {
        List<ItemStack> result = new ArrayList<>();
        for (int i = 0; i < guardLoot.size(); i++) {
            ItemStack stack = ItemStack.parseOptional(level().registryAccess(), guardLoot.getCompound(i));
            if (!stack.isEmpty()) result.add(stack);
        }
        return result;
    }

    public boolean hearNoise(BlockPos source, int radius) {
        if (source == null || level().isClientSide || !isAlive()) return false;
        if (blockPosition().distSqr(source) > (double) radius * radius) return false;
        investigatePos = source.immutable();
        coverPos = findCover(source);
        state = State.COVER;
        stateTicks = 0;
        lostTicks = 0;
        getNavigation().moveTo(coverPos.getX() + 0.5, coverPos.getY(), coverPos.getZ() + 0.5, 1.25);
        return true;
    }

    public static int notifyGunshot(ServerPlayer shooter) {
        if (shooter == null || shooter.level().isClientSide) return 0;
        ServerLevel level = shooter.serverLevel();
        UUID shooterRaid = RaidLedger.activeRaid(shooter);
        int alerted = 0;
        for (RaidGuardEntity guard : level.getEntitiesOfClass(RaidGuardEntity.class,
                shooter.getBoundingBox().inflate(GUNSHOT_HEARING_RADIUS))) {
            if (!guard.isAlive()) continue;
            if (guard.raidId != null && shooterRaid != null && !guard.raidId.equals(shooterRaid)) continue;
            if (guard.hearNoise(shooter.blockPosition(), GUNSHOT_HEARING_RADIUS)) alerted++;
        }
        return alerted;
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide && isAlive()) tickBrain();
    }

    private void tickBrain() {
        stateTicks++;
        if (attackCooldown > 0) attackCooldown--;
        if (stateTicks % 5 == 0) detectFootsteps();
        ServerPlayer target = nearestTarget(16.0D);
        switch (state) {
            case PATROL -> {
                if (getNavigation().isDone()) {
                    BlockPos point = patrolIndex++ % 2 == 0 ? patrolA : patrolB;
                    getNavigation().moveTo(point.getX() + 0.5, point.getY(), point.getZ() + 0.5, 1.0);
                }
            }
            case COVER -> {
                if (stateTicks >= 28 || (stateTicks >= 10 && getNavigation().isDone())) {
                    state = State.INVESTIGATE;
                    stateTicks = 0;
                    if (investigatePos != null) {
                        getNavigation().moveTo(investigatePos.getX() + 0.5, investigatePos.getY(),
                                investigatePos.getZ() + 0.5, 1.15);
                    }
                }
            }
            case INVESTIGATE -> {
                if (target != null && hasLineOfSight(target)) {
                    state = State.CHASE;
                    stateTicks = 0;
                    lostTicks = 0;
                } else {
                    if (investigatePos != null && stateTicks % 15 == 1) {
                        getNavigation().moveTo(investigatePos.getX() + 0.5, investigatePos.getY(),
                                investigatePos.getZ() + 0.5, 1.15);
                    }
                    if (stateTicks > 90) enterReturn();
                }
            }
            case CHASE -> {
                if (target != null && hasLineOfSight(target) && distanceTo(target) <= 28.0D) {
                    lostTicks = 0;
                    if (stateTicks % 8 == 0) getNavigation().moveTo(target, 1.25);
                    if (distanceTo(target) <= 2.3D && attackCooldown == 0) {
                        target.hurt(damageSources().mobAttack(this), 5.0F);
                        attackCooldown = 20;
                    }
                } else {
                    lostTicks++;
                    if (lostTicks > 55 || target != null && distanceTo(target) > 30.0D) enterReturn();
                }
            }
            case RETURN -> {
                if (stateTicks % 20 == 1) {
                    getNavigation().moveTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5, 1.05);
                }
                if ((stateTicks > 8 && getNavigation().isDone()) || stateTicks > 130) {
                    state = State.PATROL;
                    stateTicks = 0;
                    investigatePos = null;
                    coverPos = null;
                }
            }
        }
    }

    private void enterReturn() {
        state = State.RETURN;
        stateTicks = 0;
        if (level() instanceof ServerLevel) {
            getNavigation().moveTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5, 1.05);
        }
    }

    private void detectFootsteps() {
        if (!(level() instanceof ServerLevel serverLevel)) return;
        for (ServerPlayer player : serverLevel.getEntitiesOfClass(ServerPlayer.class,
                getBoundingBox().inflate(FOOTSTEP_HEARING_RADIUS))) {
            if (!player.isSprinting() || player.isShiftKeyDown() || !isSameRaid(player)) continue;
            hearNoise(player.blockPosition(), FOOTSTEP_HEARING_RADIUS);
            return;
        }
    }

    private ServerPlayer nearestTarget(double radius) {
        if (!(level() instanceof ServerLevel serverLevel)) return null;
        ServerPlayer best = null;
        double bestDistance = radius;
        for (ServerPlayer player : serverLevel.getEntitiesOfClass(ServerPlayer.class,
                getBoundingBox().inflate(radius))) {
            if (!player.isAlive() || !isSameRaid(player)) continue;
            double distance = distanceToSqr(player);
            if (distance < bestDistance * bestDistance) {
                bestDistance = Math.sqrt(distance);
                best = player;
            }
        }
        return best;
    }

    private boolean isSameRaid(ServerPlayer player) {
        return raidId == null || raidId.equals(RaidLedger.activeRaid(player));
    }

    private BlockPos findCover(BlockPos threat) {
        Vec3 away = position().subtract(Vec3.atCenterOf(threat));
        if (away.horizontalDistanceSqr() < 1.0E-4D) away = new Vec3(1, 0, 0);
        away = away.normalize();
        for (int distance = 2; distance <= 4; distance++) {
            for (int dy = -1; dy <= 1; dy++) {
                BlockPos candidate = blockPosition().offset(
                        (int) Math.round(away.x * distance), dy, (int) Math.round(away.z * distance));
                if (!level().getBlockState(candidate).isAir()
                        || !level().getBlockState(candidate.above()).isAir()) continue;
                if (hasAdjacentSolid(candidate) || dy == 0) return candidate;
            }
        }
        return blockPosition();
    }

    private boolean hasAdjacentSolid(BlockPos pos) {
        return !level().getBlockState(pos.north()).isAir()
                || !level().getBlockState(pos.south()).isAir()
                || !level().getBlockState(pos.east()).isAir()
                || !level().getBlockState(pos.west()).isAir();
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (raidId != null) tag.putString("raidId", raidId.toString());
        tag.putLong("homePos", home.asLong());
        tag.putLong("patrolA", patrolA.asLong());
        tag.putLong("patrolB", patrolB.asLong());
        tag.putString("guardState", state.name());
        tag.putInt("stateTicks", stateTicks);
        tag.put("guardLoot", guardLoot.copy());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("raidId", Tag.TAG_STRING)) {
            try {
                raidId = UUID.fromString(tag.getString("raidId"));
            } catch (IllegalArgumentException ignored) {
                raidId = null;
            }
        }
        if (tag.contains("homePos")) home = BlockPos.of(tag.getLong("homePos"));
        if (tag.contains("patrolA")) patrolA = BlockPos.of(tag.getLong("patrolA"));
        if (tag.contains("patrolB")) patrolB = BlockPos.of(tag.getLong("patrolB"));
        try {
            state = State.valueOf(tag.getString("guardState"));
        } catch (IllegalArgumentException ignored) {
            state = State.PATROL;
        }
        stateTicks = tag.getInt("stateTicks");
        guardLoot = tag.getList("guardLoot", Tag.TAG_COMPOUND);
    }
}
