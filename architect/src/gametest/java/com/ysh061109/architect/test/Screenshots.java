package com.ysh061109.architect.test;

import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.List;

import com.ysh061109.architect.Architect;
import com.ysh061109.architect.Architects;
import com.ysh061109.architect.Schem;
import com.ysh061109.architect.Schematics;

import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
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

/** CI only: opens a flat world, runs a build through its paces and takes pictures. */
@Mod.EventBusSubscriber(modid = Architect.ID, value = Dist.CLIENT)
public class Screenshots {
	private static final boolean ENABLED = Boolean.getBoolean("architect.screenshots");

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

	private static byte[] towerSchematic() {
		try {
			CompoundTag root = new CompoundTag();
			ListTag size = new ListTag();
			size.add(IntTag.valueOf(3));
			size.add(IntTag.valueOf(4));
			size.add(IntTag.valueOf(3));
			root.put("size", size);
			ListTag palette = new ListTag();
			for (String name : new String[] {"minecraft:stone_bricks", "minecraft:chiseled_stone_bricks", "minecraft:glowstone"}) {
				CompoundTag entry = new CompoundTag();
				entry.putString("Name", name);
				palette.add(entry);
			}
			root.put("palette", palette);
			ListTag blocks = new ListTag();
			for (int x = 0; x < 3; x++)
				for (int y = 0; y < 4; y++)
					for (int z = 0; z < 3; z++) {
						boolean edge = x == 0 || x == 2 || z == 0 || z == 2;
						if (y < 3 && !edge)
							continue; // a hollow tower, solid roof
						int state = y == 3 ? 2 : (x == 1 && z == 1 ? 1 : 0);
						CompoundTag cell = new CompoundTag();
						ListTag pos = new ListTag();
						pos.add(IntTag.valueOf(x));
						pos.add(IntTag.valueOf(y));
						pos.add(IntTag.valueOf(z));
						cell.put("pos", pos);
						cell.putInt("state", state);
						blocks.add(cell);
					}
			root.put("blocks", blocks);
			root.put("entities", new ListTag());
			ByteArrayOutputStream out = new ByteArrayOutputStream();
			NbtIo.writeCompressed(root, out);
			return out.toByteArray();
		} catch (Exception e) {
			throw new RuntimeException(e);
		}
	}

	private static void script() {
		step(0, () -> Minecraft.getInstance().options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK));
		server(40, player -> {
			player.serverLevel().setDayTime(6000);
			player.setInvulnerable(true);
			player.setItemInHand(InteractionHand.MAIN_HAND,
				new net.minecraft.world.item.ItemStack(com.ysh061109.architect.Items.BLUEPRINT_CANNON.get()));
			player.connection.teleport(player.getX(), player.getY(), player.getZ(), 0f, 0f);
			var cow = EntityType.COW.spawn(player.serverLevel(), player.blockPosition().south(8), MobSpawnType.COMMAND);
			cow.setNoAi(true);
		});

		// open the real blueprint picker, let it unroll, then confirm with Enter (the same upload path a player uses)
		step(10, () -> {
			try {
				java.nio.file.Path dir = com.ysh061109.architect.client.BlueprintScreen.folder();
				java.nio.file.Files.createDirectories(dir);
				java.nio.file.Files.write(dir.resolve("tower.nbt"), towerSchematic());
			} catch (java.io.IOException e) {
				throw new RuntimeException(e);
			}
			Minecraft.getInstance().setScreen(new com.ysh061109.architect.client.BlueprintScreen());
		});
		step(110, () -> {}); // the unroll and the file list coming in
		shot(2, "picker"); // the sheet with its requirements panel, before Enter
		step(2, () -> {
			var screen = Minecraft.getInstance().screen;
			if (screen != null)
				screen.keyPressed(257, 0, 0);
		});
		shot(10, "fire");
		shot(20, "hologram");
		// step to the side so the build is in view and not hidden behind the player
		server(1, player -> player.connection.teleport(player.getX() + 7, player.getY(), player.getZ() - 2, 0f, -40f));
		shot(14, "pour_a");
		shot(6, "pour_b");
		shot(6, "pour_c");
		shot(6, "pour_d");
		shot(6, "pour_e");
		shot(6, "pour_f");
		server(2, player -> {}); // let assembly run its course
		shot(60, "assembling");
		shot(50, "choice");
		step(2, () -> Minecraft.getInstance().setScreen(null)); // the pick closes the dialog, as a click would
		server(2, player -> {
			player.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, player.getBoundingBox().inflate(60),
				e -> e != player).forEach(net.minecraft.world.entity.Entity::discard); // 길을 막는 동물은 치웁니다
			player.connection.teleport(player.getX() - 7, player.getY(), player.getZ() - 6, 0f, 8f); // 앞을 보고 서서 발사
			Architects.choose(player, Architects.Choice.LAUNCH);
		});
		step(1, () -> Minecraft.getInstance().options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK));
		shot(2, "launch_a");
		shot(6, "launch_b");
		shot(8, "launch_c");
		shot(10, "launch_d");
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
