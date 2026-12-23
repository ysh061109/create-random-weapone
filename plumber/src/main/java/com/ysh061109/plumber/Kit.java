package com.ysh061109.plumber;

import com.mojang.brigadier.CommandDispatcher;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/** 처음 들어올 때(그리고 다시 태어날 때) 렌치, 펌프, 파이프, 버너, 탱크를 줍니다. */
public final class Kit {
	private static final String FLAG = "plumber_kit";

	private Kit() {}

	public static void give(Player player) {
		for (String id : new String[] {Tools.WRENCH, Tools.PUMP, Tools.PIPE, Tools.BURNER, Tools.TANK})
			if (!Tools.carries(player, id))
				player.getInventory().add(Ghost.item(id));
		player.displayClientMessage(Component.translatable("plumber.kit"), false);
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
		dispatcher.register(Commands.literal("plumberkit").executes(ctx -> {
			give(ctx.getSource().getPlayerOrException());
			return 1;
		}));
	}
}
