/*
 * This file is part of Baritone.
 *
 * Baritone is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Lesser General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * Baritone is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with Baritone.  If not, see <https://www.gnu.org/licenses/>.
 */

package baritone.api;

import baritone.api.utils.Helper;
import baritone.api.utils.NotificationHelper;
import baritone.api.utils.SettingsUtil;
import baritone.api.utils.TypeUtils;
import baritone.api.utils.gui.BaritoneToast;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.chat.GuiMessageTag;
import net.minecraft.core.Vec3i;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.awt.*;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.lang.reflect.Field;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.util.List;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/**
 * Baritone's settings. Settings apply to all Baritone instances.
 *
 * @author leijurv
 */
public final class Settings {
    private static final Logger LOGGER = LoggerFactory.getLogger("Baritone");

    /**
     * Allow Baritone to break blocks
     */
    public final Setting<Boolean> allowBreak = new Setting<>(true);

    /**
     * Blocks that baritone will be allowed to break even with allowBreak set to false
     */
    public final Setting<List<Block>> allowBreakAnyway = new Setting<>(new ArrayList<>());

    /**
     * Allow Baritone to sprint
     */
    public final Setting<Boolean> allowSprint = new Setting<>(true);

    /**
     * Allow Baritone to place blocks
     */
    public final Setting<Boolean> allowPlace = new Setting<>(true);

    /**
     * Allow Baritone to place blocks in fluid source blocks
     */
    public final Setting<Boolean> allowPlaceInFluidsSource = new Setting<>(true);

    /**
     * Allow Baritone to place blocks in flowing fluid
     */
    public final Setting<Boolean> allowPlaceInFluidsFlow = new Setting<>(true);

    /**
     * Allow Baritone to move items in your inventory to your hotbar
     */
    public final Setting<Boolean> allowInventory = new Setting<>(false);

    /**
     * Wait this many ticks between InventoryBehavior moving inventory items
     */
    public final Setting<Integer> ticksBetweenInventoryMoves = new Setting<>(1);

    /**
     * Come to a halt before doing any inventory moves. Intended for anticheat such as 2b2t
     */
    public final Setting<Boolean> inventoryMoveOnlyIfStationary = new Setting<>(false);

    /**
     * Disable baritone's auto-tool at runtime, but still assume that another mod will provide auto tool functionality
     * <p>
     * Specifically, path calculation will still assume that an auto tool will run at execution time, even though
     * Baritone itself will not do that.
     */
    public final Setting<Boolean> assumeExternalAutoTool = new Setting<>(false);

    /**
     * Automatically select the best available tool
     */
    public final Setting<Boolean> autoTool = new Setting<>(true);

    /**
     * It doesn't actually take twenty ticks to place a block, this cost is so high
     * because we want to generally conserve blocks which might be limited.
     * <p>
     * Decrease to make Baritone more often consider paths that would require placing blocks
     */
    public final Setting<Double> blockPlacementPenalty = new Setting<>(20D);

    /**
     * This is just a tiebreaker to make it less likely to break blocks if it can avoid it.
     * For example, fire has a break cost of 0, this makes it nonzero, so all else being equal
     * it will take an otherwise equivalent route that doesn't require it to put out fire.
     */
    public final Setting<Double> blockBreakAdditionalPenalty = new Setting<>(2D);

    /**
     * Additional penalty for hitting the space bar (ascend, pillar, or parkour) because it uses hunger
     */
    public final Setting<Double> jumpPenalty = new Setting<>(2D);

    /**
     * Walking on water uses up hunger really quick, so penalize it
     */
    public final Setting<Double> walkOnWaterOnePenalty = new Setting<>(3D);

    /**
     * Don't allow breaking blocks next to liquids.
     * <p>
     * Enable if you have mods adding custom fluid physics.
     */
    public final Setting<Boolean> strictLiquidCheck = new Setting<>(false);

    /**
     * Allow Baritone to fall arbitrary distances and place a water bucket beneath it.
     * Reliability: questionable.
     */
    public final Setting<Boolean> allowWaterBucketFall = new Setting<>(true);

    /**
     * Allow Baritone to assume it can walk on still water just like any other block.
     * This functionality is assumed to be provided by a separate library that might have imported Baritone.
     * <p>
     * Note: This will prevent some usage of the frostwalker enchantment, like pillaring up from water.
     */
    public final Setting<Boolean> assumeWalkOnWater = new Setting<>(false);

    /**
     * If you have Fire Resistance and Jesus then I guess you could turn this on lol
     */
    public final Setting<Boolean> assumeWalkOnLava = new Setting<>(false);

    /**
     * Assume step functionality; don't jump on an Ascend.
     */
    public final Setting<Boolean> assumeStep = new Setting<>(false);

    /**
     * Respect the player's actual STEP_HEIGHT attribute (e.g. from armor modifiers or potion
     * effects) when executing 1-block step-ups. If the attribute value is >= 1.0, a 1-block
     * step-up is executed as a plain walk (auto-step, no jump input) and ascend costs are not
     * penalized as a jump.
     * <p>
     * Disable to always jump on step-ups regardless of the attribute.
     */
    public final Setting<Boolean> honorStepHeight = new Setting<>(true);

    /**
     * Assume safe walk functionality; don't sneak on a backplace traverse.
     * <p>
     * Warning: if you do something janky like sneak-backplace from an ender chest, if this is true
     * it won't sneak right click, it'll just right click, which means it'll open the chest instead of placing
     * against it. That's why this defaults to off.
     */
    public final Setting<Boolean> assumeSafeWalk = new Setting<>(false);

    /**
     * If true, parkour is allowed to make jumps when standing on blocks at the maximum height, so player feet is y=256
     * <p>
     * Defaults to false because this fails on constantiam. Please let me know if this is ever disabled. Please.
     */
    public final Setting<Boolean> allowJumpAtBuildLimit = new Setting<>(false);

    /**
     * This should be monetized it's so good
     * <p>
     * Defaults to true, but only actually takes effect if allowParkour is also true
     */
    public final Setting<Boolean> allowParkourAscend = new Setting<>(true);

    /**
     * Allow descending diagonally
     * <p>
     * Safer than allowParkour yet still slightly unsafe, can make contact with unchecked adjacent blocks, so it's unsafe in the nether.
     * <p>
     * For a generic "take some risks" mode I'd turn on this one, parkour, and parkour place.
     */
    public final Setting<Boolean> allowDiagonalDescend = new Setting<>(false);

    /**
     * Allow diagonal ascending
     * <p>
     * Actually pretty safe, much safer than diagonal descend tbh
     */
    public final Setting<Boolean> allowDiagonalAscend = new Setting<>(false);

    /**
     * Allow mining the block directly beneath its feet
     * <p>
     * Turn this off to force it to make more staircases and less shafts
     */
    public final Setting<Boolean> allowDownward = new Setting<>(true);

    /**
     * Blocks that Baritone is allowed to place (as throwaway, for sneak bridging, pillaring, etc.)
     */
    public final Setting<List<Item>> acceptableThrowawayItems = new Setting<>(new ArrayList<>(Arrays.asList(
            Blocks.DIRT.asItem(),
            Blocks.COBBLESTONE.asItem(),
            Blocks.NETHERRACK.asItem(),
            Blocks.STONE.asItem()
    )));

    /**
     * Blocks that Baritone will attempt to avoid (Used in avoidance)
     */
    public final Setting<List<Block>> blocksToAvoid = new Setting<>(new ArrayList<>(List.of(
            Blocks.TRIPWIRE
    )));

    /**
     * Blocks that Baritone is not allowed to break
     */
    public final Setting<List<Block>> blocksToDisallowBreaking = new Setting<>(new ArrayList<>(
            // Leave Empty by Default
    ));

    /**
     * blocks that baritone shouldn't break, but can if it needs to.
     */
    public final Setting<List<Block>> blocksToAvoidBreaking = new Setting<>(new ArrayList<>(Arrays.asList( // TODO can this be a HashSet or ImmutableSet?
            Blocks.CRAFTING_TABLE,
            Blocks.FURNACE,
            Blocks.CHEST,
            Blocks.TRAPPED_CHEST
    )));

    /**
     * this multiplies the break speed, if set above 1 it's "encourage breaking" instead
     */
    public final Setting<Double> avoidBreakingMultiplier = new Setting<>(.1);

    /**
     * A list of blocks to be treated as if they're air.
     * <p>
     * If a schematic asks for air at a certain position, and that position currently contains a block on this list, it will be treated as correct.
     */
    public final Setting<List<Block>> buildIgnoreBlocks = new Setting<>(new ArrayList<>(Arrays.asList(

    )));

    /**
     * A list of blocks to be treated as correct.
     * <p>
     * If a schematic asks for any block on this list at a certain position, it will be treated as correct, regardless of what it currently is.
     */
    public final Setting<List<Block>> buildSkipBlocks = new Setting<>(new ArrayList<>(Arrays.asList(

    )));

    /**
     * A mapping of blocks to blocks treated as correct in their position
     * <p>
     * If a schematic asks for a block on this mapping, all blocks on the mapped list will be accepted at that location as well
     * <p>
     * Syntax same as <a href="https://baritone.leijurv.com/baritone/api/Settings.html#buildSubstitutes">buildSubstitutes</a>
     */
    public final Setting<Map<Block, List<Block>>> buildValidSubstitutes = new Setting<>(new HashMap<>());

    /**
     * A mapping of blocks to blocks to be built instead
     * <p>
     * If a schematic asks for a block on this mapping, Baritone will place the first placeable block in the mapped list
     * <p>
     * Usage Syntax:
     * <pre>
     *      sourceblockA->blockToSubstituteA1,blockToSubstituteA2,...blockToSubstituteAN,sourceBlockB->blockToSubstituteB1,blockToSubstituteB2,...blockToSubstituteBN,...sourceBlockX->blockToSubstituteX1,blockToSubstituteX2...blockToSubstituteXN
     * </pre>
     * Example:
     * <pre>
     *     stone->cobblestone,andesite,oak_planks->birch_planks,acacia_planks,glass
     * </pre>
     */
    public final Setting<Map<Block, List<Block>>> buildSubstitutes = new Setting<>(new HashMap<>());

    /**
     * A list of blocks to become air
     * <p>
     * If a schematic asks for a block on this list, only air will be accepted at that location (and nothing on buildIgnoreBlocks)
     */
    public final Setting<List<Block>> okIfAir = new Setting<>(new ArrayList<>(Arrays.asList(

    )));

    /**
     * If this is true, the builder will treat all non-air blocks as correct. It will only place new blocks.
     */
    public final Setting<Boolean> buildIgnoreExisting = new Setting<>(false);

    /**
     * If this is true, the builder will ignore directionality of certain blocks like glazed terracotta.
     */
    public final Setting<Boolean> buildIgnoreDirection = new Setting<>(false);

    /**
     * A list of names of block properties the builder will ignore.
     */
    public final Setting<List<String>> buildIgnoreProperties = new Setting<>(new ArrayList<>(Arrays.asList(
    )));

    /**
     * If this setting is true, Baritone will never break a block that is adjacent to an unsupported falling block.
     * <p>
     * I.E. it will never trigger cascading sand / gravel falls
     */
    public final Setting<Boolean> avoidUpdatingFallingBlocks = new Setting<>(true);

    /**
     * If this setting is true, MineProcess will consider ore blocks that are adjacent to liquids
     * (or have flowing liquid pointed at them) as minable. This relaxes the mining-selection
     * filter only — pathing-level break safety is untouched. Useful in cave veins where a
     * pocket of water or lava near the wall makes Baritone skip ore that is actually safe to
     * mine. Default false (upstream behavior: never break blocks adjacent to liquid).
     */
    public final Setting<Boolean> mineIgnoreAdjacentLiquids = new Setting<>(false);

    /**
     * Enables some more advanced vine features. They're honestly just gimmicks and won't ever be needed in real
     * pathing scenarios. And they can cause Baritone to get trapped indefinitely in a strange scenario.
     * <p>
     * Almost never turn this on lol
     */
    public final Setting<Boolean> allowVines = new Setting<>(false);

    /**
     * Slab behavior is complicated, disable this for higher path reliability. Leave enabled if you have bottom slabs
     * everywhere in your base.
     */
    public final Setting<Boolean> allowWalkOnBottomSlab = new Setting<>(true);

    /**
     * You know what it is
     * <p>
     * But it's very unreliable and falls off when cornering like all the time so.
     * <p>
     * It also overshoots the landing pretty much always (making contact with the next block over), so be careful
     */
    public final Setting<Boolean> allowParkour = new Setting<>(false);

