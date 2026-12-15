package com.ysh061109.turret;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import com.ysh061109.turret.block.TurretBlock;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;

/** Installing turrets, and keeping each player to the limit on standing turrets. */
public final class Turrets {
	/** Every turret a player has put up, oldest first. Entries whose block is gone are dropped when it is next used. */
	private static final Map<UUID, Deque<GlobalPos>> PLACED = new HashMap<>();

	private Turrets() {}

	/** Installs one turret of the given kind at pos, using one turret item from the inventory (none in creative). */
	public static boolean place(Player player, ServerLevel level, BlockPos pos, TurretKind kind) {
		if (!level.getBlockState(pos).canBeReplaced())
			return false;
		boolean creative = player.getAbilities().instabuild;
		Inventory inventory = player.getInventory();
		int slot = find(inventory, kind.turretItem());
		if (slot < 0 && !creative)
			return false;
		if (slot >= 0 && !creative)
			inventory.removeItem(slot, 1);
		level.setBlock(pos, kind.block().defaultBlockState().setValue(TurretBlock.FACING, player.getDirection()), Block.UPDATE_ALL);
		remember(player.getUUID(), level, pos);
		level.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 1.0F, 1.0F);
		return true;
	}

	private static int find(Inventory inventory, Item item) {
		for (int slot = 0; slot < inventory.getContainerSize(); slot++)
			if (inventory.getItem(slot).is(item))
				return slot;
		return -1;
	}

	private static void remember(UUID owner, ServerLevel level, BlockPos pos) {
		Deque<GlobalPos> placed = PLACED.computeIfAbsent(owner, id -> new ArrayDeque<>());
		MinecraftServer server = level.getServer();
		placed.removeIf(old -> !isTurret(server, old));
		placed.addLast(GlobalPos.of(level.dimension(), pos));
		while (placed.size() > Config.MAX_TURRETS.get()) {
			GlobalPos oldest = placed.pollFirst();
			ServerLevel where = server.getLevel(oldest.dimension());
			if (where != null && where.hasChunkAt(oldest.pos()))
				where.removeBlock(oldest.pos(), false);
		}
	}

	private static boolean isTurret(MinecraftServer server, GlobalPos pos) {
		ServerLevel level = server.getLevel(pos.dimension());
		if (level == null)
			return false;
		if (!level.hasChunkAt(pos.pos()))
			return true; // unloaded: assume it is still there until its chunk says otherwise
		return level.getBlockState(pos.pos()).getBlock() instanceof TurretBlock;
	}
}
