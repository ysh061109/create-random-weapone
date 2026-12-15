package com.ysh061109.turret.item;

import com.ysh061109.turret.Config;
import com.ysh061109.turret.TurretKind;
import com.ysh061109.turret.Turrets;
import com.ysh061109.turret.block.TurretBlockEntity;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.core.BlockPos;

/**
 * The job's tool. Right-click a block face to install the chosen turret there (one turret item from the inventory),
 * right-click a turret to load it, and Shift + right-click to switch between the gatling and MLRS turret.
 */
public class DeployerItem extends Item {
	public static final String KIND = "Kind";

	public DeployerItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		Player player = context.getPlayer();
		Level level = context.getLevel();
		ItemStack stack = context.getItemInHand();
		if (player == null)
			return InteractionResult.PASS;

		if (player.isShiftKeyDown()) {
			if (!level.isClientSide) {
				TurretKind next = TurretKind.of(stack).next();
				stack.getOrCreateTag().putInt(KIND, next.ordinal());
				player.displayClientMessage(Component.translatable("turret.deployer.selected", next.displayName()), true);
			}
			return InteractionResult.sidedSuccess(level.isClientSide);
		}

		BlockPos clicked = context.getClickedPos();
		if (level.getBlockEntity(clicked) instanceof TurretBlockEntity turret) {
			if (!level.isClientSide) {
				int moved = turret.loadFrom(player);
				player.displayClientMessage(Component.translatable("turret.deployer.loaded", moved, turret.ammo(),
					Config.MAX_AMMO.get()), true);
			}
			return InteractionResult.sidedSuccess(level.isClientSide);
		}

		if (level.isClientSide)
			return InteractionResult.SUCCESS;
		if (!(level instanceof ServerLevel server))
			return InteractionResult.PASS;
		BlockPos target = clicked.relative(context.getClickedFace());
		if (Turrets.place(player, server, target, TurretKind.of(stack)))
			return InteractionResult.CONSUME;
		player.displayClientMessage(Component.translatable("turret.deployer.fail"), true);
		return InteractionResult.FAIL;
	}
}
