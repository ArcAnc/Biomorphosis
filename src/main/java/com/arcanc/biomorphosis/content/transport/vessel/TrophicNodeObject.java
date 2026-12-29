/**
 * @author ArcAnc
 * Created at: 16.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.transport.vessel;

import com.arcanc.biomorphosis.content.gui.container_menu.SpleenMenu;
import com.arcanc.biomorphosis.content.registration.VesselTypeReg;
import com.arcanc.biomorphosis.content.worldobject.WorldObject;
import com.arcanc.biomorphosis.content.worldobject.WorldObjectManager;
import com.arcanc.biomorphosis.content.worldobject.WorldObjectSnapshot;
import com.arcanc.biomorphosis.content.worldobject.WorldObjectType;
import com.arcanc.biomorphosis.content.worldobject.attachment.Attachments;
import com.arcanc.biomorphosis.content.worldobject.attachment.SpatialAttachment;
import com.arcanc.biomorphosis.util.Database;
import com.arcanc.biomorphosis.util.geometry.Geometries;
import com.arcanc.biomorphosis.util.geometry.ObjectGeometry;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public record TrophicNodeObject(UUID id, UUID owner, Vec3 center, Attachments.Surface attachment, ResourceLocation profile,
								VesselProfiles.Node tissue, float integrity, int geometryVersion, Optional<NodeInduction.State> induction)
		implements WorldObject.Interactable, WorldObject.Damageable, WorldObject.Attachable, WorldObject.SupportDependent, SpatialAttachment.PortHost
{
	private static final double PORT_GAP = 0.008;
	public static final MapCodec<TrophicNodeObject> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
			UUIDUtil.CODEC.fieldOf("id").forGetter(TrophicNodeObject :: id),
			UUIDUtil.CODEC.fieldOf("owner").forGetter(TrophicNodeObject :: owner),
			Vec3.CODEC.fieldOf("center").forGetter(TrophicNodeObject :: center),
			Attachments.Surface.CODEC.codec().fieldOf("attachment").forGetter(TrophicNodeObject :: attachment),
			ResourceLocation.CODEC.fieldOf("profile").forGetter(TrophicNodeObject :: profile),
			VesselProfiles.Node.CODEC.fieldOf("tissue").forGetter(TrophicNodeObject :: tissue),
			Codec.floatRange(0, 1000).fieldOf("integrity").forGetter(TrophicNodeObject :: integrity),
			Codec.intRange(1, Integer.MAX_VALUE).fieldOf("geometry_version").forGetter(TrophicNodeObject :: geometryVersion),
			NodeInduction.State.CODEC.optionalFieldOf("spleen").forGetter(TrophicNodeObject :: induction)).
			apply(instance, TrophicNodeObject :: new));

	public TrophicNodeObject(UUID id, UUID owner, Vec3 center, Attachments.Surface attachment, ResourceLocation profile,
							 VesselProfiles.Node tissue, float integrity, int geometryVersion)
	{
		this(id, owner, center, attachment, profile, tissue, integrity, geometryVersion, Optional.empty());
	}

	public TrophicNodeObject
	{
		if (!(integrity > 0 && integrity <= tissue.integrity()) || geometryVersion < 1)
			throw new IllegalArgumentException("Invalid trophic node state");
	}

	@Override
	public WorldObjectType<TrophicNodeObject> type()
	{
		return VesselTypeReg.TROPHIC_NODE.get();
	}

	@Override
	public ObjectGeometry geometry()
	{
		Geometries.Sphere core = new Geometries.Sphere(this.center, this.tissue.radius());
		return this.induction.isEmpty() ? core : new Geometries.Compound(List.of(core, organ()));
	}

	public Geometries.Sphere organ()
	{
		Vec3 normal = Vec3.atLowerCornerOf(this.attachment.face().getNormal());
		return new Geometries.Sphere(this.center.add(normal.scale(this.tissue.radius() * 1.9)), this.tissue.radius() * 1.15);
	}

	@Override
	public List<SpatialAttachment> attachments()
	{
		return List.of(this.attachment);
	}

	@Override
	public Set<BlockPos> supports()
	{
		return Set.of(this.attachment.block());
	}

	@Override
	public boolean isSupported(ServerLevel level, BlockPos position)
	{
		return this.attachment.frame(level).filter(frame -> frame.position().
				add(frame.forward().scale(this.tissue.radius() + PORT_GAP)).
				distanceToSqr(this.center) < 1.0e-8).isPresent() &&
				VesselConstruction.supportAllowed(level, position, this.tissue.surfaceRule());
	}

	@Override
	public Optional<SpatialAttachment.Frame> port(int index, double clearance)
	{
		if (index < 0 || index >= this.tissue.ports() || !(clearance >= 0 && clearance <= 1))
			return Optional.empty();
		Vec3 outward = Vec3.atLowerCornerOf(this.attachment.face().getNormal());
		SpatialAttachment.Frame axes = SpatialAttachment.Frame.oriented(this.center, outward, 0);
		double angle = 2 * Math.PI * index / this.tissue.ports();
		double height = (index % 2 == 0 ? 0.22 : 0.41);
		Vec3 direction = axes.up().scale(Math.cos(angle)).
				add(outward.cross(axes.up()).scale(Math.sin(angle))).
				add(outward.scale(height)).normalize();
		Vec3 point = this.center.add(direction.scale(this.tissue.radius() + clearance + PORT_GAP));
		return Optional.of(SpatialAttachment.Frame.oriented(point, direction, 0));
	}

	int closestPort(Vec3 hit)
	{
		int best = 0;
		double distance = Double.POSITIVE_INFINITY;
		for (int index = 0; index < this.tissue.ports(); index++)
		{
			double current = port(index, 0).orElseThrow().position().distanceToSqr(hit);
			if (current < distance)
			{
				best = index;
				distance = current;
			}
		}
		return best;
	}

	public List<WorldObjectSnapshot> connections(WorldObjectManager objects, int port)
	{
		return objects.dependents(this.id).stream().
				filter(snapshot -> snapshot.object() instanceof VesselObject vessel &&
						vessel.anchors().stream().anyMatch(attachment -> attachment instanceof Attachments.Port linked &&
								linked.object().equals(this.id) && linked.index() == port && linked.geometryVersion() == this.geometryVersion)).
				toList();
	}

	@Override
	public boolean accepts(Action action)
	{
		return true;
	}

	@Override
	public boolean accepts(Action action, ItemStack stack)
	{
		if (this.induction.isPresent() && (action == Action.USE && stack.isEmpty() ||
				action == Action.EDIT && VesselTool.isWrench(stack) && VesselTool.mode(stack) == VesselTool.Mode.NORMAL))
			return true;
		return action == Action.SELECT || VesselTool.isWrench(stack) &&
				(action == Action.DESTROY || VesselTool.mode(stack) == VesselTool.Mode.VESSEL);
	}

	@Override
	public boolean accepts(Action action, ItemStack stack, RegistryAccess registries)
	{
		return accepts(action, stack) || action == Action.USE && this.induction.isEmpty() &&
				!VesselTool.isWrench(stack) && NodeInduction.matches(registries, stack);
	}

	@Override
	public boolean canInteract(Action action, PlayerInteraction interaction)
	{
		return action == Action.SELECT || interaction.player().hasPermissions(2) || interaction.player().getUUID().equals(this.owner);
	}

	@Override
	public void interact(Action action, PlayerInteraction interaction)
	{
		ServerPlayer player = interaction.player();
		ItemStack stack = player.getMainHandItem();
		WorldObject.ObjectContext context = interaction.context();
		if (action == Action.USE && !VesselTool.isWrench(stack))
		{
			if (this.induction.isPresent())
			{
				SpleenInventory inventory = new SpleenInventory(context.level(), this);
				player.openMenu(new SimpleMenuProvider((id, slots, owner) -> new SpleenMenu(id, slots, inventory),
						Component.translatable(Database.GUI.Construction.SPLEEN_TITLE)));
			}
			else if (player.mayBuild() && NodeInduction.matches(player.registryAccess(), stack) &&
					isSupported(context.level(), this.attachment.block()) &&
					VesselConstruction.fitsOrgan(context.level(), this, pos -> context.level().mayInteract(player, pos)))
			{
				NodeInduction.State state = new NodeInduction.State(player.isCreative() ? Optional.empty() : Optional.of(stack.copyWithCount(1)));
				if (specialize(context, Optional.of(state)))
					stack.consume(1, player);
			}
			else
				player.displayClientMessage(Component.translatable(Database.GUI.Construction.SPLEEN_BLOCKED), true);
			return;
		}
		if (action == Action.EDIT && this.induction.isPresent() && VesselTool.isWrench(stack) &&
				VesselTool.mode(stack) == VesselTool.Mode.NORMAL)
		{
			if (new SpleenInventory(context.level(), this).occupied() > 0)
				player.displayClientMessage(Component.translatable(Database.GUI.Construction.SPLEEN_OCCUPIED), true);
			else if (player.mayBuild() && specialize(context, Optional.empty()))
				this.induction.get().refund().ifPresent(item -> player.getInventory().placeItemBackInInventory(item.copy()));
			return;
		}
		int port = closestPort(interaction.hit());
		switch (action)
		{
			case SELECT -> interaction.player().displayClientMessage(Component.translatable(Database.GUI.WorldObjects.NODE_SELECTED,
					port + 1, this.tissue.ports(), this.integrity), true);
			case DESTROY -> interaction.context().objects().remove(this.id, interaction.context().revision());
			case USE, EDIT -> VesselTool.selectPort(interaction.player(), this, port, action == Action.EDIT);
		}
	}

	private boolean specialize(ObjectContext context, Optional<NodeInduction.State> state)
	{
		TrophicNodeObject node = new TrophicNodeObject(this.id, this.owner, this.center, this.attachment,
				this.profile, this.tissue, this.integrity, this.geometryVersion, state);
		return context.objects().replace(node, context.revision()).isPresent();
	}

	@Override
	public void damage(ObjectContext context, DamageSource source, float amount)
	{
		if (amount >= this.integrity)
			context.objects().remove(this.id, context.revision());
		else
			context.objects().replace(new TrophicNodeObject(this.id, this.owner, this.center, this.attachment,
					this.profile, this.tissue, this.integrity - amount, this.geometryVersion, this.induction), context.revision());
	}
}