    /**
     * Actually pretty reliable.
     * <p>
     * Doesn't make it any more dangerous compared to just normal allowParkour th
     */
    public final Setting<Boolean> allowParkourPlace = new Setting<>(false);

    /**
     * For example, if you have Mining Fatigue or Haste, adjust the costs of breaking blocks accordingly.
     */
    public final Setting<Boolean> considerPotionEffects = new Setting<>(true);

    /**
     * Sprint and jump a block early on ascends wherever possible
     */
    public final Setting<Boolean> sprintAscends = new Setting<>(true);

    /**
     * If we overshoot a traverse and end up one block beyond the destination, mark it as successful anyway.
     * <p>
     * This helps with speed exceeding 20m/s
     */
    public final Setting<Boolean> overshootTraverse = new Setting<>(true);

    /**
     * When breaking blocks for a movement, wait until all falling blocks have settled before continuing
     */
    public final Setting<Boolean> pauseMiningForFallingBlocks = new Setting<>(true);

    /**
     * How many ticks between right clicks are allowed. Default in game is 4
     */
    public final Setting<Integer> rightClickSpeed = new Setting<>(4);

    /**
     * How many degrees to randomize the yaw every tick. Set to 0 to disable
     */
    public final Setting<Double> randomLooking113 = new Setting<>(2d);

    /**
     * Block reach distance
     */
    public final Setting<Float> blockReachDistance = new Setting<>(4.5f);

    /**
     * How many ticks between breaking a block and starting to break the next block. Default in game is 6 ticks.
     * Values under 1 will be clamped. The delay only applies to non-instant (1-tick) breaks.
     */
    public final Setting<Integer> blockBreakSpeed = new Setting<>(6);

    /**
     * How many degrees to randomize the pitch and yaw every tick. Set to 0 to disable
     */
    public final Setting<Double> randomLooking = new Setting<>(0.01d);

    /**
     * This is the big A* setting.
     * As long as your cost heuristic is an *underestimate*, it's guaranteed to find you the best path.
     * 3.5 is always an underestimate, even if you are sprinting.
     * If you're walking only (with allowSprint off) 4.6 is safe.
     * Any value below 3.5 is never worth it. It's just more computation to find the same path, guaranteed.
     * (specifically, it needs to be strictly slightly less than ActionCosts.WALK_ONE_BLOCK_COST, which is about 3.56)
     * <p>
     * Setting it at 3.57 or above with sprinting, or to 4.64 or above without sprinting, will result in
     * faster computation, at the cost of a suboptimal path. Any value above the walk / sprint cost will result
     * in it going straight at its goal, and not investigating alternatives, because the combined cost / heuristic
     * metric gets better and better with each block, instead of slightly worse.
     * <p>
     * Finding the optimal path is worth it, so it's the default.
     */
    public final Setting<Double> costHeuristic = new Setting<>(3.563);

    // a bunch of obscure internal A* settings that you probably don't want to change
    /**
     * The maximum number of times it will fetch outside loaded or cached chunks before assuming that
     * pathing has reached the end of the known area, and should therefore stop.
     */
    public final Setting<Integer> pathingMaxChunkBorderFetch = new Setting<>(50);

    /**
     * Set to 1.0 to effectively disable this feature
     *
     * @see <a href="https://github.com/cabaletta/baritone/issues/18">Issue #18</a>
     */
    public final Setting<Double> backtrackCostFavoringCoefficient = new Setting<>(0.5);

    /**
     * Toggle the following 4 settings
     * <p>
     * They have a noticeable performance impact, so they default off
     * <p>
     * Specifically, building up the avoidance map on the main thread before pathing starts actually takes a noticeable
     * amount of time, especially when there are a lot of mobs around, and your game jitters for like 200ms while doing so
     */
    public final Setting<Boolean> avoidance = new Setting<>(false);

    /**
     * Set to 1.0 to effectively disable this feature
     * <p>
     * Set below 1.0 to go out of your way to walk near mob spawners
     */
    public final Setting<Double> mobSpawnerAvoidanceCoefficient = new Setting<>(2.0);

    /**
     * Distance to avoid mob spawners.
     */
    public final Setting<Integer> mobSpawnerAvoidanceRadius = new Setting<>(16);

    /**
     * Set to 1.0 to effectively disable this feature
     * <p>
     * Set below 1.0 to go out of your way to walk near mobs
     */
    public final Setting<Double> mobAvoidanceCoefficient = new Setting<>(1.5);

    /**
     * Distance to avoid mobs.
     */
    public final Setting<Integer> mobAvoidanceRadius = new Setting<>(8);

    /**
     * Distance to avoid End Crystals during walking pathing (requires {@link #avoidance}).
     */
    public final Setting<Integer> crystalAvoidanceRadius = new Setting<>(8);

    /**
     * Cost multiplier near End Crystals (1.0 disables).
     */
    public final Setting<Double> crystalAvoidanceCoefficient = new Setting<>(10.0);

    /**
     * Distance to avoid TNT, Withers, and Wither Skulls during walking pathing (requires {@link #avoidance}).
     */
    public final Setting<Integer> explosiveAvoidanceRadius = new Setting<>(10);

    /**
     * Cost multiplier near explosives (1.0 disables).
     */
    public final Setting<Double> explosiveAvoidanceCoefficient = new Setting<>(12.0);

    /**
     * Distance to avoid non-friend players during walking pathing (0 disables, requires {@link #avoidance}).
     */
    public final Setting<Integer> playerAvoidanceRadius = new Setting<>(0);

    /**
     * Cost multiplier near non-friend players (1.0 disables).
     */
    public final Setting<Double> playerAvoidanceCoefficient = new Setting<>(4.0);

    /**
     * Penalize walking path nodes that triggered server position setbacks (rubberbands).
     */
    public final Setting<Boolean> setbackAvoidance = new Setting<>(true);

    /**
     * How long (ms) a setback penalty persists before decaying completely.
     */
    public final Setting<Long> setbackAvoidanceDecayMs = new Setting<>(60_000L);

    /**
     * Base cost multiplier applied to nodes that triggered a server setback.
     */
    public final Setting<Double> setbackAvoidanceCoefficient = new Setting<>(5.0);

    /**
     * When running a goto towards a container block (chest, ender chest, furnace, etc),
     * right click and open it once you arrive.
     */
    public final Setting<Boolean> rightClickContainerOnArrival = new Setting<>(true);

    /**
     * When running a goto towards a nether portal block, walk all the way into the portal
     * instead of stopping one block before.
     */
    public final Setting<Boolean> enterPortal = new Setting<>(true);

    /**
     * Don't repropagate cost improvements below 0.01 ticks. They're all just floating point inaccuracies,
     * and there's no point.
     */
    public final Setting<Boolean> minimumImprovementRepropagation = new Setting<>(true);

    /**
     * After calculating a path (potentially through cached chunks), artificially cut it off to just the part that is
     * entirely within currently loaded chunks. Improves path safety because cached chunks are heavily simplified.
     * <p>
     * This is much safer to leave off now, and makes pathing more efficient. More explanation in the issue.
     *
     * @see <a href="https://github.com/cabaletta/baritone/issues/114">Issue #114</a>
     */
    public final Setting<Boolean> cutoffAtLoadBoundary = new Setting<>(false);

    /**
     * If a movement's cost increases by more than this amount between calculation and execution (due to changes
     * in the environment / world), cancel and recalculate
     */
    public final Setting<Double> maxCostIncrease = new Setting<>(10D);

    /**
     * Stop 5 movements before anything that made the path COST_INF.
     * For example, if lava has spread across the path, don't walk right up to it then recalculate, it might
     * still be spreading lol
     */
    public final Setting<Integer> costVerificationLookahead = new Setting<>(5);

    /**
     * Static cutoff factor. 0.9 means cut off the last 10% of all paths, regardless of chunk load state
     */
    public final Setting<Double> pathCutoffFactor = new Setting<>(0.9);

    /**
     * Only apply static cutoff for paths of at least this length (in terms of number of movements)
     */
    public final Setting<Integer> pathCutoffMinimumLength = new Setting<>(30);

    /**
     * Start planning the next path once the remaining movements tick estimates sum up to less than this value
     */
    public final Setting<Integer> planningTickLookahead = new Setting<>(150);

    /**
     * Default size of the Long2ObjectOpenHashMap used in pathing
     */
    public final Setting<Integer> pathingMapDefaultSize = new Setting<>(1024);

    /**
     * Load factor coefficient for the Long2ObjectOpenHashMap used in pathing
     * <p>
     * Decrease for faster map operations, but higher memory usage
     */
    public final Setting<Float> pathingMapLoadFactor = new Setting<>(0.75f);

    /**
     * How far are you allowed to fall onto solid ground (without a water bucket)?
     * 3 won't deal any damage. The player's SAFE_FALL_DISTANCE attribute (increased by the
     * Feather Falling enchantment) is honored automatically, so this setting acts as a lower
     * bound; you might still want to raise it if you're comfortable falling further than the
     * enchantment allows.
     */
    public final Setting<Integer> maxFallHeightNoWater = new Setting<>(3);

    /**
     * How far are you allowed to fall onto solid ground (with a water bucket)?
     * It's not that reliable, so I've set it below what would kill an unarmored player (23)
     */
    public final Setting<Integer> maxFallHeightBucket = new Setting<>(20);

    /**
     * Is it okay to sprint through a descend followed by a diagonal?
     * The player overshoots the landing, but not enough to fall off. And the diagonal ensures that there isn't
     * lava or anything that's !canWalkInto in that space, so it's technically safe, just a little sketchy.
     * <p>
     * Note: this is *not* related to the allowDiagonalDescend setting, that is a completely different thing.
     */
    public final Setting<Boolean> allowOvershootDiagonalDescend = new Setting<>(true);

    /**
     * If your goal is a GoalBlock in an unloaded chunk, assume it's far enough away that the Y coord
     * doesn't matter yet, and replace it with a GoalXZ to the same place before calculating a path.
     * Once a segment ends within chunk load range of the GoalBlock, it will go back to normal behavior
     * of considering the Y coord. The reasoning is that if your X and Z are 10,000 blocks away,
     * your Y coordinate's accuracy doesn't matter at all until you get much much closer.
     */
    public final Setting<Boolean> simplifyUnloadedYCoord = new Setting<>(true);

    /**
     * Whenever a block changes, repack the whole chunk that it's in
     */
    public final Setting<Boolean> repackOnAnyBlockChange = new Setting<>(true);

    /**
     * If a movement takes this many ticks more than its initial cost estimate, cancel it
     */
    public final Setting<Integer> movementTimeoutTicks = new Setting<>(100);

    /**
     * Pathing ends after this amount of time, but only if a path has been found
     * <p>
     * If no valid path (length above the minimum) has been found, pathing continues up until the failure timeout
     */
    public final Setting<Long> primaryTimeoutMS = new Setting<>(500L);

    /**
     * Enable combat mode pathing tweaks (shorter timeout, relaxed cost heuristic, lower MIN_DIST_PATH)
     */
    public final Setting<Boolean> combatMode = new Setting<>(false);

    /**
     * Timeout for primary path searches when combatMode is enabled
     */
    public final Setting<Long> combatTimeoutMS = new Setting<>(200L);

    /**
     * Cost multiplier applied when walking onto blast-resistant footing (bedrock, obsidian,
     * crying obsidian, reinforced deepslate) while {@link #combatMode} is enabled.
     */
    public final Setting<Double> combatBlastResistantFootingFavor = new Setting<>(0.78D);

    /**
     * Disallow breaking slow blocks (destroy speed &gt; 0.3) during path calculation when
     * {@link #combatMode} is enabled.
     */
    public final Setting<Boolean> combatDisallowSlowBreak = new Setting<>(true);

    /**
     * Humanize movement transitions (corner overshoot, sprint drop) to reduce mechanical profile
     */
    public final Setting<Boolean> humanizeMovements = new Setting<>(true);

    /**
     * Add timing jitter (0-1 tick delays) to input action triggers (jump, sprint-toggle, block breaking/placing start)
     */
    public final Setting<Boolean> inputJitter = new Setting<>(true);

    /**
     * Delay tool switching by 2-4 ticks (100-200ms) with Gaussian noise to mimic human hotbar selection
     */
    public final Setting<Boolean> inventoryDelay = new Setting<>(true);

    /**
     * Pathing can never take longer than this, even if that means failing to find any path at all
     */
    public final Setting<Long> failureTimeoutMS = new Setting<>(2000L);

    /**
     * Planning ahead while executing a segment ends after this amount of time, but only if a path has been found
     * <p>
     * If no valid path (length above the minimum) has been found, pathing continues up until the failure timeout
     */
    public final Setting<Long> planAheadPrimaryTimeoutMS = new Setting<>(4000L);

