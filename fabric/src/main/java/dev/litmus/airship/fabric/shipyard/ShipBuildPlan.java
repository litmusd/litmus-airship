package dev.litmus.airship.fabric.shipyard;

import dev.litmus.airship.fabric.sync.*;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.level.material.FluidState;
import static net.minecraft.core.Direction.*;

/** Preview the complete dry edit against a bounded local copy, without accessing neighboring chunks. */
record ShipBuildPlan(int target, ShipImage image, List<Integer> changed) implements BlockGetter {
    private static final BlockState AIR = Blocks.AIR.defaultBlockState();

    public int getHeight() { return 4; }
    public int getMinBuildHeight() { return 0; }
    public BlockEntity getBlockEntity(BlockPos p) { return null; }
    public FluidState getFluidState(BlockPos p) { return getBlockState(p).getFluidState(); }
    public BlockState getBlockState(BlockPos p) {
        if (p.getX() < -8 || p.getX()>7 || p.getZ() < -8 || p.getZ()>7 || p.getY()<0 || p.getY()>3)
            return AIR;
        return DeckPalette.state(image.get(ShipImage.index(p.getX(),p.getY(),p.getZ())));
    }

    static ShipBuildPlan remove(ShipImage image,int i) { return change(image,i,DeckPalette.state(image.get(i)).getFluidState().createLegacyBlock()); }

    static ShipBuildPlan place(ShipImage image, ShipTarget hit, BlockState material, double localY, Direction facing) {
        if (!DeckPalette.editable(material)) throw new IllegalArgumentException("Unsupported ship material");
        var face = hit.face();
        var block = material.getBlock();
        var clicked = DeckPalette.state(image.get(hit.index()));
        boolean slab = block instanceof SlabBlock;
        if (slab && clicked.is(block)) {
            var type = clicked.getValue(SlabBlock.TYPE);
            if (face==UP && type==SlabType.BOTTOM || face==DOWN && type==SlabType.TOP)
                return change(image,hit.index(),clicked.setValue(SlabBlock.TYPE,SlabType.DOUBLE).setValue(SlabBlock.WATERLOGGED,false));
        }
        int i = hit.adjacent();
        if (i<0) throw new IllegalArgumentException("Outside the 16 × 4 × 16 ship volume");
        var dest = DeckPalette.state(image.get(i));
        boolean top = face==DOWN || face!=UP && localY-ShipTarget.local(i).getY()>.5;
        if (!dest.isAir() && !(dest.getBlock() instanceof LiquidBlock)) {
            if (slab && dest.is(block) && dest.getValue(SlabBlock.TYPE)==(top ? SlabType.BOTTOM : SlabType.TOP))
                return change(image,i,dest.setValue(SlabBlock.TYPE,SlabType.DOUBLE).setValue(SlabBlock.WATERLOGGED,false));
            throw new IllegalArgumentException("Ship cell is occupied");
        }
        var next = material;
        if (block instanceof RotatedPillarBlock)
            next = material.setValue(RotatedPillarBlock.AXIS,face.getAxis());
        else if (slab) next = material.setValue(SlabBlock.TYPE,top ? SlabType.TOP : SlabType.BOTTOM);
        else if (block instanceof StairBlock)
            next = material.setValue(StairBlock.FACING,facing).setValue(StairBlock.HALF,top ? Half.TOP : Half.BOTTOM);
        else if (block instanceof TorchBlock) {
            if (face==DOWN) throw new IllegalArgumentException("Torches need a floor or wall");
            if (face!=UP) next = (block==Blocks.REDSTONE_TORCH ? Blocks.REDSTONE_WALL_TORCH
                    : block==Blocks.SOUL_TORCH ? Blocks.SOUL_WALL_TORCH : Blocks.WALL_TORCH)
                    .defaultBlockState().setValue(WallTorchBlock.FACING,face);
        } else if (block instanceof LanternBlock) {
            if (face!=UP && face!=DOWN) throw new IllegalArgumentException("Place a lantern on a floor or ceiling");
            next = material.setValue(LanternBlock.HANGING,face==DOWN);
        }
        if (dest.is(Blocks.WATER) && next.hasProperty(BlockStateProperties.WATERLOGGED))
            next = next.setValue(BlockStateProperties.WATERLOGGED,true);
        return change(image,i,next);
    }

    static int partner(int index,BlockState state) {
        if (!(state.getBlock() instanceof ChestBlock) || state.getValue(ChestBlock.TYPE)==ChestType.SINGLE) return -1;
        int partner = new ShipTarget(index,ChestBlock.getConnectedDirection(state),0).adjacent();
        if (partner<0) throw new IllegalArgumentException("Double chest exceeds ship bounds");
        return partner;
    }

