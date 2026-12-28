/**
 * @author ArcAnc
 * Created at: 20.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.integration.jade;

import com.arcanc.biomorphosis.content.network.packets.S2CReceptorStatus;
import com.arcanc.biomorphosis.content.network.packets.S2CReceptorStatus.Face;
import com.arcanc.biomorphosis.content.network.packets.S2CVesselContents;
import com.arcanc.biomorphosis.content.transport.receptor.ReceptorMode;
import com.arcanc.biomorphosis.content.transport.receptor.ReceptorObject;
import com.arcanc.biomorphosis.content.transport.receptor.ReceptorTypes;
import com.arcanc.biomorphosis.content.transport.receptor.client.ReceptorInspection;
import com.arcanc.biomorphosis.content.transport.vessel.VesselObject;
import com.arcanc.biomorphosis.content.transport.vessel.VesselTool;
import com.arcanc.biomorphosis.content.transport.vessel.VesselWall;
import com.arcanc.biomorphosis.content.transport.vessel.client.VesselFlowClient;
import com.arcanc.biomorphosis.content.transport.vessel.client.VesselWallScreen;
import com.arcanc.biomorphosis.content.worldobject.WorldObject;
import com.arcanc.biomorphosis.content.worldobject.WorldObjectRaycast;
import com.arcanc.biomorphosis.content.worldobject.WorldObjectSnapshot;
import com.arcanc.biomorphosis.content.worldobject.client.WorldObjectClient;
import com.arcanc.biomorphosis.util.Database;
import com.arcanc.biomorphosis.util.helper.RenderHelper;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import snownee.jade.api.Accessor;
import snownee.jade.api.AccessorClientHandler;
import snownee.jade.api.AccessorImpl;
import snownee.jade.api.IJadeProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.ui.BoxStyle;
import snownee.jade.api.ui.IElement;
import snownee.jade.api.ui.IElementHelper;

import java.util.List;
import java.util.Locale;
import java.util.function.Function;

/** World object snapshots already carry both integrity values to tracking clients. */
final class VesselInfo implements AccessorClientHandler<VesselInfo.Target>, IJadeProvider
{
	private static final ResourceLocation ID = Database.rl("vessel_integrity");

	static void register(IWailaClientRegistration registration)
	{
		registration.registerAccessorHandler(Target.class, new VesselInfo());
		registration.addRayTraceCallback((hit, current, original) ->
		{
			Minecraft game = RenderHelper.mc();
			LocalPlayer player = game.player;
			if (player == null || game.getCameraEntity() != player)
				return current;
			float partial = game.getTimer().getGameTimeDeltaPartialTick(false);
			WorldObjectRaycast.Hit picked = WorldObjectClient.pick(game, player, partial).orElse(null);
			if (picked == null || !(picked.snapshot().object() instanceof VesselObject || picked.snapshot().object() instanceof ReceptorObject))
				return current;
			Vec3 eye = player.getEyePosition(partial);
			if (hit != null && hit.getType() != HitResult.Type.MISS &&
					eye.distanceToSqr(hit.getLocation()) < eye.distanceToSqr(picked.position()) &&
					!(picked.snapshot().object() instanceof VesselObject && hit instanceof BlockHitResult block &&
							player.level().getFluidState(block.getBlockPos()).is(FluidTags.LAVA)))
				return current;
			return new Target(player, picked.snapshot(), picked.position());
		});
	}

	@Override
	public ResourceLocation getUid()
	{
		return ID;
	}

	@Override
	public boolean shouldDisplay(Target accessor)
	{
		return true;
	}

	@Override
	public List<IServerDataProvider<Target>> shouldRequestData(Target accessor)
	{
		return List.of();
	}

	@Override
	public void requestData(Target accessor, List<IServerDataProvider<Target>> providers)
	{
		// No separate Jade server request.
	}

	@Override
	public @Nullable IElement getIcon(Target accessor)
	{
		return null;
	}

