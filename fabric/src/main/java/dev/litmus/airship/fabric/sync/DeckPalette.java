package dev.litmus.airship.fabric.sync;

import net.minecraft.world.level.block.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Items;
import net.minecraft.core.Direction;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.*;
import net.minecraft.world.level.block.state.BlockState;

import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import java.util.*;

/** Shared mapping for fixture states in the development protocol. */
public final class DeckPalette {
    private DeckPalette() {}

    private static final BlockState DOOR = Blocks.OAK_DOOR.defaultBlockState()
            .setValue(HORIZONTAL_FACING, Direction.NORTH).setValue(OPEN, true);
    private static final BlockState FENCE = Blocks.OAK_FENCE.defaultBlockState();

    private static final List<BlockState> STATES = List.of(
            Blocks.STONE.defaultBlockState(),
            Blocks.YELLOW_CONCRETE.defaultBlockState(),
            Blocks.RED_CONCRETE.defaultBlockState(),
            Blocks.BLUE_CONCRETE.defaultBlockState(),
            Blocks.AIR.defaultBlockState(),
            Blocks.GOLD_BLOCK.defaultBlockState(),
            Blocks.REDSTONE_BLOCK.defaultBlockState(),
            Blocks.REDSTONE_LAMP.defaultBlockState().setValue(LIT, false),
            Blocks.REDSTONE_LAMP.defaultBlockState().setValue(LIT, true),
            Blocks.PISTON.defaultBlockState().setValue(FACING, Direction.EAST).setValue(EXTENDED, false),
            Blocks.PISTON.defaultBlockState().setValue(FACING, Direction.EAST).setValue(EXTENDED, true),
            Blocks.PISTON_HEAD.defaultBlockState().setValue(FACING, Direction.EAST),
            DOOR.setValue(DOUBLE_BLOCK_HALF, DoubleBlockHalf.LOWER),
            DOOR.setValue(DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER),
            Blocks.STONE_STAIRS.defaultBlockState().setValue(HORIZONTAL_FACING, Direction.SOUTH),
            FENCE.setValue(EAST, true),
            FENCE.setValue(EAST, true).setValue(WEST, true),
            FENCE.setValue(WEST, true));

    public static boolean supportsPlayer(BlockState state) {
        return state.isCollisionShapeFullBlock(net.minecraft.world.level.EmptyBlockGetter.INSTANCE,
                net.minecraft.core.BlockPos.ZERO);
    }

    // Keep the original fixture codes stable. The remaining byte codes stay reserved.
    private static final int FIRST = 256;
    private static final List<BlockState> EXTRA_STATES = BuiltInRegistries.BLOCK.stream()
            .filter(block -> BuiltInRegistries.BLOCK.getKey(block).getNamespace().equals("minecraft"))
            .flatMap(block -> block.getStateDefinition().getPossibleStates().stream())
            .filter(state -> !STATES.contains(state))
            .sorted(Comparator.comparing(BlockState::toString))
            .toList();
    private static final Map<BlockState,Integer> CODES = codes();

    private static Map<BlockState,Integer> codes() {
        if (FIRST+EXTRA_STATES.size()>65536) throw new IllegalStateException("Ship palette overflow");
        var map = new IdentityHashMap<BlockState,Integer>();
        for (int i=0;i<STATES.size();i++) map.put(STATES.get(i),i);
        for (int i=0;i<EXTRA_STATES.size();i++) map.put(EXTRA_STATES.get(i),FIRST+i);
        return Collections.unmodifiableMap(map);
    }

    public static boolean tool(net.minecraft.world.item.ItemStack stack) {
        return stack.getItem() instanceof net.minecraft.world.item.MinecartItem || stack.is(Items.FLINT_AND_STEEL) || stack.is(Items.FIRE_CHARGE) || stack.is(Items.BUCKET) || stack.is(Items.WATER_BUCKET) || stack.is(Items.LAVA_BUCKET);
    }

