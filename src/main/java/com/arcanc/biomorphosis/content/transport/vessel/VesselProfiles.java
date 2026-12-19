/**
 * @author ArcAnc
 * Created at: 16.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.transport.vessel;

import com.arcanc.biomorphosis.util.Database;
import com.arcanc.biomorphosis.util.helper.DatapackDefinitions;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.*;

public final class VesselProfiles
{
	public static final ResourceLocation DEFAULT = Database.Vessels.DEFAULT_PROFILE;
	public static final ResourceLocation SOLID_SURFACE = Database.Vessels.COLLISION_SURFACE;
	public static final ResourceKey<Registry<SurfaceRule>> SURFACE_RULE_KEY = ResourceKey.createRegistryKey(Database.Vessels.SURFACE_RULE_REGISTRY);
	private static final DeferredRegister<SurfaceRule> RULES = DeferredRegister.create(SURFACE_RULE_KEY, Database.MOD_ID);
	public static final Registry<SurfaceRule> SURFACE_RULES = RULES.makeRegistry(builder -> builder.sync(true));
	private static final Codec<ResourceLocation> RULE_ID = ResourceLocation.CODEC.validate(id ->
			SURFACE_RULES.containsKey(id) ? DataResult.success(id) :
					DataResult.error(() -> "Unknown vessel surface rule " + id));
	private static final int MAX_PROFILES = 1024;
	private static final Catalog EMPTY = new Catalog(Map.of(), Map.of(), Map.of());
	private static final Map<ResourceManager, Catalog> CATALOGS = Collections.synchronizedMap(new WeakHashMap<>());

	static
	{
		RULES.register(SOLID_SURFACE.getPath(), () -> (level, position, state) -> true);
	}

	private VesselProfiles()
	{
	}

	public static void register(IEventBus bus)
	{
		RULES.register(bus);
	}

	public static Optional<Vessel> vessel(ServerLevel level, ResourceLocation id)
	{
		return Optional.ofNullable(catalog(level).vessels().get(id));
	}

	public static Optional<Node> node(ServerLevel level, ResourceLocation id)
	{
		return Optional.ofNullable(catalog(level).nodes().get(id));
	}

	public static Peristalsis peristalsis(ServerLevel level)
	{
		return catalog(level).peristalsis().getOrDefault(DEFAULT, Peristalsis.DEFAULTS);
	}

	private static Catalog catalog(ServerLevel level)
	{
		return CATALOGS.getOrDefault(level.getServer().getResourceManager(), EMPTY);
	}

	public static void addReloadListener(AddReloadListenerEvent event)
	{
		event.addListener(new SimplePreparableReloadListener<Catalog>()
		{
			@Override
			protected Catalog prepare(ResourceManager resources, ProfilerFiller profiler)
			{
				return new Catalog(load(resources, Database.Vessels.VESSEL_PROFILES, Vessel.CODEC),
						load(resources, Database.Vessels.TROPHIC_NODE_PROFILES, Node.CODEC),
						load(resources, Database.Vessels.PERISTALTIC_PROFILES, Peristalsis.CODEC));
			}

			@Override
			protected void apply(Catalog catalog, ResourceManager resources, ProfilerFiller profiler)
			{
				CATALOGS.put(resources, catalog);
			}
		});
	}

	private static <T> Map<ResourceLocation, T> load(ResourceManager resources, String folder, Codec<T> codec)
	{
		Map<ResourceLocation, T> decoded = DatapackDefinitions.load(resources, folder, codec, JsonOps.INSTANCE, MAX_PROFILES);
		if (!decoded.containsKey(DEFAULT))
			throw new IllegalArgumentException("Missing valid " + folder + " profile " + DEFAULT);
		return decoded;
	}

	@FunctionalInterface
	public interface SurfaceRule
	{
		boolean allows(ServerLevel level, BlockPos position, BlockState state);
	}

	public record Animation(float resting, float expansion, float contraction, float relaxation,
							float expansionWidth, float contractionWidth, float contractionOffset, float relaxationOffset)
	{
		static final Codec<Animation> CODEC = RecordCodecBuilder.create(instance -> instance.group(
				Codec.floatRange(0f, 0.1f).fieldOf("resting").forGetter(Animation :: resting),
				Codec.floatRange(0f, 0.78f).fieldOf("expansion").forGetter(Animation :: expansion),
				Codec.floatRange(0f, 0.65f).fieldOf("contraction").forGetter(Animation :: contraction),
				Codec.floatRange(0f, 0.2f).fieldOf("relaxation").forGetter(Animation :: relaxation),
				Codec.floatRange(0.05f, 2f).fieldOf("expansion_width").forGetter(Animation :: expansionWidth),
				Codec.floatRange(0.05f, 2f).fieldOf("contraction_width").forGetter(Animation :: contractionWidth),
				Codec.floatRange(0.05f, 2f).fieldOf("contraction_offset").forGetter(Animation :: contractionOffset),
				Codec.floatRange(0.05f, 2f).fieldOf("relaxation_offset").forGetter(Animation :: relaxationOffset)).
				apply(instance, Animation :: new));
	}

	public record Vessel(double radius, float integrity, ResourceLocation surfaceRule,
						 double maintenance, double movementCost, double speed, double volumePerBlock, Animation animation, List<ResourceLocation> tags)
	{
		public static final Codec<Vessel> CODEC = RecordCodecBuilder.create(instance -> instance.group(
				Codec.doubleRange(0.025, 0.06).fieldOf("radius").forGetter(Vessel :: radius),
				Codec.floatRange(1, 1000).fieldOf("integrity").forGetter(Vessel :: integrity),
				RULE_ID.fieldOf("surface_rule").forGetter(Vessel :: surfaceRule),
				Codec.doubleRange(0, 1024).optionalFieldOf("maintenance_per_block", 0.075).forGetter(Vessel :: maintenance),
				Codec.doubleRange(0.0001, 1024).optionalFieldOf("movement_cost", 0.35).forGetter(Vessel :: movementCost),
				Codec.doubleRange(0.01, 1).optionalFieldOf("speed", 0.2).forGetter(Vessel :: speed),
				Codec.doubleRange(0.001, 1000000).optionalFieldOf("volume_per_block", 12d).forGetter(Vessel :: volumePerBlock),
				Animation.CODEC.fieldOf("animation").forGetter(Vessel :: animation),
				ResourceLocation.CODEC.sizeLimitedListOf(32).optionalFieldOf("tags", List.of()).forGetter(Vessel :: tags)).
				apply(instance, Vessel :: new));

		public Vessel
		{
			tags = List.copyOf(tags);
		}
	}

	public record Node(double radius, float integrity, ResourceLocation surfaceRule, int ports, int capacity)
	{
		public static final Codec<Node> CODEC = RecordCodecBuilder.create(instance -> instance.group(
				Codec.doubleRange(0.125, 0.1875).fieldOf("radius").forGetter(Node :: radius),
				Codec.floatRange(1, 1000).fieldOf("integrity").forGetter(Node :: integrity),
				RULE_ID.fieldOf("surface_rule").forGetter(Node :: surfaceRule),
				Codec.intRange(2, 16).fieldOf("ports").forGetter(Node :: ports),
				Codec.intRange(0, 1000).fieldOf("capacity").forGetter(Node :: capacity)).
				apply(instance, Node :: new));
	}

	public record Peristalsis(double transmitterPower, double admissionPower)
	{
		private static final Peristalsis DEFAULTS = new Peristalsis(20, 0.25);
		private static final Codec<Peristalsis> CODEC = RecordCodecBuilder.create(instance -> instance.group(
				Codec.doubleRange(0.001, 1024).fieldOf("transmitter_power").forGetter(Peristalsis :: transmitterPower),
				Codec.doubleRange(0, 1024).fieldOf("minimum_admission_power").forGetter(Peristalsis :: admissionPower)).
				apply(instance, Peristalsis :: new));
	}

	private record Catalog(Map<ResourceLocation, Vessel> vessels, Map<ResourceLocation, Node> nodes,
						   Map<ResourceLocation, Peristalsis> peristalsis)
	{
	}
}
