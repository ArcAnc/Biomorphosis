/**
 * @author ArcAnc
 * Created at: 16.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.transport.interaction;

import com.arcanc.biomorphosis.content.registration.InteractionTypeReg;
import com.arcanc.biomorphosis.content.transport.TransportCargo;
import com.arcanc.biomorphosis.content.transport.TransportResource;
import com.arcanc.biomorphosis.content.worldobject.WorldObjectManager;
import com.arcanc.biomorphosis.content.worldobject.WorldObjectType;
import com.arcanc.biomorphosis.util.geometry.LoadedBlockShapes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;

import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** A read-only observation. A medium must use the same key for the same participant throughout a contact. */
public interface InteractionParticipant
{
	Key key();

	default Vec3 velocity()
	{
		return Vec3.ZERO;
	}

	default Optional<TransportResource> resource()
	{
		return Optional.empty();
	}

	/** The host rechecks mutable observations before committing. Cargo ownership uses the medium's ledger. */
	default boolean present(ServerLevel level)
	{
		return true;
	}

	final class Type
	{
	}

	record Key(Type type, UUID id)
	{
	}

	record Cargo(TransportCargo cargo, Vec3 velocity, double volume) implements InteractionParticipant
	{
		@Override
		public Key key()
		{
			return new Key(InteractionTypeReg.CARGO.get(), this.cargo.id());
		}

		@Override
		public Optional<TransportResource> resource()
		{
			return Optional.of(this.cargo.resource());
		}
	}

	record ObjectView(UUID id, long revision, WorldObjectType<?> type, Optional<ResourceLocation> profile,
					  Set<ResourceLocation> profileTags, boolean damageable) implements InteractionParticipant
	{
		public ObjectView
		{
			profileTags = Set.copyOf(profileTags);
		}

		@Override
		public Key key()
		{
			return new Key(InteractionTypeReg.WORLD_OBJECT.get(), this.id);
		}
		@Override
		public boolean present(ServerLevel level)
		{
			WorldObjectManager objects = WorldObjectManager.get(level);
			return objects.isActive(this.id) && objects.find(this.id).filter(snapshot -> snapshot.revision() == this.revision).isPresent();
		}

	}

	record BlockView(BlockPos pos, BlockState state) implements InteractionParticipant
	{
		@Override
		public Key key()
		{
			return new Key(InteractionTypeReg.BLOCK.get(), new UUID(0, this.pos.asLong()));
		}
		@Override
		public boolean present(ServerLevel level)
		{
			return LoadedBlockShapes.state(level, this.pos).filter(state -> state == this.state).isPresent();
		}

	}

	record FluidView(BlockPos pos, FluidState state) implements InteractionParticipant
	{
		@Override
		public Key key()
		{
			return new Key(InteractionTypeReg.WORLD_FLUID.get(), new UUID(0, this.pos.asLong()));
		}
		@Override
		public boolean present(ServerLevel level)
		{
			return LoadedBlockShapes.state(level, this.pos).filter(state -> state.getFluidState() == this.state).isPresent();
		}

	}

	record EntityView(UUID id, Holder<EntityType<?>> entityType, Vec3 velocity) implements InteractionParticipant
	{
		@Override
		public Key key()
		{
			return new Key(InteractionTypeReg.ENTITY.get(), this.id);
		}
		@Override
		public boolean present(ServerLevel level)
		{
			return Optional.ofNullable(level.getEntity(this.id)).filter(Entity :: isAlive).isPresent();
		}

	}

	record ShellView(UUID id, ResourceLocation profile, double integrity, Map<ResourceLocation, Double> properties,
					 Vec3 velocity) implements InteractionParticipant
	{
		public ShellView
		{
			properties = Map.copyOf(properties);
		}

		@Override
		public Key key()
		{
			return new Key(InteractionTypeReg.SHELL.get(), this.id);
		}
	}
}
