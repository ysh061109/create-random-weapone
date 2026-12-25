package com.ysh061109.sapper;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.ysh061109.sapper.net.Network;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.ProjectileImpactEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/**
 * 지뢰밭. 깔린 지뢰와 사람마다 쌓아 둔 개수를 관리합니다. 적(팀원이 아닌 생물)에게만 반응하고, 상대는 때리거나 쏴서
 * 먼저 터뜨리거나 렌치로 해체할 수 있습니다. 블록은 부수지 않습니다.
 */
public final class Field {
	private static final List<Mine> MINES = new ArrayList<>(), ADDED = new ArrayList<>();
	private static final Map<UUID, Stock> STOCK = new HashMap<>();

	/** 쌓아 둔 개수와 다음 것이 차는 시각. */
	private static final class Stock {
		final int[] count = new int[Skill.values().length];
		final long[] next = new long[Skill.values().length];

		Stock() {
			for (Skill skill : Skill.values())
				count[skill.ordinal()] = SapperConfig.CHARGES.get(skill).get();
		}

		void refill(long now) {
			for (Skill skill : Skill.values()) {
				int i = skill.ordinal(), max = SapperConfig.CHARGES.get(skill).get(), ticks = SapperConfig.RECHARGE.get(skill).get() * 20;
				if (ticks == 0 || count[i] > max)
					count[i] = max;
				while (count[i] < max && now >= next[i]) {
					count[i]++;
					next[i] += ticks;
				}
			}
		}

		void spend(Skill skill, long now) {
			int i = skill.ordinal();
			if (count[i] == SapperConfig.CHARGES.get(skill).get())
				next[i] = now + SapperConfig.RECHARGE.get(skill).get() * 20L;
			count[i]--;
		}
	}

	private Field() {}

	private static Stock stock(Player player) {
		return STOCK.computeIfAbsent(player.getUUID(), id -> new Stock());
	}

	public static int charges(Player player, Skill skill) {
		Stock stock = stock(player);
		stock.refill(player.level().getGameTime());
		return stock.count[skill.ordinal()];
	}

	public static List<Mine> mines() {
		List<Mine> all = new ArrayList<>(MINES);
		all.addAll(ADDED);
		return all;
	}

	static List<Mine> of(Player owner) {
		List<Mine> own = new ArrayList<>();
		for (Mine mine : mines())
			if (mine.owner == owner && !mine.done)
				own.add(mine);
		return own;
	}

	/** 손에 든 지뢰를 던지거나(웅크리면 발밑에 매설) 기폭합니다. */
	public static boolean use(Player player, Skill skill) {
		if (!(player.level() instanceof ServerLevel level) || !player.isAlive() || Tools.skillFor(player) != skill)
			return false;
		long now = level.getGameTime();
		if (charges(player, skill) <= 0) {
			Stock stock = stock(player);
			tell(player, Component.translatable("sapper.empty", Component.translatable(skill.key()),
				Math.max(1, (stock.next[skill.ordinal()] - now + 19) / 20)));
			return false;
		}
		if (skill == Skill.DETONATE) {
			List<Mine> armed = of(player).stream().filter(Mine::armed).toList();
			if (armed.isEmpty()) {
				tell(player, Component.translatable("sapper.nothing"));
				return false;
			}
			// 한꺼번에가 아니라 한 틱씩 차례로 터뜨려 연쇄가 눈에 보이게
			for (int i = 0; i < armed.size(); i++)
				armed.get(i).fuse(1 + i * 2);
			level.playSound(null, player.getX(), player.getY(), player.getZ(), net.minecraft.sounds.SoundEvents.LEVER_CLICK,
				net.minecraft.sounds.SoundSource.PLAYERS, 1f, 0.7f);
		} else {
			List<Mine> own = of(player);
			for (int i = 0; i <= own.size() - SapperConfig.MAX_MINES.get(); i++)
				own.get(i).discard();
			ADDED.add(new Mine(level, player, skill, player.isShiftKeyDown()));
		}
		stock(player).spend(skill, now);
		if (player instanceof ServerPlayer server)
			sync(server);
		return true;
	}

	static void tell(Player player, Component message) {
		player.displayClientMessage(message.copy().withStyle(ChatFormatting.RED), true);
	}

