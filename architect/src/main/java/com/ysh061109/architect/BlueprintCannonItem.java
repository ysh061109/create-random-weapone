package com.ysh061109.architect;

import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;

/** Hold it, right-click: on the client this opens the blueprint picker; the server just waits for the upload. */
public final class BlueprintCannonItem extends Item {
	public BlueprintCannonItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (hand != InteractionHand.MAIN_HAND)
			return InteractionResultHolder.pass(stack);
		if (level.isClientSide) {
			DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.ysh061109.architect.client.ClientSetup.openPicker());
			return InteractionResultHolder.success(stack);
		}
		int cooldown = Architects.cooldownTicks(player);
		if (cooldown > 0) {
			player.displayClientMessage(
				Component.translatable("architect.cooldown", (cooldown + 19) / 20).withStyle(net.minecraft.ChatFormatting.GRAY), true);
			return InteractionResultHolder.fail(stack);
		}
		if (Architects.job(player) != null) {
			player.displayClientMessage(Component.translatable("architect.busy").withStyle(net.minecraft.ChatFormatting.GRAY), true);
			return InteractionResultHolder.fail(stack);
		}
		return InteractionResultHolder.success(stack);
	}
}