	@Override
	public void gatherComponents(Target accessor, Function<IJadeProvider, ITooltip> tooltip)
	{
		if (accessor.getTarget() instanceof ReceptorObject receptor)
		{
			receptorInfo(tooltip.apply(this), accessor.snapshot, receptor);
			return;
		}
		VesselObject vessel = (VesselObject)accessor.getTarget();
		float integrity = vessel.integrity();
		float maximum = vessel.tissue().integrity();
		float ratio = Math.clamp(integrity / maximum, 0f, 1f);
		int color = ratio <= 0.25f ? 0xFFBE4444 : ratio <= 0.5f ? 0xFFD49A35 : 0xFF489C60;
		IElementHelper elements = IElementHelper.get();
		ITooltip lines = tooltip.apply(this);
		lines.add(Component.translatable(Database.GUI.Construction.MODE_VESSEL));
		VesselWall wall = vessel.wall();
		ChatFormatting tint = switch (wall.mode())
		{
			case OPEN -> ChatFormatting.GREEN;
			case CLOSED -> ChatFormatting.GRAY;
			case SELECTIVE -> ChatFormatting.AQUA;
		};
		lines.add(Component.translatable(Database.GUI.WorldObjects.WALL).append(" · ").
				append(Component.translatable(wall.mode().translationKey()).withStyle(tint)));
		LocalPlayer player = RenderHelper.mc().player;
		if (wall.mode() == VesselWall.Mode.SELECTIVE)
		{
			lines.add(Component.translatable(Database.GUI.WorldObjects.WALL + ".count", wall.groups().size()));
			if (player != null && player.isShiftKeyDown())
				wall.groups().stream().sorted().limit(14).forEach(id -> lines.add(VesselWallScreen.groupName(id)));
		}
		if (player != null && VesselTool.isWrench(player.getMainHandItem()))
			lines.add(Component.translatable(Database.GUI.WorldObjects.WALL + ".hint").withStyle(ChatFormatting.GRAY));
		lines.add(elements.progress(ratio, Component.translatable(Database.GUI.WorldObjects.VESSEL_INTEGRITY,
				number(integrity), number(maximum)), elements.progressStyle().color(color), BoxStyle.getNestedBox(), false));
		S2CVesselContents contents = VesselFlowClient.inspect(vessel.id());
		if (contents == null)
			return;
		String key = Database.GUI.WorldObjects.VESSEL_STATE;
		MutableComponent state = Component.translatable(key);
		if (contents.conditions().isEmpty())
			state.append(" · ").append(Component.translatable(key + ".normal").withStyle(ChatFormatting.GREEN));
		for (S2CVesselContents.Condition condition : contents.conditions())
		{
			ChatFormatting style = switch (condition)
			{
				case HEATED -> ChatFormatting.GOLD;
				case CHILLED -> ChatFormatting.AQUA;
				case WET -> ChatFormatting.BLUE;
				case STIMULATED -> ChatFormatting.GREEN;
				case SLOWED -> ChatFormatting.YELLOW;
			};
			state.append(" · ").append(Component.translatable(key + "." + condition.name().toLowerCase(Locale.ROOT)).withStyle(style));
		}
		lines.add(state);
		if (contents.entries().isEmpty())
			lines.add(Component.translatable(Database.GUI.WorldObjects.VESSEL_EMPTY).withStyle(ChatFormatting.GRAY));
		for (S2CVesselContents.Entry entry : contents.entries())
		{
			MutableComponent line = Component.translatable(entry.fluid() ? Database.GUI.WorldObjects.VESSEL_FLUID :
					Database.GUI.WorldObjects.VESSEL_CARGO, entry.name(), entry.amount());
			entry.progress().ifPresent(progress ->
			{
				ResourceLocation id = progress.reaction();
				line.append(" · ").append(Component.translatableWithFallback(id.toLanguageKey("exposure"), id.toString()).
						append(" " + progress.percent() + "%").withStyle(ChatFormatting.AQUA));
			});
			lines.add(line);
		}
		if (contents.omittedShipments() > 0)
			lines.add(Component.translatable(Database.GUI.WorldObjects.VESSEL_MORE, contents.omittedShipments()).withStyle(ChatFormatting.GRAY));
	}

