package com.ysh061109.conductor.item;

import com.ysh061109.conductor.rail.Boarding;
import com.ysh061109.conductor.rail.RailFeeder;
import com.ysh061109.conductor.rail.RailLayer;
import com.ysh061109.conductor.rail.TrainSpawner;
import com.ysh061109.conductor.rail.TrainType;

import java.util.List;

import javax.annotation.Nullable;

import net.minecraft.world.item.TooltipFlag;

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
 * 기차에 타 있을 때 웅크리고 우클릭하면 내려서 멈추고, 타 있지 않을 때 웅크리고 우클릭하면 놓을 기차 종류가 바뀝니다.
 */
public class ControllerItem extends Item {
	public ControllerItem(Properties properties) {
		super(properties);
	}

	public static TrainType selected(ItemStack stack) {
		return TrainType.byOrdinal(stack.hasTag() ? stack.getTag().getInt("Train") : 0);
	}

	@Override
	public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
		tooltip.add(Component.translatable("conductor.selected", Component.translatable(selected(stack).translationKey())));
		tooltip.add(Component.translatable("conductor.tip"));
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		if (level.isClientSide || !(player instanceof ServerPlayer serverPlayer))
			return InteractionResultHolder.success(player.getItemInHand(hand));
		if (player.isShiftKeyDown() && player.isPassenger()) {
			Boarding.getOff(serverPlayer);
			return InteractionResultHolder.success(player.getItemInHand(hand));
		}
		ItemStack stack = player.getItemInHand(hand);
		if (player.isShiftKeyDown()) {
			TrainType next = selected(stack).next();
			stack.getOrCreateTag().putInt("Train", next.ordinal());
			serverPlayer.displayClientMessage(Component.translatable("conductor.selected", Component.translatable(next.translationKey())), true);
			return InteractionResultHolder.success(stack);
		}
		if (player.isPassenger())
			return InteractionResultHolder.success(stack); // 이미 타고 있으면 조종은 Create 조종 화면에서 합니다
		if (RailLayer.isLaying(serverPlayer) || RailFeeder.isFeeding(serverPlayer.getUUID()) && !serverPlayer.isPassenger() || TrainSpawner.isBuilding(serverPlayer)) {
			serverPlayer.displayClientMessage(Component.translatable("conductor.busy"), true);
			return InteractionResultHolder.fail(player.getItemInHand(hand));
		}
		if (Boarding.hasOwnTrain(serverPlayer)) {
			TrainType own = TrainSpawner.OWN_TYPE.getOrDefault(player.getUUID(), selected(stack));
			var line = TrainSpawner.OWN_LINE.get(player.getUUID());
			if (com.ysh061109.conductor.Config.RAIL_MODE.get() == com.ysh061109.conductor.Config.RailMode.AHEAD && line != null) {
				RailFeeder.start(serverPlayer, line.origin(), line.dir(), own);
				Boarding.boardOwnTrain(serverPlayer);
				return InteractionResultHolder.success(stack);
			}
			RailLayer.start(serverPlayer, player.blockPosition().relative(player.getDirection()), player.getDirection(), own,
				() -> Boarding.boardOwnTrain(serverPlayer));
		} else if (!TrainSpawner.start(serverPlayer, player.getDirection(), selected(stack))) {
			serverPlayer.displayClientMessage(Component.translatable("conductor.no_structure"), true);
			return InteractionResultHolder.fail(player.getItemInHand(hand));
		}
		return InteractionResultHolder.success(player.getItemInHand(hand));
	}
}
