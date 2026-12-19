package com.ysh061109.smith;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** 무기를 벼리는 일과, 부서진 무기의 재료를 돌려주는 일. */
public final class Forge {
	private Forge() {}

	public static int count(Player player, Weapon.Cost cost) {
		int have = 0;
		for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
			ItemStack stack = player.getInventory().getItem(i);
			if (stack.is(cost.item()))
				have += stack.getCount();
		}
		return have;
	}

	public static boolean canForge(Player player, Weapon weapon) {
		return weapon.cost.stream().allMatch(c -> count(player, c) >= c.count());
	}

	public static String materialName(Weapon.Cost cost) {
		return Component.translatable(cost.item() == Items.IRON_INGOT ? "smith.material.iron" : "smith.material.stick").getString()
			+ " " + cost.count() + "개";
	}

	public static MutableComponent costText(Weapon weapon) {
		List<String> parts = new ArrayList<>();
		for (Weapon.Cost c : weapon.cost)
			parts.add(materialName(c));
		return Component.literal(String.join(", ", parts));
	}

	/** 재료가 있으면 쓰고 무기를 만들어 줍니다. 모자라면 무엇이 모자란지 알려 줍니다. */
	public static boolean craft(Player player, Weapon weapon) {
		if (!canForge(player, weapon)) {
			List<String> missing = new ArrayList<>();
			for (Weapon.Cost c : weapon.cost)
				if (count(player, c) < c.count())
					missing.add(materialName(new Weapon.Cost(c.item(), c.count() - count(player, c))));
			player.displayClientMessage(Component.translatable("smith.missing", String.join(", ", missing)).withStyle(ChatFormatting.RED), true);
			return false;
		}
		for (Weapon.Cost c : weapon.cost)
			player.getInventory().clearOrCountMatchingItems(s -> s.is(c.item()), c.count(), player.inventoryMenu.getCraftSlots());
		give(player, new ItemStack(Registrations.WEAPONS.get(weapon).get()));
		effects(player);
		player.displayClientMessage(Component.translatable("smith.forged", Component.translatable("item.smith." + weapon.id)).withStyle(ChatFormatting.GOLD), true);
		return true;
	}

	/** 무기가 부서질 때 들어간 재료의 절반(내림)만 돌려줍니다. */
	public static void refund(Player player, Weapon weapon) {
		List<String> back = new ArrayList<>();
		for (Weapon.Cost c : weapon.cost) {
			int n = c.count() / 2;
			if (n > 0) {
				give(player, new ItemStack(c.item(), n));
				back.add(materialName(new Weapon.Cost(c.item(), n)));
			}
		}
		player.displayClientMessage(Component.translatable("smith.refund", Component.translatable("item.smith." + weapon.id), String.join(", ", back)).withStyle(ChatFormatting.YELLOW), true);
		if (player.level() instanceof ServerLevel level) {
			level.playSound(null, player.blockPosition(), SoundEvents.ITEM_BREAK, SoundSource.PLAYERS, 0.9f, 1.0f);
			level.playSound(null, player.blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.6f, 0.8f);
			Vec3 at = player.getEyePosition().add(player.getLookAngle().scale(0.8));
			level.sendParticles(ParticleTypes.CRIT, at.x, at.y - 0.3, at.z, 14, 0.25, 0.2, 0.25, 0.25);
		}
	}

	public static void give(Player player, ItemStack stack) {
		if (!player.getInventory().add(stack))
			player.drop(stack, false);
	}

	private static void effects(Player player) {
		player.swing(InteractionHand.MAIN_HAND, true);
		if (!(player.level() instanceof ServerLevel level))
			return;
		level.playSound(null, player.blockPosition(), SoundEvents.ANVIL_USE, SoundSource.PLAYERS, 0.5f, 1.5f);
		level.playSound(null, player.blockPosition(), SoundEvents.SMITHING_TABLE_USE, SoundSource.PLAYERS, 0.8f, 1.0f);
		Vec3 at = player.getEyePosition().add(player.getLookAngle().scale(0.9));
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y - 0.45, at.z, 18, 0.2, 0.1, 0.2, 0.3);
		level.sendParticles(ParticleTypes.LAVA, at.x, at.y - 0.45, at.z, 3, 0.15, 0.05, 0.15, 0.0);
	}
}