    /**
     * Planning ahead while executing a segment can never take longer than this, even if that means failing to find any path at all
     */
    public final Setting<Long> planAheadFailureTimeoutMS = new Setting<>(5000L);

    /**
     * For debugging, consider nodes much much slower
     */
    public final Setting<Boolean> slowPath = new Setting<>(false);

    /**
     * Milliseconds between each node
     */
    public final Setting<Long> slowPathTimeDelayMS = new Setting<>(100L);

    /**
     * The alternative timeout number when slowPath is on
     */
    public final Setting<Long> slowPathTimeoutMS = new Setting<>(40000L);


    /**
     * allows baritone to save bed waypoints when interacting with beds
     */
    public final Setting<Boolean> doBedWaypoints = new Setting<>(true);

    /**
     * allows baritone to save death waypoints
     */
    public final Setting<Boolean> doDeathWaypoints = new Setting<>(true);

    /**
     * The big one. Download all chunks in simplified 2-bit format and save them for better very-long-distance pathing.
     */
    public final Setting<Boolean> chunkCaching = new Setting<>(true);

    /**
     * On save, delete from RAM any cached regions that are more than 1024 blocks away from the player
     * <p>
     * Temporarily disabled
     * <p>
     * Temporarily reenabled
     *
     * @see <a href="https://github.com/cabaletta/baritone/issues/248">Issue #248</a>
     */
    public final Setting<Boolean> pruneRegionsFromRAM = new Setting<>(true);

    /**
     * The chunk packer queue can never grow to larger than this, if it does, the oldest chunks are discarded
     * <p>
     * The newest chunks are kept, so that if you're moving in a straight line quickly then stop, your immediate render distance is still included
     */
    public final Setting<Integer> chunkPackerQueueMaxSize = new Setting<>(2000);

    /**
     * Fill in blocks behind you
     */
    public final Setting<Boolean> backfill = new Setting<>(false);

    /**
     * Shows popup message in the upper right corner, similarly to when you make an advancement
     */
    public final Setting<Boolean> logAsToast = new Setting<>(false);

    /**
     * Print all the debug messages to chat
     */
    public final Setting<Boolean> chatDebug = new Setting<>(false);

    /**
     * Write Baritone's debug messages (pathing, elytra, mining, cache, ...) to the game log (latest.log)
     * at INFO level with a [debug] marker. Independent of {@link #chatDebug}. Can also be forced on at
     * launch with the JVM argument {@code -Dbaritone.debug=true}.
     */
    public final Setting<Boolean> debugLogging = new Setting<>(false);

    /**
     * Write Baritone's INFO/debug game-log lines from a background thread so log floods never stall the game or
     * pathing thread. Warnings, errors and stack traces are always written synchronously.
     */
    public final Setting<Boolean> asyncLogging = new Setting<>(true);

    /**
     * Allow chat based control of Baritone. Most likely should be disabled when Baritone is imported for use in
     * something else
     */
    public final Setting<Boolean> chatControl = new Setting<>(false);

    /**
     * Some clients like Impact try to force chatControl to off, so here's a second setting to do it anyway
     */
    public final Setting<Boolean> chatControlAnyway = new Setting<>(false);

    /**
     * Render the path
     */
    public final Setting<Boolean> renderPath = new Setting<>(true);

    /**
     * Renders the frontier exploration map slice (cave-exposed / plain / goal chunk markers
     * at y=80) while the FrontierExplorer process is active.
     */
    public final Setting<Boolean> renderFrontierMap = new Setting<>(true);

    /**
     * S66: draw the current path as a smooth spline through the nodes instead of a jagged node chain.
     */
    public final Setting<Boolean> renderPathSmooth = new Setting<>(true);

    /**
     * Render the path as a line instead of a frickin thingy
     */
    public final Setting<Boolean> renderPathAsLine = new Setting<>(false);

    /**
     * Render the goal
     */
    public final Setting<Boolean> renderGoal = new Setting<>(true);

    /**
     * Render the goal as a sick animated thingy instead of just a box
     * (also controls animation of GoalXZ if {@link #renderGoalXZBeacon} is enabled)
     */
    public final Setting<Boolean> renderGoalAnimated = new Setting<>(true);

    /**
     * Render selection boxes
     */
    public final Setting<Boolean> renderSelectionBoxes = new Setting<>(true);

    /**
     * Ignore depth when rendering the goal
     */
    public final Setting<Boolean> renderGoalIgnoreDepth = new Setting<>(true);

    /**
     * Renders X/Z type Goals as a no-depth beacon beam instead of the full-height goal box.
     */
    public final Setting<Boolean> renderGoalXZBeacon = new Setting<>(false);

    /**
     * Ignore depth when rendering the selection boxes (to break, to place, to walk into)
     */
    public final Setting<Boolean> renderSelectionBoxesIgnoreDepth = new Setting<>(true);

    /**
     * Ignore depth when rendering the path
     */
    public final Setting<Boolean> renderPathIgnoreDepth = new Setting<>(true);

    /**
     * Line width of the path when rendered, in pixels
     */
    public final Setting<Float> pathRenderLineWidthPixels = new Setting<>(5F);

    /**
     * Line width of the goal when rendered, in pixels
     */
    public final Setting<Float> goalRenderLineWidthPixels = new Setting<>(3F);

    /**
     * Start fading out the path at 20 movements ahead, and stop rendering it entirely 30 movements ahead.
     * Improves FPS.
     */
    public final Setting<Boolean> fadePath = new Setting<>(false);

    /**
     * Move without having to force the client-sided rotations
     */
    public final Setting<Boolean> freeLook = new Setting<>(true);

    /**
     * Break and place blocks without having to force the client-sided rotations. Requires {@link #freeLook}.
     */
    public final Setting<Boolean> blockFreeLook = new Setting<>(false);

    /**
     * Automatically elytra fly without having to force the client-sided rotations.
     */
    public final Setting<Boolean> elytraFreeLook = new Setting<>(true);

    /**
     * Enables continuous smooth camera rotation for all Baritone movements, pathing, mining, and building.
     * Uses eased (smoothstep) interpolation — the camera accelerates out of rest and decelerates into
     * each target — and every applied rotation is quantized to the mouse GCD (the smallest angle
     * increment reachable at the player's current mouse sensitivity) for anti-cheat compatibility.
     */
    public final Setting<Boolean> smoothLook = new Setting<>(true);

    /**
     * Same as {@link #smoothLook} but for elytra flying.
     */
    public final Setting<Boolean> elytraSmoothLook = new Setting<>(true);

    /**
     * Maximum degrees the player camera can turn per tick during smooth look. This is the peak turn
     * rate of the eased animation (reached mid-turn); the camera accelerates toward it from rest and
     * decelerates into the target. Higher values turn faster, lower values look smoother and more human.
     */
    public final Setting<Double> maxLookTurnSpeed = new Setting<>(95.0);

    /**
     * The number of ticks forming the time constant of the smooth-look chase
     * ({@code smoothLook}); higher values give smoother but lazier camera motion
     * (the critically-damped spring's tau is this value divided by 3). Default 3.
     */
    public final Setting<Integer> smoothLookTicks = new Setting<>(3);

    /**
     * Rotation smoothing profile (applies to {@link #smoothLook} and {@link #smoothSilentLook}):
     * <ul>
     *     <li>{@code LEGIT_SMOOTH} (default): Fitts-law timed minimum-jerk saccades with a slow settle, slower
     *     pitch than yaw, small deterministic over/undershoot, correlated micro-noise, path gaze and idle gaze.</li>
     *     <li>{@code BALANCED}: the same model with shorter durations and smaller error terms.</li>
     *     <li>{@code FAST}: the legacy single critically-damped spring (snappier, opt-in).</li>
     * </ul>
     * Elytra flight always uses the legacy spring.
     */
    public final Setting<String> lookProfile = new Setting<>("LEGIT_SMOOTH");

    /**
     * Smooth silent (server-side) rotations too, using the same profile as the camera, and ease the server
     * rotation back to the camera when a silent rotation ends instead of snapping. Silent rotations are what
     * anticheat sees, so this is on by default. Never applied while elytra flying.
     */
    public final Setting<Boolean> smoothSilentLook = new Setting<>(true);

    /**
     * Bounded, correlated micro-noise on non-interaction aim so it isn't laser-perfect (profile amplitude:
     * LEGIT_SMOOTH 0.12 deg, BALANCED 0.06 deg, FAST off). Never applied to block interaction or while hurt.
     */
    public final Setting<Boolean> lookMicroNoise = new Setting<>(true);

    /**
     * While walking a path, look at the ground a few blocks ahead on the path (distance grows with speed)
     * instead of holding a fixed pitch. Only replaces the pitch when the movement doesn't care about it.
     */
    public final Setting<Boolean> lookPathGaze = new Setting<>(true);

    /**
     * When Baritone is in control but has nothing to look at (waiting for a path, a farm to grow, ...), let the
     * camera drift slowly instead of freezing. Only with {@link #freeLook} off (it never moves a free-look camera),
     * and it stops as soon as you move the mouse.
     */
    public final Setting<Boolean> lookIdleGaze = new Setting<>(true);

    /**
     * Ticks over which the turn rate ramps back up after a server teleport/setback, so the camera eases out of
     * the correction instead of whipping straight back. 0 disables.
     */
    public final Setting<Integer> lookSetbackEaseTicks = new Setting<>(8);

    /**
     * When true, the player will remain with its existing look direction as often as possible.
     * Although, in some cases this can get it stuck, hence this setting to disable that behavior.
     */
    public final Setting<Boolean> remainWithExistingLookDirection = new Setting<>(true);

    /**
     * Will cause some minor behavioral differences to ensure that Baritone works on anticheats.
     * <p>
     * At the moment this will silently set the player's rotations when using freeLook so you're not sprinting in
     * directions other than forward, which is picken up by more "advanced" anticheats like AAC, but not NCP.
     */
    public final Setting<Boolean> antiCheatCompatibility = new Setting<>(true);

    /**
     * Exclusively use cached chunks for pathing
     * <p>
     * Never turn this on
     */
    public final Setting<Boolean> pathThroughCachedOnly = new Setting<>(false);

    /**
     * Continue sprinting while in water
     */
    public final Setting<Boolean> sprintInWater = new Setting<>(true);

    /**
     * When GetToBlockProcess or MineProcess fails to calculate a path, instead of just giving up, mark the closest instance
     * of that block as "unreachable" and go towards the next closest. GetToBlock expands this search to the whole "vein"; MineProcess does not.
     * This is because MineProcess finds individual impossible blocks (like one block in a vein that has gravel on top then lava, so it can't break)
     * Whereas GetToBlock should blacklist the whole "vein" if it can't get to any of them.
     */
    public final Setting<Boolean> blacklistClosestOnFailure = new Setting<>(true);

    /**
     * 😎 Render cached chunks as semitransparent. Doesn't work with OptiFine 😭 Rarely randomly crashes, see <a href="https://github.com/cabaletta/baritone/issues/327">this issue</a>.
     * <p>
     * Can be very useful on servers with low render distance. After enabling, you may need to reload the world in order for it to have an effect
     * (e.g. disconnect and reconnect, enter then exit the nether, die and respawn, etc). This may literally kill your FPS and CPU because
     * every chunk gets recompiled twice as much as normal, since the cached version comes into range, then the normal one comes from the server for real.
     * <p>
     * Note that flowing water is cached as AVOID, which is rendered as lava. As you get closer, you may therefore see lava falls being replaced with water falls.
     * <p>
     * SOLID is rendered as stone in the overworld, netherrack in the nether, and end stone in the end
     */
    public final Setting<Boolean> renderCachedChunks = new Setting<>(false);

    /**
     * 0.0f = not visible, fully transparent (instead of setting this to 0, turn off renderCachedChunks)
     * 1.0f = fully opaque
     */
    public final Setting<Float> cachedChunksOpacity = new Setting<>(0.5f);

    /**
     * Whether or not to allow you to run Baritone commands with the prefix
     */
    public final Setting<Boolean> prefixControl = new Setting<>(true);

    /**
     * The command prefix for chat control
     */
    public final Setting<String> prefix = new Setting<>("#");

    /**
     * Use a short Baritone prefix [B] instead of [Baritone] when logging to chat
     */
    public final Setting<Boolean> shortBaritonePrefix = new Setting<>(false);

    /**
     * Use a modern message tag instead of a prefix when logging to chat
     */
    public final Setting<Boolean> useMessageTag = new Setting<>(false);

    /**
     * Echo commands to chat when they are run
     */
    public final Setting<Boolean> echoCommands = new Setting<>(true);

