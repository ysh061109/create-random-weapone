package com.ysh061109.conductor.item;

import com.simibubi.create.AllPackets;
import com.simibubi.create.Create;
import com.simibubi.create.content.trains.entity.CarriageContraptionEntity;
import com.simibubi.create.content.trains.station.TrainEditPacket;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.network.PacketDistributor;

/** 이름표(모루에서 이름을 붙인 것)를 들고 기차를 우클릭하면 그 이름이 기차 이름이 됩니다. 치여 죽었을 때도 이 이름이 뜹니다. */
public final class TrainNaming {
	private TrainNaming() {}

	public static void onInteract(PlayerInteractEvent.EntityInteract event) {
		if (!(event.getTarget() instanceof CarriageContraptionEntity carriage) || !(event.getEntity() instanceof ServerPlayer player))
			return;
		ItemStack stack = event.getItemStack();
		if (!stack.is(Items.NAME_TAG))
			return;
		event.setCanceled(true);
		event.setCancellationResult(InteractionResult.SUCCESS);
		if (!stack.hasCustomHoverName()) {
			player.displayClientMessage(Component.translatable("conductor.name_tag_empty"), true);
			return;
		}
		var train = Create.RAILWAYS.trains.get(carriage.trainId);
		if (train == null)
			return;
		String name = stack.getHoverName().getString();
		train.name = Component.literal(name);
		AllPackets.getChannel().send(PacketDistributor.ALL.noArg(),
			new TrainEditPacket.TrainEditReturnPacket(train.id, name, train.icon.getId(), train.mapColorIndex));
		if (!player.getAbilities().instabuild)
			stack.shrink(1);
		player.displayClientMessage(Component.translatable("conductor.named", name), true);
	}
}
