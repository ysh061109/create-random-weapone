package com.ysh061109.smith;

import com.mojang.brigadier.CommandDispatcher;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/** 시작할 때(그리고 다시 태어날 때) 휴대용 제작대와 무기 1~2개를 벼릴 만큼의 재료를 줍니다. */
public final class Kit {
	private static final String FLAG = "smith_kit";
	public static final int IRON = 6, STICKS = 4;

	private Kit() {}

	public static boolean hasBench(Player player) {
		for (int i = 0; i < player.getInventory().getContainerSize(); i++)
			if (player.getInventory().getItem(i).is(Registrations.BENCH.get()))
				return true;
		return false;
	}

	public static void give(Player player) {
		if (!hasBench(player))
			Forge.give(player, new ItemStack(Registrations.BENCH.get()));
		Forge.give(player, new ItemStack(Items.IRON_INGOT, IRON));
		Forge.give(player, new ItemStack(Items.STICK, STICKS));
		player.displayClientMessage(Component.translatable("smith.kit"), false);
	}

	@SubscribeEvent
	public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
		Player player = event.getEntity();
		CompoundTag persisted = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
		if (persisted.getBoolean(FLAG))
			return;
		persisted.putBoolean(FLAG, true);
		player.getPersistentData().put(Player.PERSISTED_NBT_TAG, persisted);
		give(player);
	}

	@SubscribeEvent
	public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
		if (!event.isEndConquered())
			give(event.getEntity());
	}

	@SubscribeEvent
	public static void onCommands(RegisterCommandsEvent event) {
		CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();
		dispatcher.register(Commands.literal("smithkit").executes(ctx -> {
			give(ctx.getSource().getPlayerOrException());
			return 1;
		}));
	}
}
