package com.ysh061109.plumber.client;

import com.ysh061109.plumber.PlumberConfig;
import com.ysh061109.plumber.Skill;

import dev.isxander.yacl3.api.ConfigCategory;
import dev.isxander.yacl3.api.Option;
import dev.isxander.yacl3.api.OptionDescription;
import dev.isxander.yacl3.api.YetAnotherConfigLib;
import dev.isxander.yacl3.api.controller.IntegerSliderControllerBuilder;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraftforge.common.ForgeConfigSpec;

/** 설정 화면. YetAnotherConfigLib가 있을 때만 불립니다. */
public final class YaclScreen {
	private YaclScreen() {}

	public static Screen create(Screen parent) {
		var damage = ConfigCategory.createBuilder().name(text("category.damage"));
		for (Skill skill : Skill.values())
			if (skill != Skill.LEAP)
				damage.option(slider(Component.translatable(skill.key()), PlumberConfig.DAMAGE.get(skill),
					skill.defaultDamage, 0, 40, "%s"));
		damage.option(slider(text("steam_bonus"), PlumberConfig.STEAM_BONUS, 6, 0, 40, "+%s"));
		damage.option(slider(text("burn_seconds"), PlumberConfig.BURN_SECONDS, 3, 0, 10, "%s초"));

		var cooldown = ConfigCategory.createBuilder().name(text("category.cooldown"));
		for (Skill skill : Skill.values())
			cooldown.option(slider(Component.translatable(skill.key()), PlumberConfig.COOLDOWN.get(skill),
				skill.defaultCooldown, 0, 120, "%s초"));

		var range = ConfigCategory.createBuilder().name(text("category.range"))
			.option(slider(text("hose_range"), PlumberConfig.HOSE_RANGE, 14, 4, 24, "%s칸"))
			.option(slider(text("hose_ticks"), PlumberConfig.HOSE_TICKS, 30, 10, 100, "%s틱"))
			.option(slider(text("lava_range"), PlumberConfig.LAVA_RANGE, 8, 3, 16, "%s칸"))
			.option(slider(text("lava_ticks"), PlumberConfig.LAVA_TICKS, 40, 10, 100, "%s틱"))
			.option(slider(text("turret_seconds"), PlumberConfig.TURRET_SECONDS, 8, 2, 20, "%s초"));

		return YetAnotherConfigLib.createBuilder()
			.title(text("title"))
			.category(damage.build())
			.category(cooldown.build())
			.category(range.build())
			.save(() -> PlumberConfig.SPEC.save())
			.build()
			.generateScreen(parent);
	}

	private static Component text(String key) {
		return Component.translatable("plumber.config." + key);
	}

	private static Option<Integer> slider(Component name, ForgeConfigSpec.IntValue value, int def, int min, int max,
		String format) {
		return Option.<Integer>createBuilder()
			.name(name)
			.description(OptionDescription.of(text("server_note")))
			.binding(def, () -> Math.max(min, Math.min(max, value.get())), value::set)
			.controller(option -> IntegerSliderControllerBuilder.create(option).range(min, max).step(1)
				.formatValue(v -> Component.literal(String.format(format, v))))
			.build();
	}
}
