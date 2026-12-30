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
import com.arcanc.biomorphosis.content.registration.VesselTypeReg;
import com.arcanc.biomorphosis.content.transport.TransportResource;
import com.arcanc.biomorphosis.util.Database;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.Unmodifiable;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiPredicate;
import java.util.function.Function;

public final class InteractionEffects
{
	private static final MapCodec<String> PARTICIPANT = InteractionCodecs.NAME.fieldOf("participant");

	private static final Definition<Quantity> CONSUME = new Definition<>(
			Database.Interactions.CONSUME, Quantity.CODEC, quantity -> Set.of(quantity.participant()),
			(quantity, plan) -> plan.consume(quantity.participant(), quantity.amount()));
	private static final Definition<Create> CREATE_CARGO = new Definition<>(
			Database.Interactions.CREATE_CARGO, Create.CODEC, create -> references(create.origin(), create.route().recipientOf()),
			(create, plan) -> plan.product(create.resource(), create.origin(), create.route()));
	private static final Definition<ChangeAmount> CHANGE_AMOUNT = new Definition<>(
			Database.Interactions.CHANGE_AMOUNT, ChangeAmount.CODEC, change -> Set.of(change.participant()),
			(change, plan) -> plan.changeAmount(change.participant(), change.delta()));
	private static final Definition<Components> CHANGE_COMPONENTS = new Definition<>(
			Database.Interactions.CHANGE_COMPONENTS, Components.CODEC, change -> Set.of(change.participant()),
			(change, plan) -> plan.components(change.participant(), change.patch()));
	private static final Definition<Merge> MERGE = new Definition<>(
			Database.Interactions.MERGE, Merge.CODEC, merge -> references(Optional.of(merge.into()), Optional.of(merge.from())),
			(merge, plan) -> plan.merge(merge.into(), merge.from()));
	private static final Definition<Split> SPLIT = new Definition<>(
			Database.Interactions.SPLIT,
			Split.CODEC, split -> references(Optional.of(split.participant()), split.route().recipientOf()),
			(split, plan) -> plan.split(split.participant(), split.amount(), split.route()));
	private static final Definition<Damage> DAMAGE_OBJECT = new Definition<>(
			Database.Interactions.DAMAGE_OBJECT, Damage.CODEC, damage -> Set.of(damage.participant()),
			(damage, plan) -> plan.participant(damage.participant()).filter(actor ->
					actor instanceof InteractionParticipant.ObjectView view && view.damageable()).isPresent() &&
					plan.impact(damage.participant(), damage.damage(), false));
	private static final Definition<String> RUPTURE_VESSEL = new Definition<>(
			Database.Interactions.RUPTURE_VESSEL, PARTICIPANT, Set :: of,
			(role, plan) -> plan.participant(role).filter(actor ->
					actor instanceof InteractionParticipant.ObjectView view && view.type() == VesselTypeReg.VESSEL.get()).isPresent() &&
					plan.impact(role, 0, true));
	private static final Definition<Damage> DAMAGE_SHELL = new Definition<>(
			Database.Interactions.DAMAGE_SHELL, Damage.CODEC, damage -> Set.of(damage.participant()),
			(damage, plan) -> plan.participant(damage.participant()).filter(InteractionParticipant.ShellView.class :: isInstance).isPresent() &&
					plan.impact(damage.participant(), damage.damage(), false));
	private static final Definition<String> OPEN_SHELL = new Definition<>(
			Database.Interactions.OPEN_SHELL, PARTICIPANT, Set :: of,
			(role, plan) -> plan.participant(role).filter(InteractionParticipant.ShellView.class :: isInstance).isPresent() &&
					plan.impact(role, 0, true));
	private static final Definition<Quantity> RELEASE = new Definition<>(
			Database.Interactions.RELEASE, Quantity.CODEC, quantity -> Set.of(quantity.participant()),
			(quantity, plan) -> plan.release(quantity.participant(), quantity.amount()));
	private static final Definition<Tool> FELL_TREE = new Definition<>(
			Database.Interactions.FELL_TREE, Tool.CODEC, tool -> Set.of(tool.item(), tool.block()),
			(tool, plan) -> plan.fellTree(tool.item(), tool.block()));
	private static final Definition<Tool> USE_ITEM_ABILITY = new Definition<>(
			Database.Interactions.USE_ITEM_ABILITY, Tool.CODEC, tool -> Set.of(tool.item(), tool.block()),
			(tool, plan) -> plan.useItemAbility(tool.item(), tool.block()));
	private static final Definition<String> RANDOM_TICK_BLOCK = new Definition<>(
			Database.Interactions.RANDOM_TICK_BLOCK, PARTICIPANT, Set :: of,
			(role, plan) -> plan.participant(role).orElse(null) instanceof InteractionParticipant.BlockView block &&
					block.state().isRandomlyTicking() &&
					plan.defer(new InteractionExecutionPlan.ExternalStep(block :: present, level -> randomTickBlock(level, block))));
	private static final Definition<Direction> CHANGE_DIRECTION = new Definition<>(
			Database.Interactions.CHANGE_DIRECTION, Direction.CODEC, change -> Set.of(change.participant()),
			(change, plan) -> plan.redirect(change.participant(),
					new InteractionRouting.Target(Optional.of(change.direction()), Optional.empty(), Optional.empty())));
	private static final Definition<Redirect> REDIRECT = new Definition<>(
			Database.Interactions.REDIRECT,
			Redirect.CODEC, change -> references(Optional.of(change.participant()), change.target().recipientOf()),
			(change, plan) -> plan.redirect(change.participant(), change.target()));
	private static final Definition<Sound> SOUND = new Definition<>(
			Database.Interactions.SOUND, Sound.CODEC, sound -> Set.of(),
			(sound, plan) -> plan.present(new Presentation.Sound(sound.sound(), sound.volume(), sound.pitch())));
	private static final Definition<Particles> PARTICLES = new Definition<>(
			Database.Interactions.PARTICLES, Particles.CODEC, particles -> Set.of(),
			(particles, plan) -> plan.present(new Presentation.Particles(particles.particles(), particles.count(), particles.spread())));

