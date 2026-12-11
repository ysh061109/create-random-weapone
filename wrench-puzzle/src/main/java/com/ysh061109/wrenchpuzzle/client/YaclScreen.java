package com.ysh061109.wrenchpuzzle.client;

import java.util.function.Consumer;
import java.util.function.Supplier;

import com.ysh061109.wrenchpuzzle.Config;

import dev.isxander.yacl3.api.ConfigCategory;
import dev.isxander.yacl3.api.Option;
import dev.isxander.yacl3.api.OptionDescription;
import dev.isxander.yacl3.api.YetAnotherConfigLib;
import dev.isxander.yacl3.api.controller.IntegerSliderControllerBuilder;
import dev.isxander.yacl3.api.controller.TickBoxControllerBuilder;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** The settings screen. Only loaded when YetAnotherConfigLib is installed. */
public final class YaclScreen {
	private YaclScreen() {}

	public static Screen create(Screen parent) {
		ConfigCategory rules = ConfigCategory.createBuilder()
			.name(text("category.rules"))
			.option(slider("cooldown", 20, 0, 120, "%s초", Config.COOLDOWN_SECONDS::get, Config.COOLDOWN_SECONDS::set))
			.option(slider("fail_cooldown", 8, 0, 60, "%s초", Config.FAIL_COOLDOWN_SECONDS::get,
				Config.FAIL_COOLDOWN_SECONDS::set))
			.option(slider("hits", 3, 1, 10, "%s번", Config.HITS_TO_DISTURB::get, Config.HITS_TO_DISTURB::set))
			.option(toggle("ramp", true, Config.DIFFICULTY_RAMP::get, Config.DIFFICULTY_RAMP::set))
			.build();
		ConfigCategory damage = ConfigCategory.createBuilder()
			.name(text("category.damage"))
			.option(slider("damage_small", 8, 0, 40, "%s", () -> (int) Math.round(Config.DAMAGE_SMALL.get()),
				value -> Config.DAMAGE_SMALL.set(value.doubleValue())))
			.option(slider("damage_medium", 14, 0, 40, "%s", () -> (int) Math.round(Config.DAMAGE_MEDIUM.get()),
				value -> Config.DAMAGE_MEDIUM.set(value.doubleValue())))
			.option(slider("damage_large", 20, 0, 40, "%s", () -> (int) Math.round(Config.DAMAGE_LARGE.get()),
				value -> Config.DAMAGE_LARGE.set(value.doubleValue())))
			.build();
		return YetAnotherConfigLib.createBuilder()
			.title(text("title"))
			.category(rules)
			.category(damage)
			.save(() -> Config.SPEC.save())
			.build()
			.generateScreen(parent);
	}

	private static Component text(String key) {
		return Component.translatable("wrenchpuzzle.config." + key);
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
}
