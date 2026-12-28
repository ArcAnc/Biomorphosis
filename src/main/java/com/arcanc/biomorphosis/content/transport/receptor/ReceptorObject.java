/**
 * @author ArcAnc
 * Created at: 16.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.transport.receptor;

import com.arcanc.biomorphosis.content.transport.vessel.VesselTool;
import com.arcanc.biomorphosis.content.worldobject.WorldObject;
import com.arcanc.biomorphosis.content.worldobject.WorldObjectType;
import com.arcanc.biomorphosis.content.worldobject.attachment.AttachmentTypes;
import com.arcanc.biomorphosis.content.worldobject.attachment.Attachments;
import com.arcanc.biomorphosis.content.worldobject.attachment.SpatialAttachment;
import com.arcanc.biomorphosis.util.geometry.Geometries;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public record ReceptorObject(UUID id, UUID owner, Attachments.Along anchor, Vec3 center, Vec3 radial,
							 ReceptorConfiguration configuration) implements WorldObject.Attachable, WorldObject.Interactable
{
	public static final double RADIUS = 0.048;
	// Saved centers are measured from the vessel wall using the original receptor offset.
	private static final double ANCHOR_OFFSET = 0.105;
	private static final double WALL_INSET = 0.016;


	public static final MapCodec<ReceptorObject> CODEC = codec(ReceptorConfiguration.CODEC);
	static final MapCodec<ReceptorObject> VIEW_CODEC = codec(Codec.lazyInitialized(() -> ReceptorTypes.MODES.byNameCodec()).
			xmap(mode -> new ReceptorConfiguration(mode, ReceptorSettings.DEFAULT), ReceptorConfiguration :: mode));

	private static MapCodec<ReceptorObject> codec(Codec<ReceptorConfiguration> configuration)
	{
		return RecordCodecBuilder.mapCodec(instance -> instance.group(
				UUIDUtil.CODEC.fieldOf("id").forGetter(ReceptorObject :: id),
				UUIDUtil.CODEC.fieldOf("owner").forGetter(ReceptorObject :: owner),
				Attachments.Along.CODEC.codec().fieldOf("anchor").forGetter(ReceptorObject :: anchor),
				Vec3.CODEC.fieldOf("center").forGetter(ReceptorObject :: center),
				Vec3.CODEC.fieldOf("radial").forGetter(ReceptorObject :: radial),
				configuration.fieldOf("configuration").forGetter(ReceptorObject :: configuration)).
				apply(instance, ReceptorObject :: new));
	}

	public static ReceptorObject mount(UUID id, UUID owner, Attachments.Along anchor, SpatialAttachment.Frame frame,
									   double vesselRadius, ReceptorConfiguration configuration)
	{
		Vec3 radial = frame.up();
		Vec3 reference = frame.position().add(radial.scale(vesselRadius + ANCHOR_OFFSET));
		return new ReceptorObject(id, owner, anchor, reference, radial, configuration);
	}

	@Override
	public WorldObjectType<ReceptorObject> type()
	{
		return ReceptorTypes.RECEPTOR.get();
	}

	@Override
	public Geometries.Sphere geometry()
	{
		return new Geometries.Sphere(this.center.subtract(this.radial.scale(ANCHOR_OFFSET + WALL_INSET)), RADIUS);
	}

	public Geometries.Sphere selectionGeometry(Vec3 eye)
	{
		Geometries.Sphere sphere = geometry();
		double spread = ReceptorBloom.rangeFactor(eye.distanceToSqr(sphere.center()));
		return spread == 0 ? sphere : new Geometries.Sphere(sphere.center(), RADIUS * (1 + spread));
	}

	Vec3 interactionPoint()
	{
		return geometry().center().add(this.radial.scale(RADIUS * 0.8));
	}

	@Override
	public List<SpatialAttachment> attachments()
	{
		return List.of(this.anchor);
	}

	@Override
	public Optional<AttachmentTypes.Policy> attachmentPolicy()
	{
		return Optional.of(AttachmentTypes.REMOVE_INVALID.get());
	}

	@Override
	public boolean accepts(Action action)
	{
		return action == Action.USE || action == Action.SELECT || action == Action.DESTROY;
	}

	@Override
	public boolean accepts(Action action, ItemStack stack)
	{
		return action == Action.SELECT || accepts(action) && VesselTool.isWrench(stack);
	}

	@Override
	public boolean canInteract(Action action, PlayerInteraction interaction)
	{
		return permitted(interaction.player());
	}

	public boolean permitted(ServerPlayer player)
	{
		return this.owner.equals(player.getUUID()) || player.hasPermissions(2);
	}

	@Override
	public void interact(Action action, PlayerInteraction interaction)
	{
		if (action == Action.DESTROY)
			interaction.context().objects().remove(this.id, interaction.context().revision());
		else
			ReceptorTool.open(interaction.player(), this, interaction.context().revision());
	}

	public ReceptorObject configured(ReceptorConfiguration config)
	{
		return new ReceptorObject(this.id, this.owner, this.anchor, this.center, this.radial, config);
	}
}
