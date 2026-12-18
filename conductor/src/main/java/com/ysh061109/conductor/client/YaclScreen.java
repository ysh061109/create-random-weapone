package com.ysh061109.conductor.client;

import com.ysh061109.conductor.Config;

import dev.isxander.yacl3.api.ConfigCategory;
import dev.isxander.yacl3.api.Option;
import dev.isxander.yacl3.api.OptionDescription;
import dev.isxander.yacl3.api.YetAnotherConfigLib;
import dev.isxander.yacl3.api.controller.EnumControllerBuilder;
import dev.isxander.yacl3.api.controller.IntegerSliderControllerBuilder;
import dev.isxander.yacl3.api.controller.TickBoxControllerBuilder;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** 설정 화면. YetAnotherConfigLib가 설치돼 있을 때만 불립니다. */
public final class YaclScreen {
	private YaclScreen() {}

	public static Screen create(Screen parent) {
		ConfigCategory rails = ConfigCategory.createBuilder()
			.name(text("category.rails"))
			.option(Option.<Config.RailMode>createBuilder()
				.name(text("mode"))
				.description(OptionDescription.of(text("mode.desc")))
				.binding(Config.RailMode.AHEAD, Config.RAIL_MODE::get, Config.RAIL_MODE::set)
				.controller(option -> EnumControllerBuilder.create(option).enumClass(Config.RailMode.class)
					.formatValue(mode -> Component.translatable("conductor.config.mode." + mode.name().toLowerCase())))
				.build())
			.option(slider("length", 48, 8, 256, "%s블록", Config.RAIL_LENGTH::get, Config.RAIL_LENGTH::set))
			.option(slider("lookahead", 40, 16, 128, "%s블록", Config.LOOKAHEAD::get, Config.LOOKAHEAD::set))
			.option(slider("per_tick", 6, 1, 20, "%s칸", Config.TRACKS_PER_TICK::get, Config.TRACKS_PER_TICK::set))
			.build();
		ConfigCategory driving = ConfigCategory.createBuilder()
			.name(text("category.driving"))
			.option(Option.<Boolean>createBuilder()
				.name(text("auto_run"))
				.description(OptionDescription.of(text("auto_run.desc")))
				.binding(false, Config.AUTO_RUN::get, Config.AUTO_RUN::set)
				.controller(TickBoxControllerBuilder::create)
				.build())
			.option(Option.<Boolean>createBuilder()
				.name(text("chase"))
				.description(OptionDescription.of(text("chase.desc")))
				.binding(true, Config.CHASE::get, Config.CHASE::set)
				.controller(TickBoxControllerBuilder::create)
				.build())
			.option(slider("lifetime", 40, 0, 600, "%s초", Config.LIFETIME_SECONDS::get, Config.LIFETIME_SECONDS::set))
			.build();
		return YetAnotherConfigLib.createBuilder()
			.title(text("title"))
			.category(rails)
			.category(driving)
			.save(() -> Config.SPEC.save())
			.build()
			.generateScreen(parent);
	}

	private static Component text(String key) {
		return Component.translatable("conductor.config." + key);
	}

	private static Option<Integer> slider(String key, int def, int min, int max, String format,
		java.util.function.Supplier<Integer> get, java.util.function.Consumer<Integer> set) {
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
}
