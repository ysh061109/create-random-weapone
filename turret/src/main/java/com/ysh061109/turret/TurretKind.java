package com.ysh061109.turret;

import com.ysh061109.turret.item.DeployerItem;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

/** 포탑 두 종류: 기관포 포탑(탄환)과 MLRS 로켓 포탑(폭발 로켓). */
public enum TurretKind {
	GATLING, MLRS;

	/** 장전할 때 인벤토리에서 가져오는 탄약. */
	public Item ammo() {
		return this == GATLING ? Registrations.GATLING_ROUND.get() : Registrations.MLRS_ROCKET.get();
	}

	public Block block() {
		return this == GATLING ? Registrations.GATLING_TURRET_BLOCK.get() : Registrations.MLRS_TURRET_BLOCK.get();
	}

	/** 설치할 때 소모되는 포탑 아이템. */
	public Item turretItem() {
		return this == GATLING ? Registrations.GATLING_TURRET.get() : Registrations.MLRS_TURRET.get();
	}

	public int cooldownTicks() {
		return this == GATLING ? Config.GATLING_COOLDOWN_TICKS.get() : Config.MLRS_COOLDOWN_TICKS.get();
	}

	public TurretKind next() {
		return this == GATLING ? MLRS : GATLING;
	}

	public Component displayName() {
		return Component.translatable(this == GATLING ? "turret.kind.gatling" : "turret.kind.mlrs");
	}

	/** 디플로이어에 저장된 종류. 아무것도 고르지 않았으면 기관포입니다. */
	public static TurretKind of(ItemStack deployer) {
		return values()[Math.floorMod(deployer.hasTag() ? deployer.getTag().getInt(DeployerItem.KIND) : 0, values().length)];
	}
}
