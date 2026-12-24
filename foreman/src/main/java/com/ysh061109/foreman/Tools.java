package com.ysh061109.foreman;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/** 창 없이 우클릭 한 번으로 발동합니다. 모든 스킬은 렌치를 지녀야 합니다. */
public final class Tools {
	public static final String WRENCH = "create:wrench", GRIP = "create:extendo_grip", PRESS = "create:mechanical_press",
		BELT = "create:belt_connector", WHEEL = "create:crushing_wheel", EJECTOR = "create:weighted_ejector";

	private Tools() {}

	public static boolean is(ItemStack stack, String id) {
		return !stack.isEmpty() && BuiltInRegistries.ITEM.getKey(stack.getItem()).toString().equals(id);
	}

	public static boolean carries(Player player, String id) {
		var inventory = player.getInventory();
		for (int i = 0; i < inventory.getContainerSize(); i++)
			if (is(inventory.getItem(i), id))
				return true;
		return false;
	}

	/** 지금 손에 든 것으로 이 스킬을 쓸 수 있는지(웅크림은 보지 않음). HUD에도 씁니다. */
	public static boolean ready(Player player, Skill skill) {
		return !player.isSpectator() && is(player.getMainHandItem(), skill.held) && carries(player, WRENCH);
	}

	/** 우클릭하면 나갈 스킬, 없으면 null. 웅크리고 누르면 부품을 그냥 설치합니다(컨베이어는 거꾸로 흐름). */
	public static Skill skillFor(Player player) {
		for (Skill skill : Skill.values())
			if (ready(player, skill) && (!player.isShiftKeyDown() || skill == Skill.BELT || skill == Skill.GRIP))
				return skill;
		return null;
	}

	@SubscribeEvent
	public static void onUseItem(PlayerInteractEvent.RightClickItem event) {
		Skill skill = event.getHand() == InteractionHand.MAIN_HAND ? skillFor(event.getEntity()) : null;
		if (skill == null)
			return;
		fire(event.getEntity(), skill);
		event.setCancellationResult(InteractionResult.SUCCESS);
		event.setCanceled(true);
	}

	/** 땅을 보고 눌러도 바로 나갑니다(부품이 설치되지 않음). 상자·문·레버 같은 블록은 그대로 둡니다. */
	@SubscribeEvent
	public static void onUseBlock(PlayerInteractEvent.RightClickBlock event) {
		Skill skill = event.getHand() == InteractionHand.MAIN_HAND ? skillFor(event.getEntity()) : null;
		if (skill == null)
			return;
		BlockState state = event.getLevel().getBlockState(event.getPos());
		var block = state.getBlock();
		if (state.hasBlockEntity() || block instanceof DoorBlock || block instanceof TrapDoorBlock || block instanceof LeverBlock
			|| block instanceof ButtonBlock || block instanceof FenceGateBlock)
			return;
		fire(event.getEntity(), skill);
		event.setCancellationResult(InteractionResult.SUCCESS);
		event.setCanceled(true);
	}

	private static void fire(Player player, Skill skill) {
		if (player instanceof ServerPlayer server)
			Skills.use(server, skill);
	}
}
