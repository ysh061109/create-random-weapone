package com.ysh061109.turret.block;

import org.jetbrains.annotations.Nullable;

import com.ysh061109.turret.Registrations;
import com.ysh061109.turret.TurretKind;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.item.ItemStack;

/**
 * A placed turret. Its 3D model is a set of boxes and tilted parts (see models/block); FACING turns the barrel toward
 * the way the player was looking when it went up. The block entity holds the ammo and does the shooting.
 */
public class TurretBlock extends BaseEntityBlock {
	public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
	/** Covers the plinth and the body; the barrel and crystal spikes stick out past it visually only. */
	private static final VoxelShape SHAPE = Block.box(2, 0, 2, 14, 12, 14);

	private final TurretKind kind;

	public TurretBlock(TurretKind kind) {
		super(BlockBehaviour.Properties.of().strength(3.5F).sound(SoundType.METAL).noOcclusion());
		this.kind = kind;
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.SOUTH));
	}

	public TurretKind kind() {
		return kind;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		return defaultBlockState().setValue(FACING, context.getHorizontalDirection());
	}

	@Override
	public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE;
	}

	@Override
	public RenderShape getRenderShape(BlockState state) {
		return RenderShape.MODEL;
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new TurretBlockEntity(pos, state);
	}

	@Nullable
	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		return level.isClientSide ? null : createTickerHelper(type, Registrations.TURRET_BE.get(), TurretBlockEntity::serverTick);
	}

	/** Ammo is not lost when the turret goes: it drops back out. */
	@Override
	public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
		if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof TurretBlockEntity turret)
			turret.dropAmmo(level, pos);
		super.onRemove(state, level, pos, newState, moved);
	}
}
