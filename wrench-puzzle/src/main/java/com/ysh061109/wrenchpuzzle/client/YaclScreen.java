package com.ysh061109.wrenchpuzzle.client;

import java.util.function.Consumer;
import java.util.function.Supplier;

import com.ysh061109.wrenchpuzzle.Config;

import dev.isxander.yacl3.api.ConfigCategory;
import dev.isxander.yacl3.api.Option;
import dev.isxander.yacl3.api.OptionDescription;
import dev.isxander.yacl3.api.YetAnotherConfigLib;
import dev.isxander.yacl3.api.controller.EnumControllerBuilder;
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
			.option(toggle("ramp", false, Config.DIFFICULTY_RAMP::get, Config.DIFFICULTY_RAMP::set))
			.option(slider("charge_cap", 0, 0, 200, "%s", Config.CHARGE_CAP::get, Config.CHARGE_CAP::set))
			.build();
		ConfigCategory puzzles = ConfigCategory.createBuilder()
			.name(text("category.puzzles"))
			.option(Option.<Config.Mode>createBuilder()
				.name(text("mode"))
				.description(OptionDescription.of(text("mode.desc")))
				.binding(Config.Mode.RANDOM, Config::mode, Config::setMode)
				.controller(option -> EnumControllerBuilder.create(option).enumClass(Config.Mode.class)
					.formatValue(mode -> Component.translatable("wrenchpuzzle.config.mode." + mode.name().toLowerCase())))
				.build())
			.option(slider("weight_pipes", 1, 0, 20, "%s", Config.WEIGHT_PIPES::get, Config.WEIGHT_PIPES::set))
			.option(slider("weight_demolish", 1, 0, 20, "%s", Config.WEIGHT_DEMOLISH::get, Config.WEIGHT_DEMOLISH::set))
			.option(slider("weight_speed", 1, 0, 20, "%s", Config.WEIGHT_SPEED::get, Config.WEIGHT_SPEED::set))
			.option(toggle("snap", false, Config.SNAP_AND_WHEEL::get, Config.SNAP_AND_WHEEL::set))
			.option(slider("tolerance_small", 0, 0, 40, "%s RPM", Config.TOLERANCE_SMALL::get, Config.TOLERANCE_SMALL::set))
			.option(slider("tolerance_medium", 0, 0, 40, "%s RPM", Config.TOLERANCE_MEDIUM::get,
				Config.TOLERANCE_MEDIUM::set))
			.option(slider("tolerance_large", 0, 0, 40, "%s RPM", Config.TOLERANCE_LARGE::get, Config.TOLERANCE_LARGE::set))
			.option(slider("flight_scale", 100, 20, 300, "%s%%", Config.FLIGHT_SCALE_PERCENT::get,
				Config.FLIGHT_SCALE_PERCENT::set))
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
		ConfigCategory effects = ConfigCategory.createBuilder()
			.name(text("category.effects"))
			.option(slider("stun_ticks", 30, 0, 200, "%s틱", Config.STUN_TICKS::get, Config.STUN_TICKS::set))
			.option(slider("armor_break", 12, 0, 30, "%s", Config.ARMOR_BREAK::get, Config.ARMOR_BREAK::set))
			.option(slider("armor_seconds", 8, 0, 60, "%s초", Config.ARMOR_SECONDS::get, Config.ARMOR_SECONDS::set))
			.option(slider("armor_knockback", 16, 0, 60, "%s", Config.ARMOR_KNOCKBACK::get, Config.ARMOR_KNOCKBACK::set))
			.option(slider("speed_max", 60, 0, 95, "%s%%", Config.SPEED_MAX_PERCENT::get, Config.SPEED_MAX_PERCENT::set))
			.option(slider("speed_seconds", 8, 0, 60, "%s초", Config.SPEED_SECONDS::get, Config.SPEED_SECONDS::set))
			.option(slider("streak_bonus", 4, 0, 50, "%s%%", Config.STREAK_BONUS_PERCENT::get, Config.STREAK_BONUS_PERCENT::set))
			.option(slider("streak_max", 20, 0, 200, "%s%%", Config.STREAK_BONUS_MAX::get, Config.STREAK_BONUS_MAX::set))
			.option(slider("homing", 9, 0, 30, "%s%%", Config.HOMING_PERCENT::get, Config.HOMING_PERCENT::set))
			.build();
		ConfigCategory tools = ConfigCategory.createBuilder()
			.name(text("category.tools"))
			.option(slider("tool_cooldown", 6, 0, 120, "%s초", Config.TOOL_COOLDOWN_SECONDS::get, Config.TOOL_COOLDOWN_SECONDS::set))
			.option(slider("drill_damage", 14, 0, 60, "%s", Config.DRILL_DAMAGE::get, Config.DRILL_DAMAGE::set))
			.option(slider("saw_damage", 3, 0, 30, "%s", Config.SAW_DAMAGE::get, Config.SAW_DAMAGE::set))
			.option(slider("bulldoze_damage", 8, 0, 60, "%s", Config.BULLDOZE_DAMAGE::get, Config.BULLDOZE_DAMAGE::set))
			.option(slider("bulldoze_length", 12, 1, 48, "%s칸", Config.BULLDOZE_LENGTH::get, Config.BULLDOZE_LENGTH::set))
			.option(toggle("bulldoze_blocks", true, Config.BULLDOZE_BLOCKS::get, Config.BULLDOZE_BLOCKS::set))
			.option(slider("bulldoze_hardness", 5, 0, 100, "%s", Config.BULLDOZE_HARDNESS::get, Config.BULLDOZE_HARDNESS::set))
			.build();
		return YetAnotherConfigLib.createBuilder()
			.title(text("title"))
			.category(rules)
			.category(puzzles)
			.category(damage)
			.category(effects)
			.category(tools)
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
