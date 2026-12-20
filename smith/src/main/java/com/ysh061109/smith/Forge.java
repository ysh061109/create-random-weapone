package com.ysh061109.smith;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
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

import org.joml.Vector3f;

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

	/** 달궈진 쇠(노랑~주황)에서 튀는 불똥. 단조 온도는 주황~노랑이 이상적이라 그 색을 쓴다. */
	private static final DustParticleOptions HOT = new DustParticleOptions(new Vector3f(1.0F, 0.78F, 0.25F), 0.8F);
	private static final DustParticleOptions ORANGE = new DustParticleOptions(new Vector3f(1.0F, 0.45F, 0.1F), 0.7F);
	private static final DustParticleOptions RED = new DustParticleOptions(new Vector3f(0.75F, 0.12F, 0.05F), 0.6F);

	/** 벼리는 순서: 망치질(불똥, 모루 울림) -> 식어 가며 색이 노랑에서 붉게 -> 담금질(물 지글거림, 증기). */
	private static void effects(Player player) {
		player.swing(InteractionHand.MAIN_HAND, true);
		if (!(player.level() instanceof ServerLevel level))
			return;
		Vec3 at = player.getEyePosition().add(player.getLookAngle().scale(0.9)).add(0, -0.45, 0);
		// 모루 울림: 높고 맑은 소리 + 묵직한 쇳소리
		level.playSound(null, player.blockPosition(), SoundEvents.ANVIL_USE, SoundSource.PLAYERS, 0.5f, 1.5f);
		level.playSound(null, player.blockPosition(), SoundEvents.ANVIL_PLACE, SoundSource.PLAYERS, 0.35f, 1.8f);
		level.playSound(null, player.blockPosition(), SoundEvents.SMITHING_TABLE_USE, SoundSource.PLAYERS, 0.8f, 1.0f);
		// 불똥: 가장 뜨거운 노랑이 가운데서 튀고, 바깥으로 갈수록 주황, 붉게 식음
		level.sendParticles(HOT, at.x, at.y, at.z, 14, 0.08, 0.05, 0.08, 0.25);
		level.sendParticles(ORANGE, at.x, at.y, at.z, 16, 0.18, 0.1, 0.18, 0.2);
		level.sendParticles(RED, at.x, at.y + 0.1, at.z, 8, 0.3, 0.15, 0.3, 0.1);
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 10, 0.2, 0.1, 0.2, 0.3);
		level.sendParticles(ParticleTypes.LAVA, at.x, at.y, at.z, 3, 0.15, 0.05, 0.15, 0.0);
		// 담금질: 물에 넣을 때 나는 지글거림과 하얀 증기
		level.playSound(null, player.blockPosition(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.45f, 1.3f);
		level.sendParticles(ParticleTypes.CLOUD, at.x, at.y + 0.15, at.z, 8, 0.15, 0.1, 0.15, 0.03);
		level.sendParticles(ParticleTypes.SMOKE, at.x, at.y + 0.1, at.z, 6, 0.12, 0.05, 0.12, 0.02);
	}
}