    /**
     * Censor coordinates in goals and block positions
     */
    public final Setting<Boolean> censorCoordinates = new Setting<>(false);

    /**
     * Censor arguments to ran commands, to hide, for example, coordinates to #goal
     */
    public final Setting<Boolean> censorRanCommands = new Setting<>(false);

    /**
     * Stop using tools just before they are going to break.
     */
    public final Setting<Boolean> itemSaver = new Setting<>(false);

    /**
     * Durability to leave on the tool when using itemSaver
     */
    public final Setting<Integer> itemSaverThreshold = new Setting<>(10);

    /**
     * Always prefer silk touch tools over regular tools. This will not sacrifice speed, but it will always prefer silk
     * touch tools over other tools of the same speed. This includes always choosing ANY silk touch tool over your hand.
     */
    public final Setting<Boolean> preferSilkTouch = new Setting<>(false);

    /**
     * Don't stop walking forward when you need to break blocks in your way
     */
    public final Setting<Boolean> walkWhileBreaking = new Setting<>(true);

    /**
     * When a new segment is calculated that doesn't overlap with the current one, but simply begins where the current segment ends,
     * splice it on and make a longer combined path. If this setting is off, any planned segment will not be spliced and will instead
     * be the "next path" in PathingBehavior, and will only start after this one ends. Turning this off hurts planning ahead,
     * because the next segment will exist even if it's very short.
     *
     * @see #planningTickLookahead
     */
    public final Setting<Boolean> splicePath = new Setting<>(true);

    /**
     * If we are more than 300 movements into the current path, discard the oldest segments, as they are no longer useful
     */
    public final Setting<Integer> maxPathHistoryLength = new Setting<>(300);

    /**
     * If the current path is too long, cut off this many movements from the beginning.
     */
    public final Setting<Integer> pathHistoryCutoffAmount = new Setting<>(50);

    /**
     * Rescan for the goal once every 5 ticks.
     * Set to 0 to disable.
     */
    public final Setting<Integer> mineGoalUpdateInterval = new Setting<>(5);

    /**
     * After finding this many instances of the target block in the cache, it will stop expanding outward the chunk search.
     */
    public final Setting<Integer> maxCachedWorldScanCount = new Setting<>(10);

    /**
     * Mine will not scan for or remember more than this many target locations.
     * Note that the number of locations retrieved from cache is additionaly
     * limited by {@link #maxCachedWorldScanCount}.
     */
    public final Setting<Integer> mineMaxOreLocationsCount = new Setting<>(64);

    /**
     * Sets the minimum y level whilst mining - set to 0 to turn off.
     * if world has negative y values, subtract the min world height to get the value to put here
     */
    public final Setting<Integer> minYLevelWhileMining = new Setting<>(0);

    /**
     * Sets the maximum y level to mine ores at.
     */
    public final Setting<Integer> maxYLevelWhileMining = new Setting<>(2031);

    /**
     * This will only allow baritone to mine exposed ores, can be used to stop ore obfuscators on servers that use them.
     */
    public final Setting<Boolean> allowOnlyExposedOres = new Setting<>(false);

    /**
     * When allowOnlyExposedOres is enabled this is the distance around to search.
     * <p>
     * It is recommended to keep this value low, as it dramatically increases calculation times.
     */
    public final Setting<Integer> allowOnlyExposedOresDistance = new Setting<>(1);

    /**
     * When GetToBlock or non-legit Mine doesn't know any locations for the desired block, explore randomly instead of giving up.
     */
    public final Setting<Boolean> exploreForBlocks = new Setting<>(true);

    /**
     * While exploring the world, offset the closest unloaded chunk by this much in both axes.
     * <p>
     * This can result in more efficient loading, if you set this to the render distance.
     */
    public final Setting<Integer> worldExploringChunkOffset = new Setting<>(0);

    /**
     * Take the 10 closest chunks, even if they aren't strictly tied for distance metric from origin.
     */
    public final Setting<Integer> exploreChunkSetMinimumSize = new Setting<>(10);

    /**
     * Attempt to maintain Y coordinate while exploring
     * <p>
     * -1 to disable
     */
    public final Setting<Integer> exploreMaintainY = new Setting<>(64);

    /**
     * Replant normal Crops while farming and leave cactus and sugarcane to regrow
     */
    public final Setting<Boolean> replantCrops = new Setting<>(true);

    /**
     * Replant nether wart while farming. This setting only has an effect when replantCrops is also enabled
     */
    public final Setting<Boolean> replantNetherWart = new Setting<>(false);

    /**
     * When enabled, farming will be restricted to the current selection.
     */
    public final Setting<Boolean> farmUsingSelection = new Setting<>(false);

    /**
     * Farming will scan for at most this many blocks.
     */
    public final Setting<Integer> farmMaxScanSize = new Setting<>(256);

    /**
     * When the cache scan gives less blocks than the maximum threshold (but still above zero), scan the main world too.
     * <p>
     * Only if you have a beefy CPU and automatically mine blocks that are in cache
     */
    public final Setting<Boolean> extendCacheOnThreshold = new Setting<>(false);

    /**
     * Don't consider the next layer in builder until the current one is done
     */
    public final Setting<Boolean> buildInLayers = new Setting<>(false);

    /**
     * false = build from bottom to top
     * <p>
     * true = build from top to bottom
     */
    public final Setting<Boolean> layerOrder = new Setting<>(false);

    /**
     * How high should the individual layers be?
     */
    public final Setting<Integer> layerHeight = new Setting<>(1);

    /**
     * Start building the schematic at a specific layer.
     * Can help on larger builds when schematic wants to break things its already built
     */
    public final Setting<Integer> startAtLayer = new Setting<>(0);

    /**
     * If a layer is unable to be constructed, just skip it.
     */
    public final Setting<Boolean> skipFailedLayers = new Setting<>(false);

    /**
     * Only build the selected part of schematics
     */
    public final Setting<Boolean> buildOnlySelection = new Setting<>(false);

    /**
     * How far to move before repeating the build. 0 to disable repeating on a certain axis, 0,0,0 to disable entirely
     */
    public final Setting<Vec3i> buildRepeat = new Setting<>(new Vec3i(0, 0, 0));

    /**
     * How many times to buildrepeat. -1 for infinite.
     */
    public final Setting<Integer> buildRepeatCount = new Setting<>(-1);

    /**
     * Don't notify schematics that they are moved.
     * e.g. replacing will replace the same spots for every repetition
     * Mainly for backward compatibility.
     */
    public final Setting<Boolean> buildRepeatSneaky = new Setting<>(true);

    /**
     * Allow standing above a block while mining it, in BuilderProcess
     * <p>
     * Experimental
     */
    public final Setting<Boolean> breakFromAbove = new Setting<>(false);

    /**
     * As well as breaking from above, set a goal to up and to the side of all blocks to break.
     * <p>
     * Never turn this on without also turning on breakFromAbove.
     */
    public final Setting<Boolean> goalBreakFromAbove = new Setting<>(false);

    /**
     * Build in map art mode, which makes baritone only care about the top block in each column
     */
    public final Setting<Boolean> mapArtMode = new Setting<>(false);

    /**
     * Override builder's behavior to not attempt to correct blocks that are currently water
     */
    public final Setting<Boolean> okIfWater = new Setting<>(false);

    /**
     * The set of incorrect blocks can never grow beyond this size
     */
    public final Setting<Integer> incorrectSize = new Setting<>(100);

    /**
     * Multiply the cost of breaking a block that's correct in the builder's schematic by this coefficient
     */
    public final Setting<Double> breakCorrectBlockPenaltyMultiplier = new Setting<>(10d);

    /**
     * Multiply the cost of placing a block that's incorrect in the builder's schematic by this coefficient
     */
    public final Setting<Double> placeIncorrectBlockPenaltyMultiplier = new Setting<>(2d);

    /**
     * When this setting is true, build a schematic with the highest X coordinate being the origin, instead of the lowest
     */
    public final Setting<Boolean> schematicOrientationX = new Setting<>(false);

    /**
     * When this setting is true, build a schematic with the highest Y coordinate being the origin, instead of the lowest
     */
    public final Setting<Boolean> schematicOrientationY = new Setting<>(false);

    /**
     * When this setting is true, build a schematic with the highest Z coordinate being the origin, instead of the lowest
     */
    public final Setting<Boolean> schematicOrientationZ = new Setting<>(false);

    /**
     * Rotates the schematic before building it.
     * Possible values are
     * <ul>
     *  <li> NONE - No rotation </li>
     *  <li> CLOCKWISE_90 - Rotate 90° clockwise </li>
     *  <li> CLOCKWISE_180 - Rotate 180° clockwise </li>
     *  <li> COUNTERCLOCKWISE_90 - Rotate 270° clockwise </li>
     * </ul>
     */
    public final Setting<Rotation> buildSchematicRotation = new Setting<>(Rotation.NONE);

    /**
     * Mirrors the schematic before building it.
     * Possible values are
     * <ul>
     *  <li> FRONT_BACK - mirror the schematic along its local x axis </li>
     *  <li> LEFT_RIGHT - mirror the schematic along its local z axis </li>
     * </ul>
     */
    public final Setting<Mirror> buildSchematicMirror = new Setting<>(Mirror.NONE);

    /**
     * The fallback used by the build command when no extension is specified. This may be useful if schematics of a
     * particular format are used often, and the user does not wish to have to specify the extension with every usage.
     */
    public final Setting<String> schematicFallbackExtension = new Setting<>("schematic");

    /**
     * Distance to scan every tick for updates. Expanding this beyond player reach distance (i.e. setting it to 6 or above)
     * is only necessary in very large schematics where rescanning the whole thing is costly.
     */
    public final Setting<Integer> builderTickScanRadius = new Setting<>(5);

    /**
     * While mining, should it also consider dropped items of the correct type as a pathing destination (as well as ore blocks)?
     */
    public final Setting<Boolean> mineScanDroppedItems = new Setting<>(true);

    /**
     * While mining, wait this number of milliseconds after mining an ore to see if it will drop an item
     * instead of immediately going onto the next one
     * <p>
     * Thanks Louca
     */
    public final Setting<Long> mineDropLoiterDurationMSThanksLouca = new Setting<>(250L);

    /**
     * Trim incorrect positions too far away, helps performance but hurts reliability in very large schematics
     */
    public final Setting<Boolean> distanceTrim = new Setting<>(true);

    /**
     * Cancel the current path if the goal has changed, and the path originally ended in the goal but doesn't anymore.
     * <p>
     * Currently only runs when either MineBehavior or FollowBehavior is active.
     * <p>
     * For example, if Baritone is doing "mine iron_ore", the instant it breaks the ore (and it becomes air), that location
     * is no longer a goal. This means that if this setting is true, it will stop there. If this setting were off, it would
     * continue with its path, and walk into that location. The tradeoff is if this setting is true, it mines ores much faster
     * since it doesn't waste any time getting into locations that no longer contain ores, but on the other hand, it misses
     * some drops, and continues on without ever picking them up.
     * <p>
     * Also on cosmic prisons this should be set to true since you don't actually mine the ore it just gets replaced with stone.
     */
    public final Setting<Boolean> cancelOnGoalInvalidation = new Setting<>(true);

    /**
     * The "axis" command (aka GoalAxis) will go to a axis, or diagonal axis, at this Y level.
     */
    public final Setting<Integer> axisHeight = new Setting<>(120);

    /**
     * Disconnect from the server upon arriving at your goal
     */
    public final Setting<Boolean> disconnectOnArrival = new Setting<>(false);

    /**
     * Disallow MineBehavior from using X-Ray to see where the ores are. Turn this option on to force it to mine "legit"
     * where it will only mine an ore once it can actually see it, so it won't do or know anything that a normal player
     * couldn't. If you don't want it to look like you're X-Raying, turn this on
     * This will always explore, regardless of exploreForBlocks
     */
    public final Setting<Boolean> legitMine = new Setting<>(false);

    /**
     * What Y level to go to for legit strip mining
     */
    public final Setting<Integer> legitMineYLevel = new Setting<>(-59);

    /**
     * Magically see ores that are separated diagonally from existing ores. Basically like mining around the ores that it finds
     * in case there's one there touching it diagonally, except it checks it un-legit-ly without having the mine blocks to see it.
     * You can decide whether this looks plausible or not.
     * <p>
     * This is disabled because it results in some weird behavior. For example, it can """see""" the top block of a vein of iron_ore
     * through a lava lake. This isn't an issue normally since it won't consider anything touching lava, so it just ignores it.
     * However, this setting expands that and allows it to see the entire vein so it'll mine under the lava lake to get the iron that
     * it can reach without mining blocks adjacent to lava. This really defeats the purpose of legitMine since a player could never
     * do that lol, so thats one reason why its disabled
     */
    public final Setting<Boolean> legitMineIncludeDiagonals = new Setting<>(false);

