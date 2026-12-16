package com.ysh061109.conductor;

import net.minecraft.world.item.Item;
import net.minecraftforge.registries.ForgeRegistries;

/** Steam 'n' Rails에 이미 있는 빨간색 기관사 모자를 찾습니다. 모드가 없으면 null. */
public final class RedCap {
	private RedCap() {}

	public static Item find() {
		Item fallback = null;
		for (var entry : ForgeRegistries.ITEMS.getEntries()) {
			var id = entry.getKey().location();
			if (!id.getNamespace().equals("railways"))
				continue;
			String path = id.getPath();
			if (path.contains("conductor") && path.contains("cap") && path.contains("red"))
				return entry.getValue();
			if (path.contains("cap") && path.contains("red") && fallback == null)
				fallback = entry.getValue();
		}
		return fallback;
	}
}
