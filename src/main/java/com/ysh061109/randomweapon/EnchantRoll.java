package com.ysh061109.randomweapon;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

/** The enchantments the chip can put on a potato cannon. */
public final class EnchantRoll {
	/** {@code drawnLevels}: how many levels have their own picture. */
	public record Option(ResourceLocation enchantment, int drawnLevels) {
		public Enchantment get() {
			return BuiltInRegistries.ENCHANTMENT.get(enchantment);
		}

		/** The picture for one level, shown on the reels. */
		public ResourceLocation icon(int level) {
			return new ResourceLocation(RandomWeapon.ID, "textures/gui/enchant/" + enchantment.getPath() + "_"
				+ Math.max(1, Math.min(level, drawnLevels)) + ".png");
		}
	}

	public static final List<Option> ALL = List.of(
		option("minecraft:power", 5),
		option("minecraft:punch", 2),
		option("minecraft:flame", 1),
		option("minecraft:looting", 3),
		option("create:potato_recovery", 3),
		option("minecraft:multishot", 1));

	public record Result(Option option, int level, Tier tier) {}

	private EnchantRoll() {}

	private static Option option(String enchantment, int drawnLevels) {
		return new Option(new ResourceLocation(enchantment), drawnLevels);
	}

	/** Every picture of these enchantments, level by level: what the reels spin through. */
	public static List<ResourceLocation> reelIcons(List<Option> options) {
		List<ResourceLocation> icons = new ArrayList<>();
		for (Option option : options)
			for (int level = 1; level <= option.get().getMaxLevel(); level++)
				icons.add(option.icon(level));
		return icons;
	}

	/** Enchantments that are switched on and not yet at their highest level on this cannon. */
	public static List<Option> available(ItemStack cannon) {
		List<Option> options = new ArrayList<>();
		for (Option option : ALL)
			if (!Config.DISABLED_ENCHANTS.get().contains(option.enchantment().toString())
				&& cannon.getEnchantmentLevel(option.get()) < option.get().getMaxLevel())
				options.add(option);
		return options;
	}

	/** Adds or upgrades one enchantment, so that a chip is never wasted. */
	public static Result roll(ItemStack cannon, RandomSource random) {
		List<Option> options = available(cannon);
		if (options.isEmpty())
			return null;
		Option option = options.get(random.nextInt(options.size()));
		Enchantment enchantment = option.get();
		int max = enchantment.getMaxLevel();
		int old = cannon.getEnchantmentLevel(enchantment);
		int level = Math.min(max, Math.max(old + 1, 1 + random.nextInt(max)));

		Map<Enchantment, Integer> enchantments = EnchantmentHelper.getEnchantments(cannon);
		enchantments.put(enchantment, level);
		EnchantmentHelper.setEnchantments(enchantments, cannon);

		boolean multishot = option.enchantment().getPath().equals("multishot");
		Tier tier = multishot || max > 1 && level == max ? Tier.LEGENDARY : level > 1 || max == 1 ? Tier.EPIC : Tier.RARE;
		return new Result(option, level, tier);
	}
}
