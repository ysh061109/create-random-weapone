package com.ysh061109.architect.test;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

import com.ysh061109.architect.Architect;
import com.ysh061109.architect.Architects;
import com.ysh061109.architect.Config;
import com.ysh061109.architect.Schem;
import com.ysh061109.architect.Schematics;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.StringTag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Architect.ID)
@PrefixGameTestTemplate(false)
public class ArchitectTests {
	private static void check(GameTestHelper helper, boolean condition, String message) {
		if (!condition)
			helper.fail(message);
	}

	private static Player engineer(GameTestHelper helper) {
		Player player = helper.makeMockSurvivalPlayer();
		BlockPos pos = helper.absolutePos(new BlockPos(2, 2, 2));
		player.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
		player.setYRot(0);
		player.setXRot(0);
		return player;
	}

	/** Builds the vanilla structure-NBT bytes by hand: one palette entry per distinct block, air cells dropped. */
	private static byte[] schematicBytes(int sx, int sy, int sz, String... blocksByCell) throws IOException {
		CompoundTag root = new CompoundTag();
		ListTag size = new ListTag();
		size.add(IntTag.valueOf(sx));
		size.add(IntTag.valueOf(sy));
		size.add(IntTag.valueOf(sz));
		root.put("size", size);

		Map<String, Integer> paletteIndex = new HashMap<>();
		ListTag palette = new ListTag();
		ListTag blocks = new ListTag();
		int i = 0;
		for (int z = 0; z < sz; z++)
			for (int y = 0; y < sy; y++)
				for (int x = 0; x < sx; x++) {
					String block = blocksByCell[i++];
					if (block.equals("minecraft:air"))
						continue;
					int index = paletteIndex.computeIfAbsent(block, b -> {
						CompoundTag entry = new CompoundTag();
						entry.putString("Name", b);
						palette.add(entry);
						return palette.size() - 1;
					});
					CompoundTag cell = new CompoundTag();
					ListTag pos = new ListTag();
					pos.add(IntTag.valueOf(x));
					pos.add(IntTag.valueOf(y));
					pos.add(IntTag.valueOf(z));
					cell.put("pos", pos);
					cell.putInt("state", index);
					blocks.add(cell);
				}
		root.put("palette", palette);
		root.put("blocks", blocks);
		root.put("entities", new ListTag());
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		NbtIo.writeCompressed(root, out);
		return out.toByteArray();
	}

	@GameTest(template = "empty")
	public static void parsesASimpleSchematic(GameTestHelper helper) throws IOException {
		byte[] bytes = schematicBytes(2, 1, 1, "minecraft:stone", "minecraft:oak_planks");
		Schem schem = Schematics.parse(bytes, 600);
		check(helper, schem.sizeX() == 2 && schem.sizeY() == 1 && schem.sizeZ() == 1, "wrong size");
		check(helper, schem.count() == 2, "wrong count: " + schem.count());
		check(helper, schem.fallbackCount() == 0, "unexpected fallback");
		check(helper, schem.cells().stream().anyMatch(c -> c.block().equals("minecraft:stone")), "missing stone");
		check(helper, schem.cells().stream().anyMatch(c -> c.block().equals("minecraft:oak_planks")), "missing planks");
		helper.succeed();
	}

	@GameTest(template = "empty")
	public static void dropsAirAndKeepsRealBlocks(GameTestHelper helper) throws IOException {
		byte[] bytes = schematicBytes(2, 1, 1, "minecraft:air", "minecraft:stone");
		Schem schem = Schematics.parse(bytes, 600);
		check(helper, schem.count() == 1, "air was not dropped: " + schem.count());
		helper.succeed();
	}

	@GameTest(template = "empty")
	public static void capsAtMaxBlocksAndReportsTheOriginalCount(GameTestHelper helper) throws IOException {
		String[] cells = new String[8];
		java.util.Arrays.fill(cells, "minecraft:stone");
		byte[] bytes = schematicBytes(2, 2, 2, cells);
		Schem schem = Schematics.parse(bytes, 3);
		check(helper, schem.count() == 3, "cap not enforced: " + schem.count());
		check(helper, schem.originalCount() == 8, "original count lost: " + schem.originalCount());
		helper.succeed();
	}