	private InteractionEffects()
	{
	}

	public static void register()
	{
		WorldAction.register();
		List.of(CONSUME, CREATE_CARGO, CHANGE_AMOUNT, CHANGE_COMPONENTS, MERGE, SPLIT, DAMAGE_OBJECT, RUPTURE_VESSEL,
				DAMAGE_SHELL, OPEN_SHELL, RELEASE, FELL_TREE, USE_ITEM_ABILITY, RANDOM_TICK_BLOCK, CHANGE_DIRECTION, REDIRECT, SOUND, PARTICLES).
				forEach(Definition :: register);
	}
	
	public static @Unmodifiable InteractionEffect consume(InteractionReaction.Role participant)
	{
		return consume(participant, participant.amount());
	}

	public static @Unmodifiable InteractionEffect consume(InteractionReaction.Role participant, int amount)
	{
		return CONSUME.create(new Quantity(participant.name(), amount));
	}

	public static @Unmodifiable InteractionEffect createCargo(TransportResource resource, InteractionReaction.Role origin)
	{
		return createCargo(resource, Optional.of(origin), InteractionRouting.Target.DEFAULT);
	}

	public static @Unmodifiable InteractionEffect createCargo(TransportResource resource, Optional<InteractionReaction.Role> origin,
												InteractionRouting.Target route)
	{
		return CREATE_CARGO.create(new Create(resource, origin.map(InteractionReaction.Role :: name), route));
	}

	public static @Unmodifiable InteractionEffect changeAmount(InteractionReaction.Role participant, int delta)
	{
		return CHANGE_AMOUNT.create(new ChangeAmount(participant.name(), delta));
	}

	public static @Unmodifiable InteractionEffect changeComponents(InteractionReaction.Role participant, DataComponentPatch patch)
	{
		return CHANGE_COMPONENTS.create(new Components(participant.name(), patch));
	}

	public static @Unmodifiable InteractionEffect merge(InteractionReaction.Role into, InteractionReaction.Role from)
	{
		return MERGE.create(new Merge(into.name(), from.name()));
	}

