package com.ysh061109.randomweapon.client;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Supplier;

import com.ysh061109.randomweapon.ClientConfig;
import com.ysh061109.randomweapon.Config;
import com.ysh061109.randomweapon.EnchantRoll;
import com.ysh061109.randomweapon.Roulette;

import dev.isxander.yacl3.api.ConfigCategory;
import dev.isxander.yacl3.api.LabelOption;
import dev.isxander.yacl3.api.Option;
import dev.isxander.yacl3.api.OptionDescription;
import dev.isxander.yacl3.api.YetAnotherConfigLib;
import dev.isxander.yacl3.api.controller.IntegerSliderControllerBuilder;
import dev.isxander.yacl3.api.controller.TickBoxControllerBuilder;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.ForgeConfigSpec;

/** The settings screen. Only loaded when YetAnotherConfigLib is installed. */
public final class YaclScreen {
	private YaclScreen() {}

	public static Screen create(Screen parent) {
		Minecraft mc = Minecraft.getInstance();
		return create(parent, mc.level == null ? List.of() : Roulette.allAmmo(mc.level));
	}

	/** @param ammo what can be toggled; the list is only known inside a world */
	public static Screen create(Screen parent, List<ResourceLocation> ammo) {
		Minecraft mc = Minecraft.getInstance();

		ConfigCategory.Builder rules = ConfigCategory.createBuilder()
			.name(text("category.rules"));
		if (mc.level != null && !mc.hasSingleplayerServer())
			rules.option(LabelOption.create(text("remote")));
		rules.option(slider("interval", 15, 4, 120, "%s초", Config.INTERVAL_SECONDS::get, Config.INTERVAL_SECONDS::set))
			.option(slider("wrench", 10, 0, 100, "%s%%", () -> (int) Math.round(Config.WRENCH_CHANCE.get() * 100),
				value -> Config.WRENCH_CHANCE.set(value / 100.0)))
			.option(toggle("blocks", false, Config.FREE_SHOTS_PLACE_BLOCKS::get, Config.FREE_SHOTS_PLACE_BLOCKS::set));

		rules.option(slider("shots", 30, 1, 200, "%s발", Config.SHOTS_PER_ROLL::get, Config.SHOTS_PER_ROLL::set))
			.option(slider("respins", 4, 0, 20, "%s번", Config.MAX_RESPINS::get, Config.MAX_RESPINS::set))
			.option(slider("magnet", 48, 4, 128, "%s칸", Config.MAGNET_RANGE::get, Config.MAGNET_RANGE::set));

		ConfigCategory.Builder ammoTab = ConfigCategory.createBuilder()
			.name(text("category.ammo"));
		if (ammo.isEmpty())
			ammoTab.option(LabelOption.create(text("ammo_needs_world")));
		for (ResourceLocation id : ammo)
			ammoTab.option(listToggle(new ItemStack(BuiltInRegistries.ITEM.get(id)).getHoverName(), id.toString(),
				Config.DISABLED_AMMO));

		ConfigCategory.Builder enchants = ConfigCategory.createBuilder()
			.name(text("category.enchants"));
		for (EnchantRoll.Option option : EnchantRoll.ALL)
			enchants.option(listToggle(Component.translatable(option.get().getDescriptionId()),
				option.enchantment().toString(), Config.DISABLED_ENCHANTS));

		ConfigCategory display = ConfigCategory.createBuilder()
			.name(text("category.display"))
			.option(toggle("flash", true, ClientConfig.FLASH::get, ClientConfig.FLASH::set))
			.option(slider("volume", 80, 0, 100, "%s%%", () -> (int) Math.round(ClientConfig.VOLUME.get() * 100),
				value -> ClientConfig.VOLUME.set(value / 100.0)))
			.build();

		return YetAnotherConfigLib.createBuilder()
			.title(text("title"))
			.category(rules.build())
			.category(ammoTab.build())
			.category(enchants.build())
			.category(display)
			.save(() -> {
				Config.SPEC.save();
				ClientConfig.SPEC.save();
			})
			.build()
			.generateScreen(parent);
	}

	private static Component text(String key, Object... args) {
		return Component.translatable("randomweapon.config." + key, args);
	}

	private static Option<Integer> slider(String key, int def, int min, int max, String format,
		Supplier<Integer> get, Consumer<Integer> set) {
		return Option.<Integer>createBuilder()
			.name(text(key))
			.description(OptionDescription.of(text(key + ".desc")))
			.binding(def, () -> Math.max(min, Math.min(max, get.get())), set)
			.controller(option -> IntegerSliderControllerBuilder.create(option)
				.range(min, max)
				.step(1)
				.formatValue(value -> Component.literal(String.format(format, value))))
			.build();
	}

	private static Option<Boolean> toggle(String key, boolean def, Supplier<Boolean> get, Consumer<Boolean> set) {
		return Option.<Boolean>createBuilder()
			.name(text(key))
			.description(OptionDescription.of(text(key + ".desc")))
			.binding(def, get, set)
			.controller(TickBoxControllerBuilder::create)
			.build();
	}

	/** Ticked = comes up in the roulette, stored as the list of the ones that are off. */
	private static Option<Boolean> listToggle(Component name, String id,
		ForgeConfigSpec.ConfigValue<List<? extends String>> disabled) {
		return Option.<Boolean>createBuilder()
			.name(name)
			.description(OptionDescription.of(Component.literal(id)))
			.binding(true, () -> !disabled.get().contains(id), enabled -> {
				Set<String> off = new LinkedHashSet<>(disabled.get());
				if (enabled)
					off.remove(id);
				else
					off.add(id);
				disabled.set(new ArrayList<>(off));
			})
			.controller(TickBoxControllerBuilder::create)
			.build();
	}
}
