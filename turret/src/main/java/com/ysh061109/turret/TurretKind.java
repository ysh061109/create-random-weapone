package com.ysh061109.turret;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

import com.ysh061109.turret.item.DeployerItem;

/** The two turrets: an arrow turret, and a frost turret that slows what it hits. */
public enum TurretKind {
	ARROW(Items.ARROW), FROST(Items.SNOWBALL);

	/** The item this turret fires, taken from the inventory to load it. */
	public final Item ammo;

	TurretKind(Item ammo) {
		this.ammo = ammo;
	}

	public Block block() {
		return this == ARROW ? Registrations.ARROW_TURRET_BLOCK.get() : Registrations.FROST_TURRET_BLOCK.get();
	}

	/** The item that is consumed when a turret of this kind is placed. */
	public Item turretItem() {
		return this == ARROW ? Registrations.ARROW_TURRET.get() : Registrations.FROST_TURRET.get();
	}

	public int cooldownTicks() {
		return this == ARROW ? Config.ARROW_COOLDOWN_TICKS.get() : Config.FROST_COOLDOWN_TICKS.get();
	}

	public TurretKind next() {
		return this == ARROW ? FROST : ARROW;
	}

	public Component displayName() {
		return Component.translatable(this == ARROW ? "turret.kind.arrow" : "turret.kind.frost");
	}

	/** The kind stored on a deployer, which is arrow when nothing has been chosen. */
	public static TurretKind of(ItemStack deployer) {
		return values()[Math.floorMod(deployer.hasTag() ? deployer.getTag().getInt(DeployerItem.KIND) : 0, values().length)];
	}
}