    public static boolean usable(BlockState state) {
        return state.is(Blocks.TNT) || state.getBlock() instanceof DoorBlock || state.is(Blocks.LEVER) || state.is(Blocks.CRAFTING_TABLE)
                || state.getBlock() instanceof SignBlock
                || state.is(Blocks.BEACON) || state.is(Blocks.SUSPICIOUS_SAND)
                || state.is(Blocks.LECTERN) || state.is(Blocks.CHISELED_BOOKSHELF) || state.is(Blocks.JUKEBOX)
                || state.getBlock() instanceof CampfireBlock || state.is(Blocks.BELL)
                || state.is(Blocks.DAYLIGHT_DETECTOR) || state.is(Blocks.DECORATED_POT)
                || state.getBlock() instanceof ShulkerBoxBlock || state.is(Blocks.ENDER_CHEST)
                || state.is(Blocks.GRINDSTONE) || state.is(Blocks.LOOM) || state.is(Blocks.CARTOGRAPHY_TABLE)
                || state.is(Blocks.STONECUTTER) || state.is(Blocks.ENCHANTING_TABLE)
                || state.getBlock() instanceof TrapDoorBlock || state.getBlock() instanceof FenceGateBlock
                || state.getBlock() instanceof AbstractCauldronBlock || state.getBlock() instanceof CakeBlock
                || state.getBlock() instanceof CandleBlock || state.getBlock() instanceof CandleCakeBlock
                || state.getBlock() instanceof FlowerPotBlock || state.is(Blocks.COMPOSTER)
                || state.is(Blocks.NOTE_BLOCK) || state.is(Blocks.SWEET_BERRY_BUSH)
                || state.getBlock() instanceof ButtonBlock || state.getBlock() instanceof DiodeBlock
                || state.is(Blocks.REDSTONE_WIRE) || state.getBlock() instanceof DispenserBlock
                || state.is(Blocks.BARREL) || state.is(Blocks.HOPPER) || state.is(Blocks.BREWING_STAND)
                || state.getBlock() instanceof AbstractFurnaceBlock || state.is(Blocks.SMITHING_TABLE)
                || state.getBlock() instanceof AnvilBlock
                || state.getBlock() instanceof ChestBlock;
    }

