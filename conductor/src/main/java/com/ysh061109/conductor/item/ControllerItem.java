package com.ysh061109.conductor.item;

import com.ysh061109.conductor.rail.Boarding;
import com.ysh061109.conductor.rail.RailLayer;
import com.ysh061109.conductor.rail.TrainSpawner;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * 기차 조종기. 우클릭하면 바라보는 방향으로 레일이 쫘라락 깔리고, 내 기차가 있으면 올라타서 돌진합니다.
 * 웅크리고 우클릭하면 기차에서 내리고 멈춥니다.
 */
public class ControllerItem extends Item {
	public ControllerItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		if (level.isClientSide || !(player instanceof ServerPlayer serverPlayer))
			return InteractionResultHolder.success(player.getItemInHand(hand));
		if (player.isShiftKeyDown() && player.isPassenger()) {
			Boarding.getOff(serverPlayer);
			return InteractionResultHolder.success(player.getItemInHand(hand));
		}
		if (RailLayer.isLaying(serverPlayer) || TrainSpawner.isBuilding(serverPlayer)) {
			serverPlayer.displayClientMessage(Component.translatable("conductor.busy"), true);
			return InteractionResultHolder.fail(player.getItemInHand(hand));
		}
		if (Boarding.hasOwnTrain(serverPlayer)) {
			RailLayer.start(serverPlayer, player.blockPosition().relative(player.getDirection()), player.getDirection(),
				() -> Boarding.boardOwnTrain(serverPlayer));
		} else if (!TrainSpawner.start(serverPlayer, player.getDirection())) {
			serverPlayer.displayClientMessage(Component.translatable("conductor.no_structure"), true);
			return InteractionResultHolder.fail(player.getItemInHand(hand));
		}
		return InteractionResultHolder.success(player.getItemInHand(hand));
	}
}