    /**
     * When mining block of a certain type, try to mine two at once instead of one.
     * If the block above is also a goal block, set GoalBlock instead of GoalTwoBlocks
     * If the block below is also a goal block, set GoalBlock to the position one down instead of GoalTwoBlocks
     */
    public final Setting<Boolean> forceInternalMining = new Setting<>(true);

    /**
     * Modification to the previous setting, only has effect if forceInternalMining is true
     * If true, only apply the previous setting if the block adjacent to the goal isn't air.
     */
    public final Setting<Boolean> internalMiningAirException = new Setting<>(true);

    /**
     * The actual GoalNear is set this distance away from the entity you're following
     * <p>
     * For example, set followOffsetDistance to 5 and followRadius to 0 to always stay precisely 5 blocks north of your follow target.
     */
    public final Setting<Double> followOffsetDistance = new Setting<>(0D);

    /**
     * The actual GoalNear is set in this direction from the entity you're following. This value is in degrees.
     */
    public final Setting<Float> followOffsetDirection = new Setting<>(0F);

    /**
     * The radius (for the GoalNear) of how close to your target position you actually have to be
     */
    public final Setting<Integer> followRadius = new Setting<>(3);

    /**
     * The maximum distance to the entity you're following
     */
    public final Setting<Integer> followTargetMaxDistance = new Setting<>(0);

    /**
     * Goal quantization threshold in blocks for follow process.
     * When following a target, a new path is only calculated if the target has moved more than this distance
     * from the anchor position the current path was computed for. This suppresses per-tick micro-repaths.
     * Set to 0 to disable quantization.
     */
    public final Setting<Double> followGoalQuantization = new Setting<>(1.0D);

    /**
     * Number of ticks ahead to project a moving follow target's XZ velocity when computing follow goals.
     * Set to 0 to disable velocity leading.
     */
    public final Setting<Integer> followLeadTicks = new Setting<>(8);

    /**
     * Turn this on if your exploration filter is enormous, you don't want it to check if it's done,
     * and you are just fine with it just hanging on completion
     */
    public final Setting<Boolean> disableCompletionCheck = new Setting<>(false);

    /**
     * Cached chunks (regardless of if they're in RAM or saved to disk) expire and are deleted after this number of seconds
     * -1 to disable
     * <p>
     * I would highly suggest leaving this setting disabled (-1).
     * <p>
     * The only valid reason I can think of enable this setting is if you are extremely low on disk space and you play on multiplayer,
     * and can't take (average) 300kb saved for every 512x512 area. (note that more complicated terrain is less compressible and will take more space)
     * <p>
     * However, simply discarding old chunks because they are old is inadvisable. Baritone is extremely good at correcting
     * itself and its paths as it learns new information, as new chunks load. There is no scenario in which having an
     * incorrect cache can cause Baritone to get stuck, take damage, or perform any action it wouldn't otherwise, everything
     * is rechecked once the real chunk is in range.
     * <p>
     * Having a robust cache greatly improves long distance pathfinding, as it's able to go around large scale obstacles
     * before they're in render distance. In fact, when the chunkCaching setting is disabled and Baritone starts anew
     * every time, or when you enter a completely new and very complicated area, it backtracks far more often because it
     * has to build up that cache from scratch. But after it's gone through an area just once, the next time will have zero
     * backtracking, since the entire area is now known and cached.
     */
    public final Setting<Long> cachedChunksExpirySeconds = new Setting<>(-1L);

    /**
     * The function that is called when Baritone will log to chat. This function can be added to
     * via {@link Consumer#andThen(Consumer)} or it can completely be overriden via setting
     * {@link Setting#value};
     */
    @JavaOnly
    public final Setting<Consumer<Component>> logger = new Setting<>((msg) -> {
        try {
            final GuiMessageTag tag = useMessageTag.value ? Helper.MESSAGE_TAG : null;
            Minecraft.getInstance().gui.hud.getChat().addPlayerMessage(msg, null, tag);
        } catch (Throwable t) {
            LOGGER.warn("Failed to log message to chat: " + msg.getString(), t);
        }
    });

    /**
     * The function that is called when Baritone will send a desktop notification. This function can be added to
     * via {@link Consumer#andThen(Consumer)} or it can completely be overriden via setting
     * {@link Setting#value};
     */
    @JavaOnly
    public final Setting<BiConsumer<String, Boolean>> notifier = new Setting<>(NotificationHelper::notify);

    /**
     * The function that is called when Baritone will show a toast. This function can be added to
     * via {@link Consumer#andThen(Consumer)} or it can completely be overriden via setting
     * {@link Setting#value};
     */
    @JavaOnly
    public final Setting<BiConsumer<Component, Component>> toaster = new Setting<>(BaritoneToast::addOrUpdate);

    /**
     * Print out ALL command exceptions as a stack trace to stdout, even simple syntax errors
     */
    public final Setting<Boolean> verboseCommandExceptions = new Setting<>(false);

    /**
     * The size of the box that is rendered when the current goal is a GoalYLevel
     */
    public final Setting<Double> yLevelBoxSize = new Setting<>(15D);

    /**
     * The color of the current path
     */
    public final Setting<Color> colorCurrentPath = new Setting<>(Color.RED);

    /**
     * The color of the next path
     */
    public final Setting<Color> colorNextPath = new Setting<>(Color.MAGENTA);

    /**
     * The color of the blocks to break
     */
    public final Setting<Color> colorBlocksToBreak = new Setting<>(Color.RED);

    /**
     * The color of the blocks to place
     */
    public final Setting<Color> colorBlocksToPlace = new Setting<>(Color.GREEN);

    /**
     * The color of the blocks to walk into
     */
    public final Setting<Color> colorBlocksToWalkInto = new Setting<>(Color.MAGENTA);

    /**
     * The color of the best path so far
     */
    public final Setting<Color> colorBestPathSoFar = new Setting<>(Color.BLUE);

    /**
     * The color of the path to the most recent considered node
     */
    public final Setting<Color> colorMostRecentConsidered = new Setting<>(Color.CYAN);

    /**
     * The color of the goal box
     */
    public final Setting<Color> colorGoalBox = new Setting<>(Color.GREEN);

    /**
     * The color of the goal box when it's inverted
     */
    public final Setting<Color> colorInvertedGoalBox = new Setting<>(Color.RED);

    /**
     * The color of all selections
     */
    public final Setting<Color> colorSelection = new Setting<>(Color.CYAN);

    /**
     * The color of the selection pos 1
     */
    public final Setting<Color> colorSelectionPos1 = new Setting<>(Color.BLACK);

    /**
     * The color of the selection pos 2
     */
    public final Setting<Color> colorSelectionPos2 = new Setting<>(Color.ORANGE);

    /**
     * The opacity of the selection. 0 is completely transparent, 1 is completely opaque
     */
    public final Setting<Float> selectionOpacity = new Setting<>(.5f);

    /**
     * Line width of the goal when rendered, in pixels
     */
    public final Setting<Float> selectionLineWidth = new Setting<>(2F);

    /**
     * Render selections
     */
    public final Setting<Boolean> renderSelection = new Setting<>(true);

    /**
     * Ignore depth when rendering selections
     */
    public final Setting<Boolean> renderSelectionIgnoreDepth = new Setting<>(true);

    /**
     * Render selection corners
     */
    public final Setting<Boolean> renderSelectionCorners = new Setting<>(true);

    /**
     * Use sword to mine.
     */
    public final Setting<Boolean> useSwordToMine = new Setting<>(true);

    /**
     * Desktop notifications
     */
    public final Setting<Boolean> desktopNotifications = new Setting<>(false);

    /**
     * Desktop notification on path complete
     */
    public final Setting<Boolean> notificationOnPathComplete = new Setting<>(true);

    /**
     * Desktop notification on farm fail
     */
    public final Setting<Boolean> notificationOnFarmFail = new Setting<>(true);

    /**
     * Desktop notification on build finished
     */
    public final Setting<Boolean> notificationOnBuildFinished = new Setting<>(true);

    /**
     * Desktop notification on explore finished
     */
    public final Setting<Boolean> notificationOnExploreFinished = new Setting<>(true);

    /**
     * Desktop notification on mine fail
     */
    public final Setting<Boolean> notificationOnMineFail = new Setting<>(true);

    /**
     * The number of ticks of elytra movement to simulate while firework boost is not active. Higher values are
     * computationally more expensive.
     */
    public final Setting<Integer> elytraSimulationTicks = new Setting<>(20);

    /**
     * The maximum allowed deviation in pitch from a direct line-of-sight to the flight target. Higher values are
     * computationally more expensive.
     */
    public final Setting<Integer> elytraPitchRange = new Setting<>(25);

    /**
     * The minimum speed that the player can drop to (in blocks/tick) before a firework is automatically deployed.
     */
    public final Setting<Double> elytraFireworkSpeed = new Setting<>(1.2);

    /**
     * The delay after the player's position is set-back by the server that a firework may be automatically deployed.
     * Value is in ticks.
     */
    public final Setting<Integer> elytraFireworkSetbackUseDelay = new Setting<>(15);

    /**
     * The minimum padding value that is added to the player's hitbox when considering which point to fly to on the
     * path. High values can result in points not being considered which are otherwise safe to fly to. Low values can
     * result in flight paths which are extremely tight, and there's the possibility of crashing due to getting too low
     * to the ground.
     */
    public final Setting<Double> elytraMinimumAvoidance = new Setting<>(0.2);

    /**
     * If enabled, avoids using fireworks when descending along the flight path.
     */
    public final Setting<Boolean> elytraConserveFireworks = new Setting<>(false);

    /**
     * Renders the raytraces that are performed by the elytra fly calculation.
     */
    public final Setting<Boolean> elytraRenderRaytraces = new Setting<>(false);

    /**
     * Renders the raytraces that are used in the hitbox part of the elytra fly calculation.
     * Requires {@link #elytraRenderRaytraces}.
     */
    public final Setting<Boolean> elytraRenderHitboxRaytraces = new Setting<>(false);

    /**
     * Renders the best elytra flight path that was simulated each tick.
     */
    public final Setting<Boolean> elytraRenderSimulation = new Setting<>(true);

    /**
     * Automatically path to and jump off of ledges to initiate elytra flight when grounded.
     */
    public final Setting<Boolean> elytraAutoJump = new Setting<>(false);

    /**
     * The seed used to generate chunks for long distance elytra path-finding in the nether.
     * Defaults to 2b2t's nether seed.
     */
    public final Setting<Long> elytraNetherSeed = new Setting<>(146008555100680L);

    /**
     * Whether nether-pathfinder should generate terrain based on {@link #elytraNetherSeed}.
     * If false all chunks that haven't been loaded are assumed to be air.
     */
    public final Setting<Boolean> elytraPredictTerrain = new Setting<>(false);

    /**
     * If true, allows the elytra pathfinder to route through tight spaces (gaps smaller
     * than 4 blocks). Default false = require at least 4 blocks of clearance on path
     * segments (safer at speed).
     */
    public final Setting<Boolean> elytraAllowTightSpaces = new Setting<>(false);

    /**
     * If true, runs the native pathfinder's refine pass after each A* segment to smooth
     * the node string. Slightly more expensive per pathfind; cleaner waypoints.
     */
    public final Setting<Boolean> elytraRefinePath = new Setting<>(false);

    /**
     * Automatically swap the current elytra with a new one when the durability gets too low
     */
    public final Setting<Boolean> elytraAutoSwap = new Setting<>(true);

    /**
     * The minimum durability an elytra can have before being swapped
     */
    public final Setting<Integer> elytraMinimumDurability = new Setting<>(5);

    /**
     * The minimum fireworks before landing early for safety
     */
    public final Setting<Integer> elytraMinFireworksBeforeLanding = new Setting<>(5);

    /**
     * Automatically land when elytra is almost out of durability, or almost out of fireworks
     */
    public final Setting<Boolean> elytraAllowEmergencyLand = new Setting<>(true);

    /**
     * Time between culling far away chunks from the nether pathfinder chunk cache
     */
    public final Setting<Long> elytraTimeBetweenCacheCullSecs = new Setting<>(TimeUnit.MINUTES.toSeconds(3));

    /**
     * Maximum distance chunks can be before being culled from the nether pathfinder chunk cache
     */
    public final Setting<Integer> elytraCacheCullDistance = new Setting<>(5000);

