package neuvillette.machinenet.block;

import com.mojang.serialization.MapCodec;
import java.util.Set;
import java.util.function.UnaryOperator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class NetworkCableBlock extends PipeBlock {
    public static final MapCodec<NetworkCableBlock> CODEC = simpleCodec(NetworkCableBlock::new);

    public NetworkCableBlock(BlockBehaviour.Properties properties) {
        super(2.0F / 16.0F, properties);
        BlockState disconnected = stateDefinition.any()
                .setValue(NORTH, false).setValue(SOUTH, false)
                .setValue(EAST, false).setValue(WEST, false)
                .setValue(UP, false).setValue(DOWN, false);
        registerDefaultState(disconnected);

        // Only straight runs omit the wider connector in the multipart model.
        Set<BlockState> straight = Set.of(
                disconnected.setValue(NORTH, true).setValue(SOUTH, true),
                disconnected.setValue(EAST, true).setValue(WEST, true),
                disconnected.setValue(UP, true).setValue(DOWN, true));
        VoxelShape connector = Block.box(5, 5, 5, 11, 11, 11);
        for (BlockState state : stateDefinition.getPossibleStates()) {
            if (!straight.contains(state)) {
                int index = getAABBIndex(state);
                shapeByIndex[index] = Shapes.or(shapeByIndex[index], connector);
            }
        }
    }

    @Override
    protected MapCodec<NetworkCableBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(NORTH, EAST, SOUTH, WEST, UP, DOWN);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return Block.updateFromNeighbourShapes(defaultBlockState(), context.getLevel(), context.getClickedPos());
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbor,
                                     LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        return state.setValue(PROPERTY_BY_DIRECTION.get(direction), neighbor.is(this));
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return transformConnections(state, rotation::rotate);
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return transformConnections(state, mirror::mirror);
    }

    private static BlockState transformConnections(BlockState state, UnaryOperator<Direction> transform) {
        BlockState result = state;
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            result = result.setValue(PROPERTY_BY_DIRECTION.get(transform.apply(direction)),
                    state.getValue(PROPERTY_BY_DIRECTION.get(direction)));
        }
        return result;
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return true;
    }
}
