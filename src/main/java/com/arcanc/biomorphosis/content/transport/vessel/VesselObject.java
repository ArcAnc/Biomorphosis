/**
 * @author ArcAnc
 * Created at: 16.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.transport.vessel;

import com.arcanc.biomorphosis.content.network.NetworkEngine;
import com.arcanc.biomorphosis.content.network.packets.S2CVesselWall;
import com.arcanc.biomorphosis.content.registration.VesselTypeReg;
import com.arcanc.biomorphosis.content.transport.interaction.InteractionCatalog;
import com.arcanc.biomorphosis.content.transport.receptor.ReceptorTool;
import com.arcanc.biomorphosis.content.worldobject.WorldObject;
import com.arcanc.biomorphosis.content.worldobject.WorldObjectType;
import com.arcanc.biomorphosis.content.worldobject.attachment.AttachmentTypes;
import com.arcanc.biomorphosis.content.worldobject.attachment.Attachments;
import com.arcanc.biomorphosis.content.worldobject.attachment.SpatialAttachment;
import com.arcanc.biomorphosis.util.Database;
import com.arcanc.biomorphosis.util.geometry.GeometryDistances;
import com.arcanc.biomorphosis.util.geometry.LoadedBlockShapes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.AABB;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.*;
import java.util.stream.Collectors;

public record VesselObject(UUID id, UUID owner, ResourceLocation profile, VesselProfiles.Vessel tissue, VesselPath path,
						   List<SpatialAttachment> anchors, List<SupportContact> contacts, float integrity, int topologyVersion, int geometryVersion,
						   Optional<DyeColor> dye, VesselWall wall)
		implements WorldObject.Interactable, WorldObject.Damageable, WorldObject.Attachable, WorldObject.Adaptive, SpatialAttachment.PathHost
{
	public static final int MAX_ANCHORS = 12;
	public static final MapCodec<VesselObject> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
			UUIDUtil.CODEC.fieldOf("id").forGetter(VesselObject :: id),
			UUIDUtil.CODEC.fieldOf("owner").forGetter(VesselObject :: owner),
			ResourceLocation.CODEC.fieldOf("profile").forGetter(VesselObject :: profile),
			VesselProfiles.Vessel.CODEC.fieldOf("tissue").forGetter(VesselObject :: tissue),
			VesselPath.CODEC.fieldOf("path").forGetter(VesselObject :: path),
			SpatialAttachment.CODEC.sizeLimitedListOf(MAX_ANCHORS).fieldOf("anchors").forGetter(VesselObject :: anchors),
			SupportContact.CODEC.sizeLimitedListOf(256).fieldOf("supports").forGetter(VesselObject :: contacts),
			Codec.floatRange(0, 1000).fieldOf("integrity").forGetter(VesselObject :: integrity),
			Codec.intRange(1, Integer.MAX_VALUE).fieldOf("topology_version").forGetter(VesselObject :: topologyVersion),
			Codec.intRange(1, Integer.MAX_VALUE).fieldOf("geometry_version").forGetter(VesselObject :: geometryVersion),
			DyeColor.CODEC.optionalFieldOf("dye").forGetter(VesselObject :: dye),
			VesselWall.CODEC.optionalFieldOf("wall", VesselWall.OPEN).forGetter(VesselObject :: wall)).
			apply(instance, VesselObject :: new));

	public VesselObject
	{
		anchors = List.copyOf(anchors);
		contacts = List.copyOf(contacts);
		if (anchors.size() < 2 || anchors.size() > MAX_ANCHORS || contacts.size() > 256 ||
				path.radius() != tissue.radius() || !(integrity > 0 && integrity <= tissue.integrity()) || topologyVersion < 1 || geometryVersion < 1)
			throw new IllegalArgumentException("Invalid vessel state");
	}

	@Override
	public WorldObjectType<VesselObject> type()
	{
		return VesselTypeReg.VESSEL.get();
	}

	@Override
	public VesselPath geometry()
	{
		return this.path;
	}

	@Override
	public List<SpatialAttachment> attachments()
	{
		return this.anchors;
	}

	@Override
	public Optional<AttachmentTypes.Policy> attachmentPolicy()
	{
		return Optional.of(AttachmentTypes.REMOVE_INVALID.get());
	}

	@Override
	public Optional<SpatialAttachment.Frame> along(double distance, double roll)
	{
		return this.path.along(distance, roll);
	}

	@Override
	public Set<BlockPos> supports()
	{
		return this.contacts.stream().map(SupportContact :: block).collect(Collectors.toUnmodifiableSet());
	}

	@Override
	public boolean isSupported(ServerLevel level, BlockPos position)
	{
		for (SpatialAttachment attachment : this.anchors)
			if (attachment instanceof Attachments.Surface surface && surface.block().equals(position) && surface.frame(level).isEmpty())
				return false;
		return LoadedBlockShapes.collision(level, position).filter(shape -> !shape.isEmpty()).
				filter(shape ->
				{
					double minimum = this.path.radius() * this.path.radius() - 1.0e-10;
					double maximum = this.path.radius() + VesselConstruction.SUPPORT_GAP;
					Vec3 origin = Vec3.atLowerCornerOf(position);
					for (SupportContact contact : this.contacts)
					{
						if (!contact.block().equals(position))
							continue;
						Vec3 local = contact.point().subtract(origin);
						double distance = shape.closestPointTo(local).map(local :: distanceToSqr).orElse(Double.POSITIVE_INFINITY);
						if (distance < minimum || distance > maximum * maximum)
							return false;
					}
					return VesselConstruction.supportAllowed(level, position, this.tissue.surfaceRule());
				}).isPresent();
	}

	@Override
	public boolean intersects(AABB box)
	{
		List<Vec3> points = this.path.points();
		for (int i = 1; i < points.size(); i++)
			if (GeometryDistances.segmentToBoxSquared(points.get(i - 1), points.get(i), box) < this.path.radius() * this.path.radius() - 1e-10)
				return true;
		return false;
	}

	@Override
	public boolean repair(ObjectContext context)
	{
		return VesselConstruction.repair(context, this);
	}

	@Override
	public boolean accepts(Action action)
	{
		return action == Action.SELECT || action == Action.DESTROY || action == Action.USE || action == Action.EDIT;
	}

	@Override
	public boolean accepts(Action action, ItemStack stack)
	{
		if (action == Action.EDIT)
			return VesselTool.isWrench(stack) && VesselTool.mode(stack) == VesselTool.Mode.NORMAL;
		if (action == Action.USE && stack.getItem() instanceof DyeItem)
			return true;
		return action == Action.SELECT || VesselTool.isWrench(stack) &&
				(action == Action.DESTROY || action == Action.USE &&
						(VesselTool.mode(stack) == VesselTool.Mode.RECEPTOR || VesselTool.mode(stack) == VesselTool.Mode.NODE));
	}

	@Override
	public boolean canInteract(Action action, PlayerInteraction interaction)
	{
		ServerPlayer player = interaction.player();
		if (action == Action.USE && player.getMainHandItem().getItem() instanceof DyeItem && !player.mayBuild())
			return false;
		return action == Action.SELECT || player.hasPermissions(2) || player.getUUID().equals(this.owner);
	}

	@Override
	public void interact(Action action, PlayerInteraction interaction)
	{
		if (action == Action.DESTROY)
			interaction.context().objects().remove(this.id, interaction.context().revision());
		else if (action == Action.EDIT)
		{
			ServerLevel level = interaction.context().level();
			NetworkEngine.sendToPlayer(interaction.player(), new S2CVesselWall(level.dimension().location(), this.id,
					interaction.context().revision(), this.path.distanceAt(interaction.hit()), this.wall, InteractionCatalog.get(level).wallGroups()));
		}
		else if (action == Action.USE)
		{
			ItemStack stack = interaction.player().getMainHandItem();
			if (stack.getItem() instanceof DyeItem dyeItem)
				dye(dyeItem.getDyeColor(), stack, interaction);
			else if (VesselTool.mode(stack) == VesselTool.Mode.NODE)
				VesselTool.selectSplice(interaction.player(), this, interaction.context().revision(), interaction.hit());
			else
				ReceptorTool.place(interaction.player(), this, interaction.hit());
		}
		else
			interaction.player().displayClientMessage(Component.translatable(Database.GUI.WorldObjects.VESSEL_SELECTED,
					String.format(Locale.ROOT, "%.2f", this.path.length()), this.integrity), true);
	}

	public VesselObject withWall(VesselWall wall)
	{
		return new VesselObject(this.id, this.owner, this.profile, this.tissue, this.path, this.anchors, this.contacts,
				this.integrity, this.topologyVersion, this.geometryVersion, this.dye, wall);
	}

	private void dye(DyeColor color, ItemStack stack, PlayerInteraction interaction)
	{
		if (this.dye.orElse(null) == color)
			return;

		WorldObject.ObjectContext context = interaction.context();
		VesselObject painted = new VesselObject(this.id, this.owner, this.profile, this.tissue, this.path,
				this.anchors, this.contacts, this.integrity, this.topologyVersion, this.geometryVersion, Optional.of(color), this.wall);
		if (context.objects().replace(painted, context.revision()).isPresent())
		{
			stack.consume(1, interaction.player());
			context.level().playSound(null, BlockPos.containing(interaction.hit()), SoundEvents.DYE_USE, SoundSource.BLOCKS, 1, 1);
		}
	}

	@Override
	public void damage(ObjectContext context, DamageSource source, float amount)
	{
		if (amount >= this.integrity)
			context.objects().remove(this.id, context.revision());
		else
			context.objects().replace(new VesselObject(this.id, this.owner, this.profile, this.tissue, this.path,
					this.anchors, this.contacts, this.integrity - amount, this.topologyVersion, this.geometryVersion, this.dye, this.wall), context.revision());
	}

	public record SupportContact(BlockPos block, Vec3 point)
	{
		public static final Codec<SupportContact> CODEC = RecordCodecBuilder.create(instance -> instance.group(
				BlockPos.CODEC.fieldOf("block").forGetter(SupportContact :: block),
				Vec3.CODEC.fieldOf("point").forGetter(SupportContact :: point)).
				apply(instance, SupportContact :: new));
	}
}
