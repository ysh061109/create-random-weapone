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

	public record Pick(Option option, int level) {
		public ResourceLocation icon() {
			return option.icon(level);
		}

		public Tier tier() {
			int max = option.get().getMaxLevel();
			boolean multishot = option.enchantment().getPath().equals("multishot");
			return multishot || max > 1 && level == max ? Tier.LEGENDARY : level > 1 || max == 1 ? Tier.EPIC : Tier.RARE;
		}
	}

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

	/** What one reel stops on: an enchantment and level this cannon could be upgraded to. */
	public static Pick draw(ItemStack cannon, List<Option> options, RandomSource random) {
		Option option = options.get(random.nextInt(options.size()));
		int max = option.get().getMaxLevel();
		int old = cannon.getEnchantmentLevel(option.get());
		return new Pick(option, Math.min(max, Math.max(old + 1, 1 + random.nextInt(max))));
	}

	/** Puts the picked enchantment on the cannon; it never lowers a level. */
	public static void apply(ItemStack cannon, Pick pick) {
		Enchantment enchantment = pick.option().get();
		Map<Enchantment, Integer> enchantments = EnchantmentHelper.getEnchantments(cannon);
		enchantments.merge(enchantment, pick.level(), Math::max);
		EnchantmentHelper.setEnchantments(enchantments, cannon);
	}
}