	public static @Unmodifiable InteractionEffect split(InteractionReaction.Role participant, int amount, InteractionRouting.Target route)
	{
		return SPLIT.create(new Split(participant.name(), amount, route));
	}

	public static @Unmodifiable InteractionEffect damageObject(InteractionReaction.Role participant, float damage)
	{
		return DAMAGE_OBJECT.create(new Damage(participant.name(), damage));
	}

	public static @Unmodifiable InteractionEffect ruptureVessel(InteractionReaction.Role participant)
	{
		return RUPTURE_VESSEL.create(participant.name());
	}

	public static @Unmodifiable InteractionEffect damageShell(InteractionReaction.Role participant, float damage)
	{
		return DAMAGE_SHELL.create(new Damage(participant.name(), damage));
	}

	public static @Unmodifiable InteractionEffect openShell(InteractionReaction.Role participant)
	{
		return OPEN_SHELL.create(participant.name());
	}

	public static @Unmodifiable InteractionEffect release(InteractionReaction.Role participant, int amount)
	{
		return RELEASE.create(new Quantity(participant.name(), amount));
	}

	public static @Unmodifiable InteractionEffect fellTree(InteractionReaction.Role axe, InteractionReaction.Role trunk)
	{
		return FELL_TREE.create(new Tool(axe.name(), trunk.name()));
	}

	public static @Unmodifiable InteractionEffect useItemAbility(InteractionReaction.Role item, InteractionReaction.Role block)
	{
		return USE_ITEM_ABILITY.create(new Tool(item.name(), block.name()));
	}

	public static @Unmodifiable InteractionEffect randomTickBlock(InteractionReaction.Role participant)
	{
		return RANDOM_TICK_BLOCK.create(participant.name());
	}

	public static @Unmodifiable InteractionEffect changeDirection(InteractionReaction.Role participant, Vec3 direction)
	{
		return CHANGE_DIRECTION.create(new Direction(participant.name(), direction));
	}

	public static @Unmodifiable InteractionEffect redirect(InteractionReaction.Role participant, InteractionRouting.Target target)
	{
		return REDIRECT.create(new Redirect(participant.name(), target));
	}

	public static @Unmodifiable InteractionEffect sound(Holder<SoundEvent> sound, float volume, float pitch)
	{
		return SOUND.create(new Sound(sound, volume, pitch));
	}

	public static @Unmodifiable InteractionEffect particles(ParticleOptions particles, int count, double spread)
	{
		return PARTICLES.create(new Particles(particles, count, spread));
	}

	private static boolean randomTickBlock(ServerLevel level, InteractionParticipant.BlockView block)
	{
		if (!block.present(level))
			return false;
		block.state().randomTick(level, block.pos(), level.getRandom());
		return true;
	}

	private static Set<String> references(Optional<String> first, Optional<String> second)
	{
		Set<String> references = new HashSet<>(2);
		first.ifPresent(references :: add);
		second.ifPresent(references :: add);
		return references;
	}

	private record Definition<D>(ResourceLocation id, MapCodec<D> codec, Function<D, Set<String>> roles,
								 BiPredicate<D, InteractionExecutionPlan> build)
	{
		private Value<D> create(D data)
		{
			return new Value<>(this, data);
		}

		private void register()
		{
			InteractionTypeReg.effect(this.id, () -> new InteractionEffect.Type<>(this.codec.xmap(this :: create, Value :: data)));
		}
	}

	private record Value<D>(Definition<D> definition, D data) implements InteractionEffect
	{
		@Override
		public InteractionEffect.Type<?> type()
		{
			return InteractionTypeReg.EFFECTS.get(this.definition.id());
		}

		@Override
		public Set<String> references()
		{
			return this.definition.roles().apply(this.data);
		}

		@Override
		public boolean plan(InteractionExecutionPlan plan)
		{
			return this.definition.build().test(this.data, plan);
		}
	}

