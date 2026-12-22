package com.ysh061109.driller;

import com.mojang.brigadier.CommandDispatcher;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/** 처음 들어올 때(그리고 다시 태어날 때) 드릴과 톱을 줍니다. */
public final class Kit {
	private static final String FLAG = "driller_kit";

	private Kit() {}

	public static boolean has(Player player, net.minecraft.world.item.Item item) {
		var inv = player.getInventory();
		for (int i = 0; i < inv.getContainerSize(); i++)
			if (inv.getItem(i).is(item))
				return true;
		return false;
	}

	public static void give(Player player) {
		if (!has(player, Registrations.DRILL.get()))
			player.getInventory().add(new ItemStack(Registrations.DRILL.get()));
		if (!has(player, Registrations.SAW.get()))
			player.getInventory().add(new ItemStack(Registrations.SAW.get()));
		player.displayClientMessage(Component.translatable("driller.kit"), false);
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
		dispatcher.register(Commands.literal("drillerkit").executes(ctx -> {
			give(ctx.getSource().getPlayerOrException());
			return 1;
		}));
	}
}
