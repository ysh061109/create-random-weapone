package com.ysh061109.turret.block;

import org.jetbrains.annotations.Nullable;

import com.ysh061109.turret.Registrations;
import com.ysh061109.turret.TurretKind;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

/** A placed turret. The block itself does nothing; its block entity holds the ammo and does the shooting. */
public class TurretBlock extends BaseEntityBlock {
	private final TurretKind kind;

	public TurretBlock(TurretKind kind) {
		super(BlockBehaviour.Properties.of().strength(3.5F).sound(SoundType.METAL));
		this.kind = kind;
	}

	public TurretKind kind() {
		return kind;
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