    /**
     * Should elytra consider nether brick a valid landing block
     */
    public final Setting<Boolean> elytraAllowLandOnNetherFortress = new Setting<>(false);

    /**
     * Has the user read and understood the elytra terms and conditions
     */
    public final Setting<Boolean> elytraTermsAccepted = new Setting<>(false);

    /**
     * Automatically resume an interrupted multi-leg elytra trip (see {@code .elytra trip}) at the correct leg
     * after a server restart or client crash
     */
    public final Setting<Boolean> elytraTripResume = new Setting<>(true);

    /**
     * Aerial survey (elytra roadmap item 5): the altitude (Y level) flown by the
     * {@code .frontier survey} elytra circuit over the frontier ring
     */
    public final Setting<Integer> elytraSurveyAltitude = new Setting<>(100);

    /**
     * Aerial survey (elytra roadmap item 5): whether {@code .frontier survey} is allowed to
     * issue elytra flight at all. When false, the survey subcommand is a no-op
     */
    public final Setting<Boolean> elytraSurveyEnabled = new Setting<>(true);

    /**
     * Prefer ice highways when elytra path-finding: nodes whose floor (the blocks up to
     * 4 below the flight node) is packed or blue ice are discounted by
     * {@link #elytraHighwayCostMultiplier} / {@link #elytraBlueIceCostMultiplier},
     * so A* biases routes along ice roads where one is available
     */
    public final Setting<Boolean> elytraPreferHighways = new Setting<>(true);

    /**
     * Cost multiplier applied to elytra path nodes whose floor is packed ice, once highway
     * continuity is established (see {@link #elytraPreferHighways}). 1.0 disables the discount
     */
    public final Setting<Double> elytraHighwayCostMultiplier = new Setting<>(0.5);

    /**
     * Cost multiplier applied to elytra path nodes whose floor is blue ice (the standard
     * player-built highway surface), once highway continuity is established
     * (see {@link #elytraPreferHighways}). Must be &le; {@link #elytraHighwayCostMultiplier}
     * for blue ice to be preferred over packed ice
     */
    public final Setting<Double> elytraBlueIceCostMultiplier = new Setting<>(0.35);

    /**
     * Verbose chat logging in elytra mode
     */
    public final Setting<Boolean> elytraChatSpam = new Setting<>(false);

    /**
     * May reduce memory usage by using a custom allocator for pathfinding
     */
    public final Setting<Boolean> elytraCustomAllocator = new Setting<>(true);

    /**
     * Allow the pathfinder to fly above y 128 in the nether.
     */
    public final Setting<Boolean> elytraAllowAboveRoof = new Setting<>(false);

    /**
     * Allow the pathfinder to access the baritone cache to improve pathing
     */
    public final Setting<Boolean> elytraUseCache = new Setting<>(true);

    /**
     * Allow the pathfinder to fly above the build limit in the overworld and end.
     */
    public final Setting<Boolean> elytraAllowAboveBuildLimit = new Setting<>(true);

    /**
     * Minimum distance in blocks of an elytra trip before the pathfinder will try to fly above build limit. (Minimum: 32). Requires {@link #elytraAllowAboveBuildLimit} to be enabled.
     */
    public final Setting<Integer> elytraLongDistanceThreshold = new Setting<>(500);

    /**
     * When on flat ground with no nearby cliff drop and fireworks available, jump and launch with a rocket.
     */
    public final Setting<Boolean> elytraRocketTakeoff = new Setting<>(true);

    /**
     * When emergency-landing due to low elytra durability, throw XP bottles to mend above 85% and relaunch.
     */
    public final Setting<Boolean> elytraAutoMendPitstop = new Setting<>(false);

    /**
     * Whether elytra flight should scan for and evade threats (hostile fireball-type projectiles and hostile players)
     */
    public final Setting<Boolean> elytraThreatAware = new Setting<>(true);

    /**
     * How many ticks between threat scans while elytra flying (see {@link #elytraThreatAware})
     */
    public final Setting<Integer> elytraThreatScanInterval = new Setting<>(4);

    /**
     * Radius (in blocks) around the player in which fireball-type projectiles are scanned for imminent impacts (see {@link #elytraThreatAware})
     */
    public final Setting<Double> elytraThreatRadius = new Setting<>(24.0);

    /**
     * Coordinate elytra takeoffs with other fleet bots through the agent message bus
     * (elytra roadmap item 4). On takeoff intent a {@code takeoff} note is posted to the
     * bus and recent notes from other bots are checked for lane conflicts; a conflicting
     * lane holds the takeoff (retried every 30s, at most 3 holds) before taking off anyway.
     * All bus interaction is asynchronous and fail-open
     */
    public final Setting<Boolean> elytraFleetCoordination = new Setting<>(false);

    /**
     * HTTP endpoint of the agent message bus used by {@link #elytraFleetCoordination}
     */
    public final Setting<String> elytraFleetBusUrl = new Setting<>("http://127.0.0.1:3877");

    /**
     * Minimum XZ separation in blocks between our takeoff&harr;destination lane and another
     * bot's recent takeoff lane before {@link #elytraFleetCoordination} holds the takeoff
     */
    public final Setting<Double> elytraFleetLaneSeparation = new Setting<>(24.0);

    /**
     * Estimated blocks of travel per firework rocket, used by the elytra firework economy
     * budgeting (see {@link #elytraRequireFireworkBudget})
     */
    public final Setting<Double> elytraBlocksPerFirework = new Setting<>(55.0);

    /**
     * Safety factor multiplied into the estimated elytra firework need before comparing
     * against the inventory count (see {@link #elytraBlocksPerFirework})
     */
    public final Setting<Double> elytraFireworkSafetyFactor = new Setting<>(1.5);

    /**
     * Refuse elytra takeoff when the inventory doesn't hold enough fireworks to cover the
     * estimated trip need (see {@link #elytraBlocksPerFirework}). When off, a warning is
     * logged instead and the existing mid-flight emergency-land logic still applies.
     */
    public final Setting<Boolean> elytraRequireFireworkBudget = new Setting<>(false);

    /**
     * Nether portal discovery (elytra roadmap item 2b): record the positions of nether portals
     * observed while pathing or elytra flying (see {@code ChunkPacker} and the nether pathfinder
     * chunk packing) into {@code <dimension>-portals.json} in the baritone world folder, so
     * multi-leg trips can detect portal shortcuts (see {@link #elytraUsePortalShortcuts}).
     */
    public final Setting<Boolean> elytraPortalDiscovery = new Setting<>(true);

    /**
     * Nether portal shortcuts (elytra roadmap item 2b): when starting or advancing a multi-leg
     * elytra trip (see {@code .elytra trip}), if a known portal (see {@link #elytraPortalDiscovery})
     * is near the leg's start (within 64 blocks) and its other side (via the /8 coordinate
     * mapping) is near the leg's target, route through it: the portal is inserted as an
     * intermediate trip leg. Opt-in: with the default value the shortcut is only reported in
     * chat and the leg is flown directly.
     */
    public final Setting<Boolean> elytraUsePortalShortcuts = new Setting<>(false);

    /**
     * Sneak when magma blocks are under feet
     */
    public final Setting<Boolean> allowWalkOnMagmaBlocks = new Setting<>(false);

    // =========================================================================
    // Deep Movement Enhancements (Anticheat-Safe Defaults)
    // =========================================================================

    /**
     * Use lateral PD velocity damping in MovementHelper to eliminate block drift and corner wobble.
     */
    public final Setting<Boolean> movementLateralPDControl = new Setting<>(true);

    /**
     * Predict stopping distance from velocity and surface friction and release forward early before stops/turns.
     */
    public final Setting<Boolean> movementBrakePrediction = new Setting<>(true);

    /**
     * Automatically micro-sneak when approaching a drop/lethal edge right before a sharp turn or stop.
     */
    public final Setting<Boolean> movementSneakEdgeLock = new Setting<>(true);

    /**
     * Pre-turn camera yaw ahead of 90-degree corners based on horizontal speed to prevent corner overshoot.
     */
    public final Setting<Boolean> movementCornerPreTurn = new Setting<>(true);

    /**
     * Use next-tick physics edge-crossing prediction for jump timing in parkour and ascend movements.
     */
    public final Setting<Boolean> movementTickExactJump = new Setting<>(true);

    /**
     * Damp residual horizontal overshoot immediately upon landing from a fall or parkour jump.
     */
    public final Setting<Boolean> movementLandingSnap = new Setting<>(true);

    /**
     * Detect circling/stuck orbiting on the same block and trigger re-snap or replan with node penalty.
     */
    public final Setting<Boolean> movementStuckCircleDetector = new Setting<>(true);

    /**
     * Debounce 1-tick opposite input flips (forward/back, left/right) to prevent anticheat-unfriendly jitter.
     */
    public final Setting<Boolean> movementInputDebounce = new Setting<>(true);

    /**
     * Chain vanilla sprint-jumps on long straight flat runs (opt-in for anticheat servers).
     */
    public final Setting<Boolean> movementChainSprintJump = new Setting<>(false);

    /**
     * Chain vanilla sprint-jumps on long unobstructed diagonal runs (opt-in for anticheat servers).
     */
    public final Setting<Boolean> movementDiagonalSprintJump = new Setting<>(false);

    /**
     * Preserve forward momentum across Ascend->Traverse and Descend->Traverse transitions.
     */
    public final Setting<Boolean> movementFlowChaining = new Setting<>(true);

    /**
     * Scale movement costs and execution thresholds by Speed/Slowness/Jump Boost potion effects and attributes.
     */
    public final Setting<Boolean> movementEffectAwareness = new Setting<>(true);

    /**
     * Allow diagonal parkour jumps (2x1, 3x1, 3x2) (opt-in for anticheat servers).
     */
    public final Setting<Boolean> allowDiagonalParkour = new Setting<>(false);

    /**
     * Allow extended 5-block gap parkour when Speed effect or ice run-up makes it physically reachable (opt-in).
     */
    public final Setting<Boolean> allowParkourFiveGap = new Setting<>(false);

    /**
     * Allow descending parkour jumps (-1/-2 Y over 4-5 block gaps) (opt-in for anticheat servers).
     */
    public final Setting<Boolean> allowDescendingParkour = new Setting<>(false);

    /**
     * Allow neo jumps around 1-block wall corners (opt-in for anticheat servers).
     */
    public final Setting<Boolean> allowNeoJump = new Setting<>(false);

    /**
     * Allow ceiling head-hitter sprint-jumps for extra speed/distance (opt-in for anticheat servers).
     */
    public final Setting<Boolean> allowHeadHitterJump = new Setting<>(false);

    /**
     * Use swim-sprint and water-edge exit jumps when traversing water.
     */
    public final Setting<Boolean> allowSwimSprint = new Setting<>(true);

    /**
     * Use soul-sand / magma bubble columns for vertical water travel.
     */
    public final Setting<Boolean> allowBubbleColumnTravel = new Setting<>(true);

    /**
     * Penalize sharp heading changes in A* pathfinding to prefer smoother, lower-overshoot paths.
     */
    public final Setting<Double> movementTurnPenalty = new Setting<>(0.6);

    /**
     * Additional cost penalty for tight-clearance movements (adjacent walls/hazards or narrow ledges).
     */
    public final Setting<Double> movementTightClearancePenalty = new Setting<>(0.4);

    /**
     * Aim ahead along the upcoming path curve instead of snapping to immediate block centers.
     */
    public final Setting<Boolean> movementLookAhead = new Setting<>(true);

    /**
     * Keep camera pitch level during pure movement unless mining, placing, or climbing.
     */
    public final Setting<Boolean> movementDecouplePitch = new Setting<>(true);

    /**
     * Use continuous yaw-error strafe/forward steering instead of hard binary forward/stop gates.
     */
    public final Setting<Boolean> movementContinuousSteering = new Setting<>(true);

    // ---- PS2: locomotion + interaction smoothness (plan S16-S50). Pace follows lookProfile:
    // LEGIT_SMOOTH (default) is the human-like rhythm, FAST keeps the old fixed rates. ----

    /**
     * S16/S17/S20: steer along a smoothed (Catmull-Rom, string-pulled) curve through the next path nodes with a
     * speed-scaled horizontal lookahead instead of aiming at each block center. Never cuts past a node that has
     * a drop, hazard or wall beside it: the curve is clamped to pass within 0.3 blocks of each destination.
     */
    public final Setting<Boolean> movementSplineHeading = new Setting<>(true);

    /**
     * S19: sprint hysteresis. Sprint is released when the heading error passes 28 degrees and only re-engaged
     * once it is back under 18, so sprint doesn't flicker on gentle curves.
     */
    public final Setting<Boolean> movementSprintHysteresis = new Setting<>(true);