	private static void receptorInfo(ITooltip lines, WorldObjectSnapshot snapshot, ReceptorObject receptor)
	{
		ReceptorMode mode = receptor.configuration().mode();
		lines.add(Component.translatable(mode.translationKey()).withColor(mode.color() & 0xffffff));
		S2CReceptorStatus info = ReceptorInspection.inspect(snapshot);
		if (info == null)
			return;
		ChatFormatting color = switch (info.status())
		{
			case SENT, FILTER, STOCK -> ChatFormatting.GREEN;
			case WAITING, SEARCHING, RESERVE, EMPTY, NO_MATCH -> ChatFormatting.GRAY;
			case PAUSED, READ_ONLY, INVALID_FILTER, NO_POWER -> ChatFormatting.RED;
			default -> ChatFormatting.GOLD;
		};
		lines.add(Component.translatable(info.status().translationKey()).withStyle(color));
		if (mode == ReceptorTypes.FILTER.get())
		{
			lines.add(Component.translatable(Database.GUI.Receptors.RULE_INFO,
					Component.translatable(info.deny() ? Database.GUI.Receptors.DENY_MATCH : Database.GUI.Receptors.ALLOW_MATCH),
					Component.translatable(info.direction().translationKey())));
			return;
		}
		if (mode == ReceptorTypes.SERVO.get())
		{
			lines.add(Component.translatable(Database.GUI.Receptors.BATCH_INFO, info.amount(), info.interval()));
			if (!info.sources().isEmpty())
				lines.add(face(Database.GUI.Receptors.SOURCE, info.sources().getFirst()).copy().withColor(0x4afac8));
		}
		info.destination().ifPresent(target -> lines.add(face(Database.GUI.Receptors.RECIPIENT, target).copy().withColor(0xbf91ff)));
		if (mode == ReceptorTypes.RETRIEVER.get())
		{
			lines.add(Component.translatable(Database.GUI.Receptors.LIMIT_INFO, info.amount()));
			lines.add(info.sources().isEmpty() ? Component.translatable(Database.GUI.Receptors.SOURCE_ALL) :
					Component.translatable(Database.GUI.Receptors.SOURCES).append(" · " + info.sources().size()));
			if (info.stored() >= 0)
			{
				lines.add(Component.translatable(Database.GUI.Receptors.STOCK_INFO, info.stored(), info.incoming()));
				if (info.target() > 0)
					lines.add(Component.translatable(Database.GUI.Receptors.TARGET_INFO, info.target(),
							Math.max(0L, (long)info.target() - info.stored() - info.incoming())));
			}
		}
		lines.add(Component.translatable(Database.GUI.Receptors.ACTIVE_INFO, info.active(), info.limit()));
	}

	private static Component face(String label, Face face)
	{
		return Component.translatable(Database.GUI.Receptors.ENDPOINT, Component.translatable(label),
				face.pos().toShortString(), face.side().getName());
	}

	private static String number(float value)
	{
		return value == (int)value ? Integer.toString((int)value) : Float.toString(value);
	}

	static final class Target extends AccessorImpl<HitResult>
	{
		private final WorldObjectSnapshot snapshot;

		private Target(LocalPlayer player, WorldObjectSnapshot snapshot, Vec3 position)
		{
			super(player.level(), player, new CompoundTag(), () -> new HitResult(position)
			{
				@Override
				public Type getType()
				{
					return Type.MISS;
				}
			}, false, player.isShiftKeyDown());
			this.snapshot = snapshot;
		}

		@Override
		public ItemStack getPickedResult()
		{
			return ItemStack.EMPTY;
		}

		@Override
		public WorldObject getTarget()
		{
			return this.snapshot.object();
		}

		@Override
		public Class<? extends Accessor<?>> getAccessorType()
		{
			return Target.class;
		}

		@Override
		public boolean verifyData(CompoundTag data)
		{
			return true;
		}
	}
}
