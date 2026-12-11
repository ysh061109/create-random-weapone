package com.ysh061109.randomweapon;

import com.simibubi.create.content.equipment.potatoCannon.PotatoCannonItem;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** The limited number of rolled shots stored on a cannon. */
public final class Magazine {
	public static final String SHOTS_KEY = "RandomWeaponShots";
	public static final String ROLL_KEY = "RandomWeaponRoll";

	private Magazine() {}

	public static int shots(ItemStack cannon) {
		return cannon.hasTag() ? cannon.getTag().getInt(SHOTS_KEY) : 0;
	}

	/** Loads the ammo of a roll. The same roll never refills a cannon twice. */
	static boolean load(ItemStack cannon, Roulette.Result result) {
		CompoundTag tag = cannon.getOrCreateTag();
		if (tag.contains(ROLL_KEY) && tag.getLong(ROLL_KEY) == result.roll()
			&& result.id().toString().equals(tag.getString(Roulette.AMMO_KEY)))
			return false;
		tag.putLong(ROLL_KEY, result.roll());
		tag.putString(Roulette.AMMO_KEY, result.id().toString());
		tag.putInt(SHOTS_KEY, Config.SHOTS_PER_ROLL.get());
		return true;
	}

	static void spend(ItemStack cannon) {
		cannon.getOrCreateTag().putInt(SHOTS_KEY, Math.max(0, shots(cannon) - 1));
	}

	/** Shots left in the held cannon, or -1 when there is no loaded cannon in either hand. */
	public static int shown(Player player) {
		for (ItemStack stack : new ItemStack[] {player.getMainHandItem(), player.getOffhandItem()})
			if (stack.getItem() instanceof PotatoCannonItem && stack.hasTag() && stack.getTag().contains(SHOTS_KEY))
				return shots(stack);
		return -1;
	}
}