    /**
     * S18: speed profile. Let go of sprint a few ticks before a sharp (> 60 degree) turn that is within braking
     * distance, so corners are taken at walking speed rather than with a skid.
     */
    public final Setting<Boolean> movementSpeedProfile = new Setting<>(true);

    /**
     * S34: drift gently sideways around mobs/players standing on the path ahead instead of shoving into them.
     * Only on the ground, and only towards a side with solid, safe floor.
     */
    public final Setting<Boolean> movementCrowdSteer = new Setting<>(true);

    /**
     * S23: open a closed wooden door / fence gate on the next step while still walking up to it, instead of
     * stopping in front of it first.
     */
    public final Setting<Boolean> movementDoorPreOpen = new Setting<>(true);

    /**
     * S36/S38: vary the gap between consecutive block breaks and placements around blockBreakSpeed /
     * rightClickSpeed (LEGIT_SMOOTH +1..+4 ticks, BALANCED +0..+2, FAST unchanged).
     */
    public final Setting<Boolean> interactionRhythm = new Setting<>(true);

    /**
     * S39: switch hotbar slots the way a player does: scroll through neighbouring slots (LEGIT one per tick,
     * BALANCED two) or a number key for far slots. FAST jumps directly.
     */
    public final Setting<Boolean> hotbarScroll = new Setting<>(true);

    /**
     * S43: walk to a comfortable distance (reach - 0.8, at most 3.7 blocks) before opening containers and
     * crafting/smelting stations, rather than opening them from the edge of reach.
     */
    public final Setting<Boolean> containerComfortReach = new Setting<>(true);

    /**
     * S45: select the tool for the next movement's block while finishing the current one, so mining starts the
     * moment you arrive instead of swapping on arrival.
     */
    public final Setting<Boolean> toolPreselect = new Setting<>(true);

    /**
     * S46: minimum ticks sneak stays held once pressed (0 disables); avoids single-tick sneak flicker.
     */
    public final Setting<Integer> sneakMinHoldTicks = new Setting<>(3);

    /**
     * S47: never hold attack and use in the same tick; the one already held wins until it is released.
     */
    public final Setting<Boolean> inputInteractionQueue = new Setting<>(true);

    /**
     * S50: stretch GUI click and break/place pacing by measured ping and server TPS (up to 3x) so actions don't
     * arrive at a lagging server as bursts.
     */
    public final Setting<Boolean> lagAwarePacing = new Setting<>(true);

    /**
     * When a silent (server-side) rotation hands over to a camera rotation (e.g. walking then mining), ease the
     * server rotation over instead of snapping it to the camera in one packet.
     */
    public final Setting<Boolean> lookSilentToCameraBlend = new Setting<>(true);

    /**
     * When true, Baritone pathing/movement look requests that are not block interactions
     * snap the yaw used for walking (and the silent server rotation) to the requested
     * angle immediately (GCD-quantized). Smoothing still applies to combat/hub requests,
     * block mining and placing, idle gaze, and the free-look camera.
     */
    public final Setting<Boolean> pathingSnapMovementYaw = new Setting<>(true);

    /**
     * S24 (limited): while already on a ladder or vine, only correct heading when drifting
     * off the column. Entry and exit still use normal dest-center lock-on.
     */
    public final Setting<Boolean> movementLadderClimbBlend = new Setting<>(true);

    /**
     * S30: after a mid-path cancel, keep the last committed route unless a new path is
     * cheaper by at least {@link #pathCommitHysteresisTicks}. Stops left/right dithering
     * between near-equal alternatives.
     */
    public final Setting<Boolean> pathCommitHysteresis = new Setting<>(true);

    /**
     * S30: minimum improvement in ticks required before replacing a still-valid committed path.
     */
    public final Setting<Double> pathCommitHysteresisTicks = new Setting<>(25.0);

    /**
     * S37: while finishing the current break, start looking at the next block once
     * destroy progress is high. Only runs during mining, not while walking or jumping.
     */
    public final Setting<Boolean> movementBreakLookHandoff = new Setting<>(true);


    /**
     * Re-verify the next N movements every tick for world changes and replan early before hitting an obstacle.
     */
    public final Setting<Integer> movementEarlyStopValidationLookahead = new Setting<>(3);

    /**
     * Remember physical movement failures (e.g. missed parkour) per edge and penalize retrying them.
     */
    public final Setting<Boolean> movementFailureMemory = new Setting<>(true);

    /**
     * Attempt local safe-block recovery or emergency water-bucket/ladder grab when falling off-path.
     */
    public final Setting<Boolean> movementOffPathRecovery = new Setting<>(true);

    /**
     * Adaptive per-movement session cost tuning based on observed success rates and execution times.
     */
    public final Setting<Boolean> movementAdaptiveTuning = new Setting<>(true);

    /**
     * Enable movement debug telemetry logging (trajectory deviation, slip, and stuck diagnostics).
     */
    public final Setting<Boolean> movementDebugTelemetry = new Setting<>(false);

    /**
     * Get Item ({@code #get}, plan A5): items that are never consumed, used as tools or crafted away. Whatever
     * stock of these you have when planning is kept; the planner gathers fresh ones instead.
     */
    public final Setting<List<Item>> getItemProtectItems = new Setting<>(new ArrayList<>(Arrays.asList(
            Items.NETHERITE_PICKAXE, Items.NETHERITE_SWORD, Items.NETHERITE_AXE, Items.NETHERITE_SHOVEL,
            Items.ELYTRA, Items.TOTEM_OF_UNDYING, Items.ENCHANTED_GOLDEN_APPLE, Items.NETHER_STAR,
            Items.SHULKER_BOX, Items.DRAGON_EGG
    )));

    /**
     * Get Item: allowed to place a crafting table / furnace / blast furnace / smoker from the inventory (crafting
     * one first if needed) when none is within {@link #getItemStationSearchRadius}.
     */
    public final Setting<Boolean> getItemPlaceStations = new Setting<>(true);

    /**
     * Get Item: how far (blocks) to look for an existing crafting table / furnace before placing one.
     */
    public final Setting<Integer> getItemStationSearchRadius = new Setting<>(20);

    /**
     * Get Item: fill crafting grids with the recipe book (one server request per batch) when the recipe is known;
     * otherwise, or when off, the grid is filled with individual legal clicks.
     */
    public final Setting<Boolean> getItemUseRecipeBook = new Setting<>(true);

    /**
     * Get Item: maximum prerequisite depth the planner explores (item -> ingredient -> tool -> ...).
     */
    public final Setting<Integer> getItemMaxPlanDepth = new Setting<>(16);

    /**
     * Get Item: ticks between inventory/GUI clicks. -1 derives it from {@link #lookProfile}
     * (LEGIT_SMOOTH ~5 +/- 2, BALANCED ~3 +/- 1, FAST 1); jitter is deterministic per click.
     */
    public final Setting<Integer> getItemClickDelayTicks = new Setting<>(-1);

    /**
     * Get Item: take exactly the planned count from chests (splitting the last stack with a few extra clicks)
     * instead of shift-clicking whole stacks.
     */
    public final Setting<Boolean> getItemExactWithdraw = new Setting<>(true);

    /**
     * Get Item (A26): plans may use a stonecutter (slabs, stairs, walls... one block in, cheaper than crafting).
     */
    public final Setting<Boolean> getItemUseStonecutter = new Setting<>(true);

    /**
     * Get Item (A26): plans may use a smithing table (netherite upgrades; armor trims are not planned).
     */
    public final Setting<Boolean> getItemUseSmithing = new Setting<>(true);

    /**
     * Get Item (A26): plans may cook food on a campfire (no fuel, four at a time, slower per item).
     */
    public final Setting<Boolean> getItemUseCampfire = new Setting<>(true);

    /**
     * Get Item (A27): potion goals ({@code potion:swiftness}, {@code splash_potion:strong_healing}) are brewed in a
     * brewing stand, filling water bottles and fuelling it with blaze powder as needed.
     */
    public final Setting<Boolean> getItemBrewing = new Setting<>(true);

    /**
     * Get Item (A8/A25): enchant goals ({@code diamond_pickaxe@fortune:3}) may use enchanted books on an anvil.
     */
    public final Setting<Boolean> getItemUseAnvil = new Setting<>(true);

    /**
     * Get Item (A8/A25): anvil operations costing this many levels or more are refused (vanilla says "Too
     * Expensive!" at 40).
     */
    public final Setting<Integer> getItemMaxAnvilCost = new Setting<>(39);

    /**
     * Get Item (A8/A25): enchant goals may use an enchanting table (level-30 slot, 3 lapis) when no book route is
     * available.
     */
    public final Setting<Boolean> getItemUseEnchantingTable = new Setting<>(true);

    /**
     * Get Item (A25): how many times a wrong enchanting-table result is cleaned on a grindstone and enchanted again
     * before giving up (each try costs 3 levels and 3 lapis). 0 = never reroll.
     */
    public final Setting<Integer> getItemEnchantRerolls = new Setting<>(3);

    /**
     * Get Item (A31): plans may make bone meal in a composter from spare compostables (seeds, saplings, leaves...).
     */
    public final Setting<Boolean> getItemCompost = new Setting<>(true);

    /**
     * Get Item (A45): walk over nearby experience orbs when an enchanting/anvil step is short of levels.
     */
    public final Setting<Boolean> getItemCollectXp = new Setting<>(true);

    /**
     * Get Item (A45): also pick up nearby experience orbs during any goal, not just when levels are needed.
     */
    public final Setting<Boolean> getItemCollectXpAlways = new Setting<>(false);

    /**
     * Get Item (A43): when the inventory is nearly full and there's no stash chest, place a carried shulker box, put
     * items the plan doesn't need into it and pick it back up. Off by default (it places and breaks a block).
     */
    public final Setting<Boolean> getItemShulkerPack = new Setting<>(false);

    /**
     * Get Item (A43): hotbar tool layout, one entry per hotbar slot 1-9: {@code pickaxe}, {@code axe},
     * {@code shovel}, {@code hoe}, {@code sword}, {@code shears}, {@code food}, {@code blocks} or {@code -} (leave
     * alone). The best matching item is swapped into the slot while idle between steps. Empty = off.
     */
    public final Setting<List<String>> getItemHotbarLayout = new Setting<>(new ArrayList<>());

    /**
     * Get Item (S98): load the recipe dataset and build the recipe graph on a background thread at startup, so the
     * first {@code #get} doesn't stall the game thread.
     */
    public final Setting<Boolean> getItemWarmUp = new Setting<>(true);

    /**
     * S93: time every process tick (p50/p95/p99 per process, see {@code #perf}).
     */
    public final Setting<Boolean> perfTelemetry = new Setting<>(true);

    /**
     * S93: per-process tick budget in milliseconds; a process whose p95 exceeds it is marked degraded.
     */
    public final Setting<Double> perfBudgetMs = new Setting<>(1.0);

    /**
     * S94: degraded processes lower their own quality (Get Item scans fewer chunks for nearby blocks) until they
     * are back under budget.
     */
    public final Setting<Boolean> perfAutoDegrade = new Setting<>(true);

    /**
     * Get Item: prefer natural blocks seen near you when choosing what to mine (e.g. the log type that grows
     * here), by scanning loaded chunk palettes when a plan is made.
     */
    public final Setting<Boolean> getItemPreferNearbyBlocks = new Setting<>(true);

    /**
     * Get Item (A11/A24): take items from your own chests, barrels and shulker boxes when that's cheaper than making
     * them. Containers are remembered when you (or the bot) open them; see {@link #getItemProtectChestNames}.
     */
    public final Setting<Boolean> getItemUseContainers = new Setting<>(true);

    /**
     * Get Item (A24): containers whose custom name contains any of these (case-insensitive) are never opened for
     * withdrawal or deposit and their contents never count as stock. Rename a chest in an anvil to protect it.
     */
    public final Setting<List<String>> getItemProtectChestNames = new Setting<>(new ArrayList<>(Arrays.asList(
            "protect", "private", "keep", "nobot", "no bot", "do not touch"
    )));

    /**
     * Get Item (A24): container positions ("x,y,z") that are never touched, in addition to protected names.
     */
    public final Setting<List<String>> getItemProtectChestPositions = new Setting<>(new ArrayList<>());

    /**
     * Get Item: how far (blocks) a remembered container may be to be used.
     */
    public final Setting<Integer> getItemContainerRadius = new Setting<>(64);

    /**
     * Get Item: allow taking from / stashing into the ender chest (off: the ender chest is protected).
     */
    public final Setting<Boolean> getItemUseEnderChest = new Setting<>(false);

