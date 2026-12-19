package com.ysh061109.smith.item;

import java.util.List;

import com.ysh061109.smith.Forge;
import com.ysh061109.smith.Weapon;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/** 휴대용 제작대: 우클릭으로 고른 무기를 벼리고, 웅크리고 우클릭하면 만들 무기를 바꿉니다. */
public class BenchItem extends Item {
	public static final int COOLDOWN = 30;
	private static final String PICK = "Pick";

	public BenchItem(Properties properties) {
		super(properties);
	}

	public static Weapon picked(ItemStack stack) {
		return Weapon.byIndex(stack.hasTag() ? stack.getTag().getInt(PICK) : 0);
	}

	public static void cycle(ItemStack stack) {
		stack.getOrCreateTag().putInt(PICK, picked(stack).ordinal() + 1 >= Weapon.values().length ? 0 : picked(stack).ordinal() + 1);
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (level.isClientSide) {
			Runnable r = net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(net.minecraftforge.api.distmarker.Dist.CLIENT, () -> () -> (Runnable) com.ysh061109.smith.client.Feel::bench);
			if (r != null)
				r.run();
			return InteractionResultHolder.success(stack);
		}
		if (player.isShiftKeyDown()) {
			cycle(stack);
			Weapon weapon = picked(stack);
			player.displayClientMessage(Component.translatable("smith.picked", Component.translatable("smith.weapon." + weapon.key), Forge.costText(weapon)), true);
			player.getCooldowns().addCooldown(this, 4);
			return InteractionResultHolder.success(stack);
		}
		if (Forge.craft(player, picked(stack)))
			player.getCooldowns().addCooldown(this, COOLDOWN);
		else
			player.getCooldowns().addCooldown(this, 6);
		return InteractionResultHolder.success(stack);
	}

	@Override
	public void appendHoverText(ItemStack stack, Level level, List<Component> tooltip, TooltipFlag flag) {
		tooltip.add(Component.translatable("smith.tip.bench1").withStyle(ChatFormatting.GRAY));
		tooltip.add(Component.translatable("smith.tip.bench2").withStyle(ChatFormatting.GRAY));
		Weapon weapon = picked(stack);
		tooltip.add(Component.translatable("smith.tip.bench3", Component.translatable("smith.weapon." + weapon.key).append(" (").append(Forge.costText(weapon)).append(")")).withStyle(ChatFormatting.GOLD));
	}
}
