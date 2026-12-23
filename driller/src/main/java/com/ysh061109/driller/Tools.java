package com.ysh061109.driller;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.HitResult;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;

import com.ysh061109.driller.net.Network;

/** 쓸 수 있는 조건(손에 렌치, 인벤토리에 드릴·톱)과 우클릭 메뉴. */
public final class Tools {
	public static final String WRENCH = "create:wrench", DRILL = "create:mechanical_drill", SAW = "create:mechanical_saw";
	public static final int HAS_DRILL = 1, HAS_SAW = 2;

	private Tools() {}

	private static boolean is(ItemStack stack, String id) {
		return !stack.isEmpty() && BuiltInRegistries.ITEM.getKey(stack.getItem()).toString().equals(id);
	}

	public static boolean carries(Player player, String id) {
		var inventory = player.getInventory();
		for (int i = 0; i < inventory.getContainerSize(); i++)
			if (is(inventory.getItem(i), id))
				return true;
		return false;
	}

	/** 메뉴에 보일 것. 0이면 메뉴가 없습니다(렌치를 안 들었거나 드릴·톱이 없음). */
	public static int flags(Player player) {
		if (!is(player.getMainHandItem(), WRENCH) || player.isSpectator())
			return 0;
		return (carries(player, DRILL) ? HAS_DRILL : 0) | (carries(player, SAW) ? HAS_SAW : 0);
	}

	/** 렌치 퍼즐 모드가 있고 그 재료를 지녔으면 우클릭은 퍼즐 메뉴의 것입니다. 창 두 개가 겹치지 않게 합니다. */
	private static boolean puzzleTakesClick(Player player) {
		return ModList.get().isLoaded("wrenchpuzzle") && carries(player, "create:gearbox") && carries(player, "create:shaft");
	}

	@SubscribeEvent
	public static void onUse(PlayerInteractEvent.RightClickItem event) {
		if (event.getHand() != InteractionHand.MAIN_HAND || !(event.getEntity() instanceof ServerPlayer player)
			|| puzzleTakesClick(player) || player.pick(player.isCreative() ? 5 : 4.5, 1f, false).getType() != HitResult.Type.MISS)
			return;
		int flags = flags(player);
		if (flags != 0)
			Network.openMenu(player, flags);
	}
}
