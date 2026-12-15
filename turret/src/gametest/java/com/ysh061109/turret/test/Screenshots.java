package com.ysh061109.turret.test;

import java.util.ArrayList;
import java.util.List;

import com.ysh061109.turret.Registrations;
import com.ysh061109.turret.Turret;
import com.ysh061109.turret.TurretKind;
import com.ysh061109.turret.Turrets;
import com.ysh061109.turret.block.TurretBlockEntity;

import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** CI only: a flat world, the engineer in full outfit, two turrets firing at zombies, and a frame for every step. */
@Mod.EventBusSubscriber(modid = Turret.ID, value = Dist.CLIENT)
public class Screenshots {
	private static final boolean ENABLED = Boolean.getBoolean("turret.screenshots");

	private record Step(int delay, Runnable action) {}

	private static final List<Step> STEPS = new ArrayList<>();
	private static boolean created;
	private static int next, wait = 60, frame;

	private static void step(int delay, Runnable action) {
		STEPS.add(new Step(delay, action));
	}

	private static void shot(int delay, String name) {
		step(delay, () -> {
			Minecraft mc = Minecraft.getInstance();
			Screenshot.grab(mc.gameDirectory, name + ".png", mc.getMainRenderTarget(), c -> {});
			System.out.println("SHOT " + name);
		});
	}

	private static void server(int delay, java.util.function.Consumer<ServerPlayer> action) {
		step(delay, () -> {
			var server = Minecraft.getInstance().getSingleplayerServer();
			server.execute(() -> action.accept(server.getPlayerList().getPlayers().get(0)));
		});
	}

	private static void script() {
		step(0, () -> Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_FRONT));
		server(40, player -> {
			ServerLevel level = player.serverLevel();
			level.setDayTime(6000);
			player.setInvulnerable(true);
			player.setYRot(0);
			player.setXRot(0);
			player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Registrations.ENGINEER_HELMET.get()));
			player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Registrations.ENGINEER_CHESTPLATE.get()));
			player.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Registrations.ENGINEER_LEGGINGS.get()));
			player.setItemSlot(EquipmentSlot.FEET, new ItemStack(Registrations.ENGINEER_BOOTS.get()));
			player.getInventory().add(new ItemStack(Registrations.ARROW_TURRET.get(), 2));
			player.getInventory().add(new ItemStack(Registrations.FROST_TURRET.get(), 2));
			player.getInventory().add(new ItemStack(Registrations.TURRET_BOLT.get(), 40));
			player.getInventory().add(new ItemStack(Registrations.FROST_SHARD.get(), 20));
			BlockPos base = player.blockPosition();
			Turrets.place(player, level, base.west(3), TurretKind.ARROW);
			Turrets.place(player, level, base.east(3), TurretKind.FROST);
			for (BlockPos pos : new BlockPos[] {base.west(3), base.east(3)}) {
				TurretBlockEntity turret = (TurretBlockEntity) level.getBlockEntity(pos);
				turret.addAmmo(20);
			}
			EntityType.ZOMBIE.spawn(level, base.west(7).south(1), MobSpawnType.COMMAND).setNoAi(true);
			EntityType.ZOMBIE.spawn(level, base.east(7).south(1), MobSpawnType.COMMAND).setNoAi(true);
		});
		shot(30, "outfit");     // the engineer in full outfit between the two turrets
		shot(30, "turrets");    // both turrets loaded, barrels facing the camera
		shot(50, "firing");     // bolts in flight, frost shots landing
		step(40, () -> Minecraft.getInstance().stop());
	}

	@SubscribeEvent
	public static void onTick(TickEvent.ClientTickEvent event) {
		Minecraft mc = Minecraft.getInstance();
		if (!ENABLED || event.phase != TickEvent.Phase.END || mc.getOverlay() != null)
			return;
		if (mc.screen instanceof net.minecraft.client.gui.screens.ReceivingLevelScreen)
			return; // don't film the loading screen
		if (!created) {
			if (mc.screen instanceof TitleScreen && --wait <= 0) {
				created = true;
				script();
				wait = STEPS.get(0).delay;
				mc.createWorldOpenFlows().createFreshLevel("shots",
					new LevelSettings("shots", GameType.SURVIVAL, false, Difficulty.EASY, true, new GameRules(),
						WorldDataConfiguration.DEFAULT),
					new WorldOptions(1L, false, false),
					access -> access.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value()
						.createWorldDimensions());
			}
			return;
		}
		if (mc.level == null || mc.player == null || next >= STEPS.size())
			return;
		// one frame per client tick while the script runs, encoded into a video by CI
		Screenshot.grab(mc.gameDirectory, String.format("frame_%05d.png", frame++), mc.getMainRenderTarget(), c -> {});
		if (--wait <= 0) {
			STEPS.get(next++).action.run();
			if (next < STEPS.size())
				wait = STEPS.get(next).delay;
		}
	}
}
