package neuvillette.machinenet.block;

import com.mojang.serialization.MapCodec;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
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
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class NetworkSwitchBlock extends NetworkDeviceBlock {
    public static final MapCodec<NetworkSwitchBlock> CODEC = simpleCodec(NetworkSwitchBlock::new);
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    private static final VoxelShape NORTH_SOUTH = Block.box(0, 0, 1, 16, 9, 15);
    private static final VoxelShape EAST_WEST = Block.box(1, 0, 0, 15, 9, 16);
    // 底部接头已包含在机身的碰撞箱内。
    private static final Map<BooleanProperty, VoxelShape> CONNECTORS = Map.of(
            PipeBlock.NORTH, Block.box(6, 6, 0, 10, 10, 2),
            PipeBlock.EAST, Block.box(14, 6, 6, 16, 10, 10),
            PipeBlock.SOUTH, Block.box(6, 6, 14, 10, 10, 16),
            PipeBlock.WEST, Block.box(0, 6, 6, 2, 10, 10),
            PipeBlock.UP, Block.box(6, 9, 6, 10, 16, 10));
    private final Map<BlockState, VoxelShape> shapes;

    public NetworkSwitchBlock(BlockBehaviour.Properties properties) {
        super(properties);
        BlockState state = stateDefinition.any().setValue(FACING, Direction.NORTH);
        for (BooleanProperty property : PipeBlock.PROPERTY_BY_DIRECTION.values()) {
            state = state.setValue(property, false);
        }
        registerDefaultState(state);
        shapes = getShapeForEachState(NetworkSwitchBlock::makeShape);
    }

    @Override
    protected MapCodec<NetworkSwitchBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
        PipeBlock.PROPERTY_BY_DIRECTION.values().forEach(builder::add);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
        return Block.updateFromNeighbourShapes(state, context.getLevel(), context.getClickedPos());
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbor,
                                     LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        boolean connected = neighbor.getBlock() instanceof NetworkCableBlock;
        return state.setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(direction), connected);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        BlockState updated = Block.updateFromNeighbourShapes(state, level, pos);
        if (updated != state) {
            level.setBlock(pos, updated, Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return NetworkCableBlock.transformConnections(state, rotation::rotate)
                .setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return NetworkCableBlock.transformConnections(state, mirror::mirror)
                .setValue(FACING, mirror.mirror(state.getValue(FACING)));
    }

    private static VoxelShape makeShape(BlockState state) {
        VoxelShape shape = state.getValue(FACING).getAxis() == Direction.Axis.Z ? NORTH_SOUTH : EAST_WEST;
        for (var connector : CONNECTORS.entrySet()) {
            if (state.getValue(connector.getKey())) {
                shape = Shapes.or(shape, connector.getValue());
            }
        }
        return shape;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shapes.get(state);
    }
}