	/** 지뢰를 되거둡니다(주인이 때렸을 때): 개수를 돌려받습니다. */
	static void refund(Player owner, Skill skill) {
		Stock stock = stock(owner);
		int i = skill.ordinal();
		if (stock.count[i] < SapperConfig.CHARGES.get(skill).get())
			stock.count[i]++;
	}

	private static void sync(ServerPlayer player) {
		Stock stock = stock(player);
		long now = player.level().getGameTime();
		stock.refill(now);
		int n = Skill.values().length;
		int[] count = stock.count.clone(), wait = new int[n];
		for (Skill skill : Skill.values()) {
			int i = skill.ordinal();
			wait[i] = count[i] < SapperConfig.CHARGES.get(skill).get() ? (int) Math.max(0, stock.next[i] - now) : 0;
		}
		Network.stock(player, count, wait, of(player).size(), SapperConfig.MAX_MINES.get());
	}

	@SubscribeEvent
	public static void onServerTick(TickEvent.ServerTickEvent event) {
		if (event.phase != TickEvent.Phase.END)
			return;
		MINES.addAll(ADDED);
		ADDED.clear();
		for (Mine mine : new ArrayList<>(MINES))
			if (!mine.done)
				mine.tick();
		MINES.removeIf(mine -> {
			if (mine.done)
				mine.remove();
			return mine.done;
		});
		var server = event.getServer();
		if (server.getTickCount() % 10 == 0)
			for (ServerPlayer player : server.getPlayerList().getPlayers())
				if (Tools.carries(player, Tools.WRENCH))
					sync(player);
	}

	private static Mine by(Entity hitbox) {
		for (Mine mine : mines())
			if (!mine.done && mine.hitbox() == hitbox)
				return mine;
		return null;
	}

	/** 주인이 때리면 거두고, 적이 렌치로 때리면 해체하고, 그냥 때리면 터집니다. 팀원은 건드리지 못합니다. */
	@SubscribeEvent
	public static void onPunch(AttackEntityEvent event) {
		Mine mine = by(event.getTarget());
		if (mine == null)
			return;
		event.setCanceled(true);
		Player attacker = event.getEntity();
		if (attacker.level().isClientSide)
			return;
		if (attacker == mine.owner) {
			refund(attacker, mine.type);
			mine.defuse();
		} else if (mine.enemy(attacker)) {
			if (Tools.is(attacker.getMainHandItem(), Tools.WRENCH)) {
				mine.defuse();
				tell(mine.owner, Component.translatable("sapper.defused", Component.translatable(mine.type.key())));
			} else
				mine.fuse(1);
		}
	}

	/** 적의 화살 같은 투사체에 맞으면 터집니다. 내 편의 것은 그냥 지나갑니다. */
	@SubscribeEvent
	public static void onImpact(ProjectileImpactEvent event) {
		if (!(event.getRayTraceResult() instanceof EntityHitResult hit))
			return;
		Mine mine = by(hit.getEntity());
		if (mine == null)
			return;
		event.setCanceled(true);
		if (event.getProjectile().getOwner() instanceof LivingEntity shooter && mine.enemy(shooter)) {
			event.getProjectile().discard();
			mine.fuse(1);
		}
	}

	/** 죽거나 나가면 깔아 둔 지뢰가 사라지고 개수가 다시 찹니다. */
	@SubscribeEvent
	public static void onDeath(LivingDeathEvent event) {
		if (event.getEntity() instanceof Player player && !player.level().isClientSide)
			clear(player);
	}

	@SubscribeEvent
	public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
		clear(event.getEntity());
	}

	public static void clear(Player player) {
		of(player).forEach(Mine::discard);
		STOCK.remove(player.getUUID());
	}

	@SubscribeEvent
	public static void onStopping(ServerStoppingEvent event) {
		reset();
	}

	/** 전부 치우고 개수를 채웁니다(서버 종료, 시험, 촬영). */
	public static void reset() {
		MINES.forEach(Mine::remove);
		ADDED.forEach(Mine::remove);
		MINES.clear();
		ADDED.clear();
		STOCK.clear();
	}

	static boolean bystander(Entity e) {
		return e instanceof ArmorStand || e.isSpectator() || e instanceof Player p && p.isCreative();
	}
}
