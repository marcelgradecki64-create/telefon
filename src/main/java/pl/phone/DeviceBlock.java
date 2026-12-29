package pl.phone;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public class DeviceBlock extends Block {
    private final int device;

    public DeviceBlock(int device, BlockBehaviour.Properties properties) {
        super(properties);
        this.device = device;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BlockStateProperties.HORIZONTAL_FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING,
                context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (device < 0) return Block.box(0, 0, 0, 16, 2, 16);
        return Block.box(1, 0, 1, 15, 15, 15);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (device == -1 && player.getMainHandItem().isEmpty()) {
            if (level.isClientSide()) PhoneMod.cableInfo.accept(hasPc(level, pos));
            return InteractionResult.SUCCESS;
        }
        if (device < 0) return InteractionResult.PASS;
        if (level.isClientSide()) {
            if (device == 4 && !hasPc(level, pos)) PhoneMod.noPc.run();
            else PhoneMod.openDevice.accept(device);
        }
        return InteractionResult.SUCCESS;
    }

    /** Szuka komputera obok monitora albo na końcu łańcucha kabli (maks. 64). */
    private static boolean hasPc(Level level, BlockPos start) {
        var queue = new java.util.ArrayDeque<BlockPos>();
        var seen = new java.util.HashSet<BlockPos>();
        queue.add(start);
        seen.add(start);
        while (!queue.isEmpty() && seen.size() < 200) {
            BlockPos at = queue.poll();
            for (var dir : net.minecraft.core.Direction.values()) {
                BlockPos next = at.relative(dir);
                if (!seen.add(next)) continue;
                if (level.getBlockState(next).getBlock() instanceof DeviceBlock other) {
                    if (other.device == 3) return true;
                    if (other.device == -1) queue.add(next);
                }
            }
        }
        return false;
    }
}