    static ShipBuildPlan change(ShipImage old,int target,BlockState next) {
        int[] cells = new int[ShipImage.SIZE];
        for (int i=0;i<cells.length;i++) cells[i] = old.get(i);
        var previous = DeckPalette.state(cells[target]);
        if (previous.getBlock() instanceof BedBlock) {
            int mate = new ShipTarget(target,BedBlock.getConnectedDirection(previous),0).adjacent();
            if (mate>=0 && DeckPalette.state(cells[mate]).is(previous.getBlock())) cells[mate] = ShipImage.AIR;
        }
        if (next.getBlock() instanceof BedBlock) {
            int mate = new ShipTarget(target,next.getValue(BedBlock.FACING),0).adjacent();
            if (mate<0 || cells[mate]!=ShipImage.AIR) throw new IllegalArgumentException("A bed needs two clear cells");
            cells[mate] = DeckPalette.index(next.setValue(BedBlock.PART,BedPart.HEAD));
        }
        if (previous.getBlock() instanceof DoublePlantBlock) {
            int mate = target+(previous.getValue(DoublePlantBlock.HALF)==DoubleBlockHalf.UPPER ? -256 : 256);
            if (mate>=0 && mate<cells.length && DeckPalette.state(cells[mate]).is(previous.getBlock())) cells[mate]=ShipImage.AIR;
        }
        if (next.getBlock() instanceof DoublePlantBlock) {
            if (target+256>=cells.length || cells[target+256]!=ShipImage.AIR)
                throw new IllegalArgumentException("A tall plant needs two clear cells");
            cells[target+256] = DeckPalette.index(next.setValue(DoublePlantBlock.HALF,DoubleBlockHalf.UPPER));
        }
        int join = partner(target,next);
        int split = partner(target,previous);
        if (join>=0 || split>=0) {
            int mate = join>=0 ? join : split;
            var other = DeckPalette.state(cells[mate]);
            var half = join>=0 ? next : previous;
            if (!other.is(half.getBlock()) || other.getValue(ChestBlock.FACING)!=half.getValue(ChestBlock.FACING)
                    || partner(mate,other)!=(join>=0 ? -1 : target))
                throw new IllegalArgumentException("Invalid double chest connection");
            var type = join>=0 ? half.getValue(ChestBlock.TYPE).getOpposite() : ChestType.SINGLE;
            cells[mate] = DeckPalette.index(other.setValue(ChestBlock.TYPE,type));
        }
        if (next.getBlock() instanceof AnvilBlock && (target<256
                || !DeckPalette.supportsPlayer(DeckPalette.state(cells[target-256]))))
            throw new IllegalArgumentException("Anvils need a full solid floor on the ship");
        if (target+256<cells.length && DeckPalette.state(cells[target+256]).getBlock() instanceof AnvilBlock
                && !DeckPalette.supportsPlayer(next)) cells[target+256] = ShipImage.AIR;
        if (previous.getBlock() instanceof DoorBlock && next.isAir()) {
            int mate = target + (previous.getValue(DoorBlock.HALF)==DoubleBlockHalf.LOWER ? 256 : -256);
            if (mate>=0 && mate<cells.length && DeckPalette.state(cells[mate]).is(previous.getBlock()))
                cells[mate] = ShipImage.AIR;
        }
        if (next.getBlock() instanceof DoorBlock) {
            if (target+256>=cells.length || cells[target+256]!=ShipImage.AIR)
                throw new IllegalArgumentException("A door needs two clear cells");
            cells[target+256] = DeckPalette.index(next.setValue(DoorBlock.HALF,DoubleBlockHalf.UPPER));
        }
        cells[target] = DeckPalette.index(next);
        var view = new ShipBuildPlan(target,new ShipImage(cells),List.of());
        var origin = ShipTarget.local(target);
        var before = new ShipBuildPlan(target,old,List.of());
        // Resolve dependent blocks before recomputing fence connections.
        for (int i=0;i<cells.length;i++) {
            var state = DeckPalette.state(cells[i]);
            boolean door = state.getBlock() instanceof DoorBlock;
            if (!door && !(state.getBlock() instanceof FaceAttachedHorizontalDirectionalBlock)
                    && !(state.getBlock() instanceof BasePressurePlateBlock)
                    && !(state.getBlock() instanceof DiodeBlock) && !state.is(Blocks.REDSTONE_WIRE)) continue;
            if (door && state.getValue(DoorBlock.HALF)==DoubleBlockHalf.UPPER) continue;
            var pos = ShipTarget.local(i);
            if (origin.distManhattan(pos)>1 || view.hasMount(pos,state)) continue;
            if (i==target) throw new IllegalArgumentException("This block needs sturdy support");
            if (!before.hasMount(pos,state)) continue;
            cells[i] = ShipImage.AIR;
            if (door && i+256<cells.length && DeckPalette.state(cells[i+256]).is(state.getBlock()))
                cells[i+256] = ShipImage.AIR;
        }
        view = new ShipBuildPlan(target,new ShipImage(cells),List.of());
        // Stairs derive their corners from facing and half, independently of other corners.
        for (int pass=0;pass<3;pass++) {
            for (int i=0;i<cells.length;i++) {
                var state = DeckPalette.state(cells[i]);
                var block = state.getBlock();
                if (pass==0 && !(block instanceof StairBlock) || pass==1 && !(block instanceof FenceBlock)
                        || pass==2 && !(block instanceof TorchBlock || block instanceof LanternBlock)) continue;
                var pos = ShipTarget.local(i);
                if (origin.distManhattan(pos)>pass+1) continue;
                if (pass==0) state = state.setValue(StairBlock.SHAPE,view.corner(pos,state));
                if (pass==1) state = view.fence(pos,state);
                if (pass==2 && !view.supported(pos,state)) {
                    if (i==target) throw new IllegalArgumentException("This light needs a sturdy support");
                    if (before.supported(pos,state)) state = AIR;
                }
                cells[i] = DeckPalette.index(state);
            }
            view = new ShipBuildPlan(target,new ShipImage(cells),List.of());
        }
        var changes = new ArrayList<Integer>();
        for (int i=0;i<cells.length;i++) if (cells[i]!=old.get(i)) changes.add(i);
        return new ShipBuildPlan(target,view.image,List.copyOf(changes));
    }

