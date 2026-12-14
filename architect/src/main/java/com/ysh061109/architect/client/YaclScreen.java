package com.ysh061109.architect.client;

import java.util.function.Consumer;
import java.util.function.Supplier;

import com.ysh061109.architect.Config;

import dev.isxander.yacl3.api.ConfigCategory;
import dev.isxander.yacl3.api.Option;
import dev.isxander.yacl3.api.OptionDescription;
import dev.isxander.yacl3.api.YetAnotherConfigLib;
import dev.isxander.yacl3.api.controller.DoubleSliderControllerBuilder;
import dev.isxander.yacl3.api.controller.IntegerSliderControllerBuilder;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** The settings screen. Only loaded when YetAnotherConfigLib is installed. */
public final class YaclScreen {
	private YaclScreen() {}

	public static Screen create(Screen parent) {
		ConfigCategory build = ConfigCategory.createBuilder()
			.name(text("category.build"))
			.option(slider("max_blocks", 600, 16, 4000, "%s", Config.MAX_BLOCKS::get, Config.MAX_BLOCKS::set))
			.option(slider("cooldown", 25, 0, 180, "%s초", Config.COOLDOWN_SECONDS::get, Config.COOLDOWN_SECONDS::set))
			.option(slider("choice_timeout", 8, 1, 60, "%s초", Config.CHOICE_TIMEOUT_SECONDS::get, Config.CHOICE_TIMEOUT_SECONDS::set))
			.option(slider("hologram_ticks", 30, 0, 200, "%s틱", Config.HOLOGRAM_TICKS::get, Config.HOLOGRAM_TICKS::set))
			.option(slider("assemble_ticks", 40, 5, 400, "%s틱", Config.ASSEMBLE_TICKS::get, Config.ASSEMBLE_TICKS::set))
			.build();
		ConfigCategory attacks = ConfigCategory.createBuilder()
			.name(text("category.attacks"))
			.option(doubleSlider("base_damage", 4, 0, 100, "%.1f", Config.BASE_DAMAGE::get, Config.BASE_DAMAGE::set))
			.option(doubleSlider("damage_per_block", 0.05, 0, 10, "%.2f", Config.DAMAGE_PER_BLOCK::get, Config.DAMAGE_PER_BLOCK::set))
			.option(doubleSlider("max_damage", 40, 1, 500, "%.1f", Config.MAX_DAMAGE::get, Config.MAX_DAMAGE::set))
			.option(doubleSlider("forward_speed", 0.26, 0.02, 2, "%.2f", Config.FORWARD_SPEED::get, Config.FORWARD_SPEED::set))
			.option(doubleSlider("orbit_radius", 5, 1, 30, "%.1f", Config.ORBIT_RADIUS::get, Config.ORBIT_RADIUS::set))
			.option(doubleSlider("orbit_speed", 0.12, 0.01, 1, "%.2f", Config.ORBIT_SPEED::get, Config.ORBIT_SPEED::set))
			.option(doubleSlider("launch_speed", 1.0, 0.1, 4, "%.2f", Config.LAUNCH_SPEED::get, Config.LAUNCH_SPEED::set))
			.build();
		return YetAnotherConfigLib.createBuilder()
			.title(text("title"))
			.category(build)
			.category(attacks)
			.save(() -> Config.SPEC.save())
			.build()
			.generateScreen(parent);
	}

	private static Component text(String key) {
		return Component.translatable("architect.config." + key);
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

	private static Option<Double> doubleSlider(String key, double def, double min, double max, String format,
		Supplier<Double> get, Consumer<Double> set) {
		return Option.<Double>createBuilder()
			.name(text(key))
			.description(OptionDescription.of(text(key + ".desc")))
			.binding(def, () -> Math.max(min, Math.min(max, get.get())), set)
			.controller(option -> DoubleSliderControllerBuilder.create(option)
				.range(min, max)
				.step((max - min) / 100)
				.formatValue(value -> Component.literal(String.format(format, value))))
			.build();
	}
}
