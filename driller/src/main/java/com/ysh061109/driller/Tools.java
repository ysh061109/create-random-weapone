package com.ysh061109.driller;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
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
import net.minecraftforge.fml.ModList;

/**
 * 창 없이 우클릭 한 번으로 발동합니다. 모든 스킬은 렌치를 지녀야 합니다.
 * 드릴을 들면 돌진(웅크리면 평탄화), 톱을 들면 벌목 톱(웅크리면 회전 톱), 렌치를 들고 톱을 지니면 톱날 바닥.
 */
public final class Tools {
	public static final String WRENCH = "create:wrench", DRILL = "create:mechanical_drill", SAW = "create:mechanical_saw";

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
		if (player.isSpectator() || !is(player.getMainHandItem(), skill.held))
			return false;
		if (skill == Skill.FLOOR)
			return carries(player, SAW) && !puzzleTakesClick(player);
		return carries(player, WRENCH);
	}

	/** 우클릭하면 나갈 스킬, 없으면 null. */
	public static Skill skillFor(Player player) {
		for (Skill skill : Skill.values())
			if (skill != Skill.FARM && skill.sneak == player.isShiftKeyDown() && ready(player, skill))
				return skill;
		return null;
	}

	/** 렌치 퍼즐 모드가 있고 그 재료를 지녔으면 렌치 우클릭은 퍼즐의 것입니다. */
	private static boolean puzzleTakesClick(Player player) {
		return ModList.get().isLoaded("wrenchpuzzle") && carries(player, "create:gearbox") && carries(player, "create:shaft");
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

	/** 땅을 보고 눌러도 바로 나갑니다(드릴·톱이 설치되지 않음). 상자·문·레버와 렌치로 만지는 Create 블록은 그대로 둡니다. */
	@SubscribeEvent
	public static void onUseBlock(PlayerInteractEvent.RightClickBlock event) {
		if (event.getHand() != InteractionHand.MAIN_HAND)
			return;
		BlockState state = event.getLevel().getBlockState(event.getPos());
		// 톱으로 나무(원목·묘목)를 누르면 벌목 톱 대신 나무 공장
		boolean tree = (state.is(BlockTags.LOGS) || state.is(BlockTags.SAPLINGS)) && ready(event.getEntity(), Skill.FARM);
		Skill skill = tree ? Skill.FARM : skillFor(event.getEntity());
		if (skill == null)
			return;
		var block = state.getBlock();
		if (state.hasBlockEntity() || block instanceof DoorBlock || block instanceof TrapDoorBlock || block instanceof LeverBlock
			|| block instanceof ButtonBlock || block instanceof FenceGateBlock
			|| skill == Skill.FLOOR && BuiltInRegistries.BLOCK.getKey(block).getNamespace().equals("create"))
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