	private record Tool(String item, String block)
	{
		private static final MapCodec<Tool> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
				InteractionCodecs.NAME.fieldOf("item").forGetter(Tool :: item),
				InteractionCodecs.NAME.fieldOf("block").forGetter(Tool :: block)).apply(instance, Tool :: new));
	}

	private record Quantity(String participant, int amount)
	{
		private static final MapCodec<Quantity> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
				PARTICIPANT.forGetter(Quantity :: participant),
				InteractionCodecs.AMOUNT.fieldOf("amount").forGetter(Quantity :: amount)).apply(instance, Quantity :: new));
	}

	private record Create(TransportResource resource, Optional<String> origin, InteractionRouting.Target route)
	{
		private static final MapCodec<Create> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
				TransportResource.CODEC.fieldOf("resource").forGetter(Create :: resource),
				InteractionCodecs.NAME.optionalFieldOf("origin").forGetter(Create :: origin),
				InteractionRouting.Target.CODEC.optionalFieldOf("route", InteractionRouting.Target.DEFAULT).forGetter(Create :: route)).
				apply(instance, Create :: new));
	}

	private record ChangeAmount(String participant, int delta)
	{
		private static final MapCodec<ChangeAmount> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
				PARTICIPANT.forGetter(ChangeAmount :: participant),
				Codec.INT.fieldOf("delta").forGetter(ChangeAmount :: delta)).apply(instance, ChangeAmount :: new));
	}

	private record Components(String participant, DataComponentPatch patch)
	{
		private static final MapCodec<Components> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
				PARTICIPANT.forGetter(Components :: participant),
				DataComponentPatch.CODEC.fieldOf("components").forGetter(Components :: patch)).apply(instance, Components :: new));
	}

	private record Merge(String into, String from)
	{
		private static final MapCodec<Merge> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
				InteractionCodecs.NAME.fieldOf("into").forGetter(Merge :: into),
				InteractionCodecs.NAME.fieldOf("from").forGetter(Merge :: from)).apply(instance, Merge :: new));
	}

	private record Split(String participant, int amount, InteractionRouting.Target route)
	{
		private static final MapCodec<Split> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
				PARTICIPANT.forGetter(Split :: participant),
				InteractionCodecs.AMOUNT.fieldOf("amount").forGetter(Split :: amount),
				InteractionRouting.Target.CODEC.optionalFieldOf("route", InteractionRouting.Target.DEFAULT).forGetter(Split :: route)).
				apply(instance, Split :: new));
	}

	private record Damage(String participant, float damage)
	{
		private static final MapCodec<Damage> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
				PARTICIPANT.forGetter(Damage :: participant),
				Codec.floatRange(0.001f, 1_000_000f).fieldOf("damage").forGetter(Damage :: damage)).apply(instance, Damage :: new));
	}

	private record Direction(String participant, Vec3 direction)
	{
		private static final MapCodec<Direction> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
				PARTICIPANT.forGetter(Direction :: participant),
				InteractionRouting.DIRECTION.fieldOf("direction").forGetter(Direction :: direction)).apply(instance, Direction :: new));
	}

	private record Redirect(String participant, InteractionRouting.Target target)
	{
		private static final MapCodec<Redirect> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
				PARTICIPANT.forGetter(Redirect :: participant),
				InteractionRouting.Target.CODEC.fieldOf("route").forGetter(Redirect :: target)).apply(instance, Redirect :: new));
	}

	private record Sound(Holder<SoundEvent> sound, float volume, float pitch)
	{
		private static final MapCodec<Sound> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
				BuiltInRegistries.SOUND_EVENT.holderByNameCodec().fieldOf("sound").forGetter(Sound :: sound),
				Codec.floatRange(0, 4).optionalFieldOf("volume", 1f).forGetter(Sound :: volume),
				Codec.floatRange(0.01f, 4).optionalFieldOf("pitch", 1f).forGetter(Sound :: pitch)).apply(instance, Sound :: new));
	}

	private record Particles(ParticleOptions particles, int count, double spread)
	{
		private static final MapCodec<Particles> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
				ParticleTypes.CODEC.fieldOf("particle").forGetter(Particles :: particles),
				Codec.intRange(1, 64).optionalFieldOf("count", 4).forGetter(Particles :: count),
				Codec.doubleRange(0, 2).optionalFieldOf("spread", 0.1).forGetter(Particles :: spread)).apply(instance, Particles :: new));
	}
}
