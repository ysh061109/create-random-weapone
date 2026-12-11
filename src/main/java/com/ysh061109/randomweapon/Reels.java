package com.ysh061109.randomweapon;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;

/**
 * The three reels. Each one stops on its own random symbol; while they differ the machine spins again, and
 * the prize is only handed out once all three match. A jackpot ticket skips straight to the match.
 */
public final class Reels {
	public static final int COUNT = 3;
	public static final int RESPIN_TICKS = 36;

	private Reels() {}

	/**
	 * What the reels stop on, three entries per spin; the last three are always equal.
	 *
	 * @param misses spins that are left to chance. Matching by luck ends the sequence early; after that many
	 *               misses the next spin matches, as waiting for real luck would take hundreds of spins.
	 */
	public static <T> List<T> plan(Supplier<T> draw, int misses) {
		List<T> stops = new ArrayList<>();
		for (int i = 0; i < misses; i++) {
			T a = draw.get(), b = draw.get(), c = draw.get();
			stops.addAll(List.of(a, b, c));
			if (a.equals(b) && b.equals(c))
				return stops;
		}
		T winner = draw.get();
		stops.addAll(List.of(winner, winner, winner));
		return stops;
	}

	public static int misses(RandomSource random) {
		int max = Config.MAX_RESPINS.get();
		return max <= 0 ? 0 : 1 + random.nextInt(max);
	}

	public static int duration(List<?> stops) {
		return Roulette.SPIN_TICKS + (stops.size() / COUNT - 1) * RESPIN_TICKS;
	}

	/** Uses up one jackpot ticket, if the player has one and there is anything for it to skip. */
	public static boolean takeTicket(Player player) {
		if (Config.MAX_RESPINS.get() <= 0)
			return false;
		Inventory inventory = player.getInventory();
		for (int i = 0; i < inventory.getContainerSize(); i++)
			if (inventory.getItem(i).is(Items.JACKPOT_TICKET.get())) {
				if (!player.getAbilities().instabuild)
					inventory.removeItem(i, 1);
				return true;
			}
		return false;
	}
}
