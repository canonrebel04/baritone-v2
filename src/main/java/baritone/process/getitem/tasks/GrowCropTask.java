package baritone.process.getitem.tasks;

import baritone.Baritone;
import baritone.api.pathing.goals.GoalXZ;
import baritone.api.process.PathingCommand;
import baritone.api.process.PathingCommandType;
import baritone.process.getitem.knowledge.ExplorationPlanner;
import baritone.process.getitem.GameData;
import baritone.process.getitem.plan.PlanStep;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;

import baritone.api.utils.RotationUtils;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

public final class GrowCropTask extends GatherTask {
    private final List<BlockPos> plots = new ArrayList<>();
    private final CropBlock crop;
    private final String seed;
    private int planted;
    private int lastProgress;
    private boolean harvesting;
    private final BlockPos origin;
    private BlockPos lastScan;
    private GoalXZ waypoint;
    private int waypointIndex;
    private int waypointTicks;

    public GrowCropTask(Baritone baritone, GameData data, PlanStep step) {
        super(baritone, data, step);
        crop = (CropBlock) (step.source.ref.equals("beetroot") ? Blocks.BEETROOTS : Blocks.WHEAT);
        origin = ctx.playerFeet();
        seed = step.source.inputs.keySet().iterator().next();
    }

    @Override
    protected PathingCommand onTick() {
        if (reached()) return finish();
        if (plots.isEmpty() && (lastScan == null || ticks % 40 == 0 && lastScan.distSqr(ctx.playerFeet()) >= 64)) {
            lastScan = ctx.playerFeet();
            for (BlockPos p : data.findBlocks(Set.of(Blocks.FARMLAND, Blocks.DIRT, Blocks.GRASS_BLOCK, Blocks.DIRT_PATH), 24)) {
                if (!ctx.world().getBlockState(p.above()).isAir()) continue;
                if (!HarvestTask.waterCanHydrate(q -> ctx.world().getFluidState(q).isSourceOfType(Fluids.WATER), p)) continue;
                plots.add(p);
                if (plots.size() == Math.min(step.count, 32)) break;
            }
            lastProgress = ticks;
        }
        if (plots.isEmpty()) {
            if (waypoint == null || waypoint.isInGoal(ctx.playerFeet()) || waypointTicks >= 1200) {
                if (!Baritone.settings().getItemExplore.value || waypointIndex >= Baritone.settings().getItemExploreMaxWaypoints.value)
                    return fail("no open irrigated soil found");
                int[] next = ExplorationPlanner.spiral(origin.getX(), origin.getZ(), 32, waypointIndex++);
                waypoint = new GoalXZ(next[0], next[1]);
                waypointTicks = 0;
            }
            waypointTicks++;
            return new PathingCommand(waypoint, PathingCommandType.SET_GOAL_AND_PATH);
        }
        if (planted < plots.size()) {
            BlockPos soil = plots.get(planted);
            if (ctx.world().getBlockState(soil.above()).is(crop)) {
                planted++;
                lastProgress = ticks;
                return pause();
            }
            if (ticks - lastProgress > 400) return fail("could not plant at " + soil.toShortString());
            String needed = ctx.world().getBlockState(soil).is(Blocks.FARMLAND) ? seed : step.source.tool;
            if (!hold(is(needed))) return pause();
            PathingCommand action = useBlock(soil);
            return action == null ? pause() : action;
        }
        for (BlockPos soil : plots) {
            var drop = nearestDrop(net.minecraft.world.phys.Vec3.atCenterOf(soil), 3);
            if (drop != null) return pickUp(drop);
        }
        BlockPos ready = null;
        boolean allReady = true;
        for (BlockPos soil : plots) {
            var state = ctx.world().getBlockState(soil.above());
            if (!state.is(crop)) continue;
            if (!crop.isMaxAge(state)) allReady = false;
            else if (ready == null) ready = soil.above();
        }
        if (ready == null && plots.stream().noneMatch(p -> ctx.world().getBlockState(p.above()).is(crop))) {
            if (ticks - lastProgress < 40) return pause();
            return have() > target - step.count ? finish() : fail("planted crops disappeared before pickup");
        }
        if (ready == null || !harvesting && Baritone.settings().getItemWaitAllCrops.value && !allReady) return pause();
        harvesting = true;
        var reach = RotationUtils.reachable(ctx, ready, ctx.playerController().getBlockReachDistance());
        if (reach.isEmpty()) return walkNear(ready, 2);
        if (baritone.getPathingBehavior().isPathing()) return pause();
        baritone.getLookBehavior().updateTarget(reach.get(), true);
        if (ctx.objectMouseOver() instanceof BlockHitResult hit && hit.getBlockPos().equals(ready)) {
            ctx.playerController().clickBlock(ready, hit.getDirection());
            lastProgress = ticks;
        }
        return pause();
    }

    @Override
    public String status() {
        if (plots.isEmpty()) return "searching for irrigated soil";
        return (planted < plots.size() ? "planting " : harvesting ? "harvesting " : "waiting for ") + step.source.ref;
    }
}