    /**
     * Get Item (A11): when a goal starts, peek into a few nearby containers that were never opened, to learn
     * what they hold. Protected-named ones are closed again untouched.
     */
    public final Setting<Boolean> getItemScanNearbyContainers = new Setting<>(true);

    /**
     * Get Item (A43): when the inventory is too full, stash items the plan doesn't need in a nearby unprotected
     * container (after dropping junk).
     */
    public final Setting<Boolean> getItemStashOverflow = new Setting<>(true);

    /**
     * Get Item (A43): free inventory slots to keep while working.
     */
    public final Setting<Integer> getItemMinFreeSlots = new Setting<>(2);

    /**
     * Get Item (A43): drop {@link #getItemJunkItems} the plan doesn't need when the inventory is too full.
     */
    public final Setting<Boolean> getItemDropJunk = new Setting<>(true);

    /**
     * Get Item (A43): items that may be thrown away when space is needed (never if the plan needs them).
     */
    public final Setting<List<Item>> getItemJunkItems = new Setting<>(new ArrayList<>(Arrays.asList(
            Items.ROTTEN_FLESH, Items.POISONOUS_POTATO, Items.GRANITE, Items.DIORITE, Items.ANDESITE, Items.TUFF,
            Items.COBBLED_DEEPSLATE, Items.NETHERRACK, Items.GRAVEL, Items.DIRT
    )));

    /**
     * Get Item (A44): tools with this many uses left or fewer are not planned with (a replacement is made instead);
     * Mending tools are also spared below 15% so they can be repaired.
     */
    public final Setting<Integer> getItemMinToolDurability = new Setting<>(8);

    // ---- Get Item M3 (A28-A30, A33-A42): world sources the planner may use, weighed by time against
    // mining / crafting / your chests (A37). ----

    /** Get Item (A28): buy from villagers whose trades you (or the bot) have seen, paying with what you have or can get. */
    public final Setting<Boolean> getItemUseTrades = new Setting<>(true);

    /** Get Item (A33/A39): harvest ripe crops on farms seen nearby (only what is ripe; replants via FarmProcess). */
    public enum FarmHoe { Auto, Wooden, Stone, Copper, Iron, Golden, Diamond, Netherite }
    public final Setting<FarmHoe> getItemFarmHoe = new Setting<>(FarmHoe.Auto);
    public final Setting<Boolean> getItemWaitAllCrops = new Setting<>(false);
    public final Setting<Boolean> getItemUseFarms = new Setting<>(true);

    /**
     * Get Item (A36 leftover): before harvesting a known farm, hoe dirt / grass / a dirt path that is already
     * next to water into farmland. Default off so it cannot till unexpected ground. Farm <i>building</i>
     * (placing dirt, water, or fences) is not done.
     */
    public final Setting<Boolean> getItemHoeSoil = new Setting<>(false);

    /** Get Item (A29): fish for cod / salmon / pufferfish / tropical fish (crafts a rod if needed). */
    public final Setting<Boolean> getItemUseFishing = new Setting<>(true);

    /**
     * Get Item (A30): hunt mobs seen nearby for their drops. Baritone only walks there: the kill itself is done by
     * Meteor's Get Item module (it registers a kill handler); without one, hunting is never planned.
     */
    public final Setting<Boolean> getItemUseHunting = new Setting<>(true);

    /** Get Item (A30): also hunt hostile mobs (creepers, endermen, blazes, ...), not just passive animals. */
    public final Setting<Boolean> getItemHuntHostiles = new Setting<>(true);

    /** Get Item (A35): shear sheep for wool and milk cows with a bucket. */
    public final Setting<Boolean> getItemUseAnimals = new Setting<>(true);

    /** Get Item (A34): grow trees from saplings when no wood is around. */
    public final Setting<Boolean> getItemUseTrees = new Setting<>(true);

    /** Get Item (A34): bone meal saplings so they grow at once (otherwise waiting for growth is a last resort). */
    public final Setting<Boolean> getItemTreeBoneMeal = new Setting<>(true);

    /** Get Item (A34): after chopping a grown tree, collect sapling drops and plant one back. */
    public final Setting<Boolean> getItemTreeReplant = new Setting<>(true);

    /**
     * Get Item (A38): your mob farms / collection points, "x,y,z=item|item[@secondsPerItem]" (current dimension),
     * e.g. "120,64,-40=gunpowder|bone|arrow@4". The bot stands there and picks up the drops.
     */
    public final Setting<List<String>> getItemMobFarms = new Setting<>(new ArrayList<>());

    /** Get Item: how far (blocks) remembered villagers / farms may be to be used. */
    public final Setting<Integer> getItemSourceRadius = new Setting<>(96);

    /** Get Item (A41): after harvesting / collecting, put by-products the plan doesn't need into a nearby chest. */
    public final Setting<Boolean> getItemStoreHarvest = new Setting<>(true);

    /**
     * A39: never path so that the player drops onto farmland (a fall onto farmland can trample it to dirt).
     */
    public final Setting<Boolean> avoidTramplingFarmland = new Setting<>(true);

    /**
     * Get Item (A45): eat food from the hotbar/inventory when hungry. Golden apples, chorus fruit, rotten flesh,
     * spider eyes, pufferfish and suspicious stew are never eaten. (Meteor turns this off while its AutoEat runs.)
     */
    public final Setting<Boolean> getItemAutoEat = new Setting<>(true);

    /**
     * Get Item (A45): food level at or below which to eat.
     */
    public final Setting<Integer> getItemMinFood = new Setting<>(6);

    /**
     * Get Item (A45): health below which work pauses until regenerated (eating first when possible).
     */
    public final Setting<Integer> getItemMinHealth = new Setting<>(8);

    /**
     * Get Item (A46): what to do when hostile mobs come close: "flee" (run away, then resume), "pause" (stand
     * still; Meteor's CombatBrain may fight) or "ignore".
     */
    public final Setting<String> getItemHostileAction = new Setting<>("flee");

    /**
     * Get Item (A46): hostile mobs closer than this trigger {@link #getItemHostileAction}.
     */
    public final Setting<Integer> getItemHostileRadius = new Setting<>(8);

    /**
     * Get Item (A45): pause while it's night and the sky is visible.
     */
    public final Setting<Boolean> getItemAvoidNight = new Setting<>(false);

    /**
     * Get Item (A20): remember lava, spawners and mob hotspots and prefer veins/spots away from them.
     */
    public final Setting<Boolean> getItemAvoidHazards = new Setting<>(true);

    /**
     * Get Item (A16): walk over dropped items the plan needs.
     */
    public final Setting<Boolean> getItemPickupDrops = new Setting<>(true);

    /**
     * Get Item (A16): how far to go for a needed dropped item.
     */
    public final Setting<Integer> getItemDropRadius = new Setting<>(12);

    /**
     * Get Item (A15): explore in a spiral (at the best Y for ores) when a needed block isn't known nearby.
     */
    public final Setting<Boolean> getItemExplore = new Setting<>(true);

    /**
     * Get Item (A15): how many exploration waypoints to visit before giving up on a block.
     */
    public final Setting<Integer> getItemExploreMaxWaypoints = new Setting<>(12);

    /**
     * Get Item (decision 9): allow plans that travel to the Nether through a known portal.
     */
    public final Setting<Boolean> getItemAllowNether = new Setting<>(true);

    /**
     * Get Item (decision 9): allow plans that travel to the End through a known end portal.
     */
    public final Setting<Boolean> getItemAllowEnd = new Setting<>(true);

    /**
     * Get Item: after the goal is done in another dimension, go back through the portal used to get there.
     */
    public final Setting<Boolean> getItemReturnHome = new Setting<>(true);

    /**
     * Get Item (A12): break and pick up crafting tables / furnaces the bot placed itself when the goal is done.
     */
    public final Setting<Boolean> getItemPickupStations = new Setting<>(false);

    /**
     * Get Item (A49): stop after this many minutes (0 = no limit).
     */
    public final Setting<Integer> getItemMaxMinutes = new Setting<>(0);

    /**
     * Get Item (A49): stop when this many blocks (horizontally) from where the goal started (0 = no limit).
     */
    public final Setting<Integer> getItemMaxDistance = new Setting<>(0);

    /**
     * Get Item (A49): never go below this Y (-9999 = no limit).
     */
    public final Setting<Integer> getItemMinY = new Setting<>(-9999);

    /**
     * Get Item (A24): blocks that are never mined as a resource and never broken while working.
     */
    public final Setting<List<Block>> getItemProtectBlocks = new Setting<>(new ArrayList<>(Arrays.asList(
            Blocks.CHEST, Blocks.TRAPPED_CHEST, Blocks.BARREL, Blocks.ENDER_CHEST, Blocks.SHULKER_BOX, Blocks.SPAWNER,
            Blocks.BEACON
    )));

    /**
     * Get Item (A50): resume an unfinished goal after reconnecting / rejoining the world.
     */
    public final Setting<Boolean> getItemResume = new Setting<>(true);

    /**
     * Get Item (A47): while you run another Baritone command (#goto, #mine, #follow, #explore, #build, #farm),
     * Get Item waits and continues afterwards instead of fighting over control.
     */
    public final Setting<Boolean> getItemYieldToManual = new Setting<>(true);

    /**
     * Get Item (A19): remember containers, stations, villagers, farms and hazards per world, saved next to the
     * Baritone cache.
     */
    public final Setting<Boolean> getItemKnowledge = new Setting<>(true);

    /**
     * A map of lowercase setting field names to their respective setting
     */
    public final Map<String, Setting<?>> byLowerName;

    /**
     * A list of all settings
     */
    public final List<Setting<?>> allSettings;

    public final Map<Setting<?>, Type> settingTypes;

    public final class Setting<T> {

        public T value;
        public final T defaultValue;
        private String name;
        private boolean javaOnly;

        @SuppressWarnings("unchecked")
        private Setting(T value) {
            if (value == null) {
                throw new IllegalArgumentException("Cannot determine value type class from null");
            }
            this.value = value;
            this.defaultValue = value;
            this.javaOnly = false;
        }

        /**
         * Deprecated! Please use .value directly instead
         *
         * @return the current setting value
         */
        @Deprecated
        public final T get() {
            return value;
        }

        public final String getName() {
            return name;
        }

        public Class<T> getValueClass() {
            // noinspection unchecked
            return (Class<T>) TypeUtils.resolveBaseClass(getType());
        }

        @Override
        public String toString() {
            return SettingsUtil.settingToString(this);
        }

        /**
         * Reset this setting to its default value
         */
        public void reset() {
            value = defaultValue;
        }

        public final Type getType() {
            return settingTypes.get(this);
        }

        /**
         * This should always be the same as whether the setting can be parsed from or serialized to a string; in other
         * words, the only way to modify it is by writing to {@link #value} programatically.
         *
         * @return {@code true} if the setting can not be set or read by the user
         */
        public boolean isJavaOnly() {
            return javaOnly;
        }
    }

    /**
     * Marks a {@link Setting} field as being {@link Setting#isJavaOnly() Java-only}
     */
    @Retention(RetentionPolicy.RUNTIME)
    @Target(ElementType.FIELD)
    private @interface JavaOnly {}

    // here be dragons

    Settings() {
        Field[] temp = getClass().getFields();

        Map<String, Setting<?>> tmpByName = new HashMap<>();
        List<Setting<?>> tmpAll = new ArrayList<>();
        Map<Setting<?>, Type> tmpSettingTypes = new HashMap<>();

        try {
            for (Field field : temp) {
                if (field.getType().equals(Setting.class)) {
                    Setting<?> setting = (Setting<?>) field.get(this);
                    String name = field.getName();
                    setting.name = name;
                    setting.javaOnly = field.isAnnotationPresent(JavaOnly.class);
                    name = name.toLowerCase();
                    if (tmpByName.containsKey(name)) {
                        throw new IllegalStateException("Duplicate setting name");
                    }
                    tmpByName.put(name, setting);
                    tmpAll.add(setting);
                    tmpSettingTypes.put(setting, ((ParameterizedType) field.getGenericType()).getActualTypeArguments()[0]);
                }
            }
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
        byLowerName = Collections.unmodifiableMap(tmpByName);
        allSettings = Collections.unmodifiableList(tmpAll);
        settingTypes = Collections.unmodifiableMap(tmpSettingTypes);
    }

    @SuppressWarnings("unchecked")
    public <T> List<Setting<T>> getAllValuesByType(Class<T> cla$$) {
        List<Setting<T>> result = new ArrayList<>();
        for (Setting<?> setting : allSettings) {
            if (setting.getValueClass().equals(cla$$)) {
                result.add((Setting<T>) setting);
            }
        }
        return result;
    }
}