	@GameTest(template = "empty")
	public static void fallsBackUnknownBlocksInsteadOfFailing(GameTestHelper helper) throws IOException {
		byte[] bytes = schematicBytes(2, 1, 1, "minecraft:stone", "somemod:block_nobody_has");
		Schem schem = Schematics.parse(bytes, 600);
		check(helper, schem.count() == 2, "an unknown block should still get a cell: " + schem.count());
		check(helper, schem.fallbackCount() == 1, "fallback not counted: " + schem.fallbackCount());
		check(helper, schem.cells().stream().noneMatch(c -> c.block().equals("somemod:block_nobody_has")),
			"the unknown block id leaked through unswapped");
		check(helper, schem.cells().size() == 2 && schem.cells().stream().allMatch(c -> com.ysh061109.architect.Schematics.isRegistered(c.block())),
			"the stand-in block is not actually a registered block");
		helper.succeed();
	}

	@GameTest(template = "empty", batch = "attack", timeoutTicks = 400)
	public static void aBuildGoesThroughEveryPhaseAndLaunchesAtTheEnemy(GameTestHelper helper) throws IOException {
		Player player = engineer(helper);
		var cow = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(2, 2, 7));
		Schem schem = Schematics.parse(schematicBytes(1, 1, 1, "minecraft:stone"), 600);
		check(helper, Architects.job(player) == null, "already building");
		Architects.begin(player, schem);
		check(helper, Architects.job(player) != null, "did not start");
		check(helper, Architects.job(player).phase == Architects.Phase.FIRE, "wrong starting phase");
		int toChoose = 8 + Config.HOLOGRAM_TICKS.get() + Config.ASSEMBLE_TICKS.get() + 5;
		helper.runAfterDelay(toChoose, () -> {
			var job = Architects.job(player);
			check(helper, job != null, "job vanished before the choice");
			check(helper, job.phase == Architects.Phase.CHOOSE, "did not reach the choice: " + (job == null ? "?" : job.phase));
			Architects.choose(player, Architects.Choice.LAUNCH);
			check(helper, job.phase == Architects.Phase.ACTIVE, "did not launch");
			int untilHit = Config.LAUNCH_RANGE.get() + 10;
			helper.runAfterDelay(untilHit, () -> {
				check(helper, cow.getHealth() < cow.getMaxHealth(), "the launch never hit the cow");
				check(helper, Architects.job(player) == null, "job did not clean up after finishing");
				check(helper, Architects.cooldownTicks(player) > 0, "no cooldown after finishing");
				helper.succeed();
			});
		});
	}

	@GameTest(template = "empty", timeoutTicks = 400)
	public static void choosingTooLateDefaultsToLaunch(GameTestHelper helper) throws IOException {
		Player player = engineer(helper);
		Schem schem = Schematics.parse(schematicBytes(1, 1, 1, "minecraft:stone"), 600);
		Architects.begin(player, schem);
		int toChoose = 8 + Config.HOLOGRAM_TICKS.get() + Config.ASSEMBLE_TICKS.get() + 5;
		helper.runAfterDelay(toChoose + Config.CHOICE_TIMEOUT_SECONDS.get() * 20 + 5, () -> {
			var job = Architects.job(player);
			check(helper, job != null && job.phase == Architects.Phase.ACTIVE && job.choice == Architects.Choice.LAUNCH,
				"did not default to launch");
			Architects.cancel(player);
			helper.succeed();
		});
	}

	@GameTest(template = "empty")
	public static void cannotStartASecondBuildWhileOneIsRunning(GameTestHelper helper) throws IOException {
		Player player = engineer(helper);
		Schem schem = Schematics.parse(schematicBytes(1, 1, 1, "minecraft:stone"), 600);
		Architects.begin(player, schem);
		var first = Architects.job(player);
		Architects.begin(player, schem);
		check(helper, Architects.job(player) == first, "a second job replaced the first");
		Architects.cancel(player);
		helper.succeed();
	}
}