    private boolean hasMount(BlockPos pos, BlockState state) {
        var normal = state.getBlock() instanceof FaceAttachedHorizontalDirectionalBlock ? switch (state.getValue(LeverBlock.FACE)) {
            case FLOOR -> UP;
            case CEILING -> DOWN;
            case WALL -> state.getValue(LeverBlock.FACING);
        } : UP;
        var support = pos.relative(normal.getOpposite());
        if (state.getBlock() instanceof BasePressurePlateBlock
                && getBlockState(support).isFaceSturdy(this,support,UP,SupportType.CENTER)) return true;
        if (state.is(Blocks.REDSTONE_WIRE) && getBlockState(support).is(Blocks.HOPPER)) return true;
        return getBlockState(support).isFaceSturdy(this,support,normal);
    }

    private boolean supported(BlockPos pos,BlockState s) {
        boolean wall = s.getBlock() instanceof WallTorchBlock || s.is(Blocks.REDSTONE_WALL_TORCH);
        var direction = wall ? s.getValue(WallTorchBlock.FACING)
                : s.getBlock() instanceof LanternBlock && s.getValue(LanternBlock.HANGING) ? DOWN : UP;
        var support = pos.relative(direction.getOpposite());
        return getBlockState(support).isFaceSturdy(this,support,direction,wall ? SupportType.FULL : SupportType.CENTER);
    }

    private BlockState fence(BlockPos pos,BlockState state) {
        var fence = (FenceBlock)state.getBlock();
        for (var d : Direction.Plane.HORIZONTAL) {
            var p = pos.relative(d);
            var other = getBlockState(p);
            boolean connects = other.is(fence) || fence.connectsTo(other,
                    other.isFaceSturdy(this,p,d.getOpposite()),d.getOpposite());
            state = state.setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(d),connects);
        }
        return state;
    }

    private StairsShape corner(BlockPos pos,BlockState state) {
        var facing = state.getValue(StairBlock.FACING);
        var half = state.getValue(StairBlock.HALF);
        for (boolean outer : new boolean[]{true,false}) {
            var neighbor = getBlockState(pos.relative(outer ? facing : facing.getOpposite()));
            if (!(neighbor.getBlock() instanceof StairBlock) || neighbor.getValue(StairBlock.HALF)!=half) continue;
            var turn = neighbor.getValue(StairBlock.FACING);
            if (turn.getAxis()==facing.getAxis()) continue;
            var side = getBlockState(pos.relative(outer ? turn.getOpposite() : turn));
            if (side.getBlock() instanceof StairBlock && side.getValue(StairBlock.HALF)==half
                    && side.getValue(StairBlock.FACING)==facing) continue;
            boolean left = turn==facing.getCounterClockWise();
            return outer ? (left ? StairsShape.OUTER_LEFT : StairsShape.OUTER_RIGHT)
                    : (left ? StairsShape.INNER_LEFT : StairsShape.INNER_RIGHT);
        }
        return StairsShape.STRAIGHT;
    }
}