    private static boolean buildingState(BlockState state) {
        var block = state.getBlock();
        if (block instanceof BaseRailBlock || state.is(Blocks.PISTON) || state.is(Blocks.STICKY_PISTON) || state.is(Blocks.SLIME_BLOCK)
                || state.is(Blocks.HONEY_BLOCK) || usable(state) || block instanceof BasePressurePlateBlock
                || state.is(Blocks.REDSTONE_BLOCK) || state.is(Blocks.REDSTONE_LAMP) || state.is(Blocks.OBSERVER)
                || state.is(Blocks.REDSTONE_TORCH) || state.is(Blocks.REDSTONE_WALL_TORCH)) return true;
        if (state.is(Blocks.TRIPWIRE) || state.is(Blocks.TRIPWIRE_HOOK) || state.is(Blocks.SPONGE)
                || state.is(Blocks.TURTLE_EGG) || state.is(Blocks.FROGSPAWN) || state.is(Blocks.POWDER_SNOW)) return true;
        if (block instanceof AbstractBannerBlock || block instanceof AbstractSkullBlock) return true;
        if (state.is(Blocks.CONDUIT) || state.is(Blocks.SCULK_SENSOR) || state.is(Blocks.SCULK_SHRIEKER)
                || state.is(Blocks.SCULK_CATALYST) || block instanceof InfestedBlock) return true;
        if (block instanceof BedBlock || block instanceof TallGrassBlock) return true;
        if (state.hasBlockEntity() || block.asItem()==Items.AIR
                || state.getDestroySpeed(net.minecraft.world.level.EmptyBlockGetter.INSTANCE,
                        net.minecraft.core.BlockPos.ZERO)<0) return false;
        if (block instanceof DoublePlantBlock || block instanceof StemBlock
                || block instanceof SaplingBlock || block instanceof MushroomBlock || block instanceof FungusBlock
                || block instanceof VineBlock || block instanceof GrowingPlantBlock || block instanceof BambooStalkBlock
                || block instanceof ChorusPlantBlock || block instanceof ChorusFlowerBlock || block instanceof PinkPetalsBlock
                || block instanceof GlowLichenBlock || block instanceof SeagrassBlock || block instanceof SporeBlossomBlock
                || block instanceof BigDripleafBlock || block instanceof ScaffoldingBlock || block instanceof SculkVeinBlock
                || block instanceof PointedDripstoneBlock || block instanceof CarvedPumpkinBlock) return true;
        if (block instanceof SandBlock || block instanceof GravelBlock || block instanceof ConcretePowderBlock) return true;
        if (block instanceof IronBarsBlock || block instanceof WallBlock || block instanceof CarpetBlock
                || block instanceof GlazedTerracottaBlock || block instanceof DropExperienceBlock
                || block instanceof WeatheringCopperFullBlock || block instanceof LeavesBlock
                || block instanceof AmethystBlock || block instanceof AmethystClusterBlock
                || block instanceof CropBlock || block instanceof FlowerBlock || block instanceof RootsBlock
                || block instanceof HugeMushroomBlock || block instanceof RedStoneOreBlock
                || block instanceof BaseCoralPlantBlock || block instanceof BaseCoralFanBlock
                || block instanceof CoralBlock || block instanceof IceBlock || block instanceof HalfTransparentBlock
                || block instanceof SnowyDirtBlock || block instanceof PumpkinBlock || block instanceof NyliumBlock
                || block instanceof AzaleaBlock || block instanceof CoralPlantBlock) return true;
        if (state.is(Blocks.LADDER) || state.is(Blocks.CRYING_OBSIDIAN) || state.is(Blocks.NETHERRACK)
                || state.is(Blocks.WET_SPONGE) || state.is(Blocks.MELON) || state.is(Blocks.MOSS_BLOCK)
                || state.is(Blocks.SOUL_SAND) || state.is(Blocks.MUD) || state.is(Blocks.MANGROVE_ROOTS)
                || state.is(Blocks.ROOTED_DIRT) || state.is(Blocks.FLETCHING_TABLE) || state.is(Blocks.END_ROD)
                || state.is(Blocks.LIGHTNING_ROD) || state.is(Blocks.TARGET) || state.is(Blocks.SCULK)
                || state.is(Blocks.SNOW) || state.is(Blocks.FARMLAND) || state.is(Blocks.DIRT_PATH)
                || state.is(Blocks.NETHER_WART) || state.is(Blocks.COCOA) || state.is(Blocks.DEAD_BUSH)
                || state.is(Blocks.SUGAR_CANE) || state.is(Blocks.SPORE_BLOSSOM) || state.is(Blocks.HANGING_ROOTS)
                || state.is(Blocks.NETHER_SPROUTS) || state.is(Blocks.LILY_PAD) || state.is(Blocks.SEA_PICKLE)
                || state.is(Blocks.CACTUS) || state.is(Blocks.MAGMA_BLOCK) || state.is(Blocks.COBWEB)) return true;
        if (block.getClass()==Block.class)
            return state.getProperties().isEmpty() && supportsPlayer(state);
        return block instanceof RotatedPillarBlock || block instanceof AbstractGlassBlock
                || block instanceof StairBlock || block instanceof SlabBlock || block instanceof FenceBlock
                || block instanceof LanternBlock || block.getClass()==TorchBlock.class
                || block.getClass()==WallTorchBlock.class;
    }

    public static boolean capturable(BlockState state) {
        Integer code = CODES.get(state);
        return code!=null && (code<FIRST || state.getBlock() instanceof BaseCoralWallFanBlock
                || state.getBlock() instanceof BushBlock || state.getBlock() instanceof GrowingPlantBlock
                || state.is(Blocks.BAMBOO_SAPLING) || state.is(Blocks.BIG_DRIPLEAF_STEM)
                || state.is(Blocks.ATTACHED_PUMPKIN_STEM) || state.is(Blocks.ATTACHED_MELON_STEM)
                || state.getBlock() instanceof BaseFireBlock || state.getBlock() instanceof LiquidBlock || state.is(Blocks.PISTON_HEAD) || buildingState(state));
    }

    public static boolean editable(BlockState state) {
        return CODES.containsKey(state) && buildingState(state);
    }

    static boolean extended(int index) {
        return index>=FIRST && index-FIRST<EXTRA_STATES.size();
    }

    public static BlockState state(int index) {
        if (extended(index)) return EXTRA_STATES.get(index-FIRST);
        return STATES.get(index);
    }

    public static int index(BlockState state) {
        var index = CODES.get(state);
        if (index==null) throw new IllegalStateException("Deck contains an unsupported block");
        return index;
    }
}
