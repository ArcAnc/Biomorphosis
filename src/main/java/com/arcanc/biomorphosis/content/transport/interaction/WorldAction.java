/**
 * @author ArcAnc
 * Created at: 20.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.transport.interaction;

import com.arcanc.biomorphosis.content.mutations.GenomeInstance;
import com.arcanc.biomorphosis.content.registration.DataAttachmentsReg;
import com.arcanc.biomorphosis.content.registration.InteractionTypeReg;
import com.arcanc.biomorphosis.content.registration.TransportReg;
import com.arcanc.biomorphosis.content.transport.StackResources;
import com.arcanc.biomorphosis.content.transport.TransportResource;
import com.arcanc.biomorphosis.content.transport.peristalsis.PeristalticMedium;
import com.arcanc.biomorphosis.util.Database;
import com.mojang.authlib.GameProfile;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;

import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;

/** Each operation has its own registered effect ID. Ingredients and timing belong to the reaction. */
public record WorldAction(Kind kind, String participant, Optional<String> target, int amount, float power,
				   int radius, Optional<TransportResource> output, Optional<BlockState> state,
				   Optional<MobEffectInstance> effect, Optional<ResourceLocation> gene) implements InteractionEffect
{
	private static final GameProfile AUTOMATION = new GameProfile(UUID.fromString("524eefa4-f2a9-4ca8-b4ce-2941a6fd53a8"), "[BioTransport]");

	public enum Kind
	{
		CONVERT, HARVEST, PLACE, PLANT, FERTILIZE, MINE, BRUSH, FISH, WAX, COLLECT_HONEY, COLLECT_FLUID, FILL_BUCKET, EMPTY_BUCKET,
		ABSORB_WATER, CHANGE_BLOCK, HYDRATE, EXTINGUISH, IGNITE, PRIME, PULSE, NOTE, VIBRATION,
		FEED, SHEAR, MILK, DYE, NAME, EQUIP, CURE, POTION, CLEANSE, STATUS, STRIKE, FREEZE, BURN, DOUSE, COLLECT,
		REPAIR, BURST, EXPLODE, HATCH, BOUNCE, BLINK, HEAT, SMELT, WEATHER, GROW_NORPH, STIMULATE, ABRADE;

		final ResourceLocation id = Database.rl(name().toLowerCase(Locale.ROOT));
	}

	static void register()
	{
		for (WorldAction.Kind kind : Kind.values())
			InteractionTypeReg.effect(kind.id, () -> new Type<>(codec(kind)));
	}

	private static MapCodec<WorldAction> codec(Kind kind)
	{
		return RecordCodecBuilder.<WorldAction>mapCodec(instance -> instance.group(
				InteractionCodecs.NAME.optionalFieldOf("participant", "cargo").forGetter(WorldAction :: participant),
				InteractionCodecs.NAME.optionalFieldOf("target").forGetter(WorldAction :: target),
				Codec.intRange(1, 1000000).optionalFieldOf("amount", 1).forGetter(WorldAction :: amount),
				Codec.floatRange(0, 64).optionalFieldOf("power", 1f).forGetter(WorldAction :: power),
				Codec.intRange(1, 4).optionalFieldOf("radius", 1).forGetter(WorldAction :: radius),
				TransportResource.CODEC.optionalFieldOf("output").forGetter(WorldAction :: output),
				BlockState.CODEC.optionalFieldOf("state").forGetter(WorldAction :: state),
				MobEffectInstance.CODEC.optionalFieldOf("effect").forGetter(WorldAction :: effect),
				ResourceLocation.CODEC.optionalFieldOf("gene").forGetter(WorldAction :: gene)).
				apply(instance, (role, target, amount, power, radius, output, state, effect, gene) ->
						new WorldAction(kind, role, target, amount, power, radius, output, state, effect, gene))).
				validate(WorldAction :: validate);
	}

	boolean supportsImpact()
	{
		return switch (this.kind)
		{
			case FEED, SHEAR, STRIKE, POTION, PLANT, MINE, FERTILIZE, PLACE -> this.amount == 1;
			case EXTINGUISH -> this.amount <= 1000;
			default -> false;
		};
	}

	private DataResult<WorldAction> validate()
	{
		if (this.kind == Kind.CONVERT && this.output.isEmpty())
			return DataResult.error(() -> "convert requires output");
		if (this.kind == Kind.STATUS && this.effect.isEmpty())
			return DataResult.error(() -> "status requires effect");
		if (this.kind == Kind.CHANGE_BLOCK && this.state.isEmpty())
			return DataResult.error(() -> "change_block requires state");
		if (this.kind == Kind.EXPLODE && this.power > 4)
			return DataResult.error(() -> "Explosion power must not exceed 4");
		if (this.kind == Kind.STIMULATE && (this.power <= 0 || this.power > 3))
			return DataResult.error(() -> "Speed multiplier must be positive and at most 3");
		return DataResult.success(this);
	}

	@Override
	public Type<?> type()
	{
		return InteractionTypeReg.EFFECTS.get(this.kind.id);
	}

	@Override
	public Set<String> references()
	{
		return this.target.filter(name -> !this.participant.equals(name)).map(name -> Set.of(this.participant, name)).
				orElseGet(() -> Set.of(this.participant));
	}

	@Override
	public boolean plan(InteractionExecutionPlan plan)
	{
		TransportResource resource = plan.resource(this.participant).orElse(null);
		if (resource == null ||
				!(plan.participant(this.participant).orElse(null) instanceof InteractionParticipant.Cargo cargo))
			return false;
		if ((this.kind == Kind.COLLECT || this.kind == Kind.COLLECT_FLUID) &&
				(plan.contact().medium() != TransportReg.PERISTALTIC.get() || !plan.contact().exchange().external()))
			return false;
		InteractionParticipant actor = this.target.flatMap(plan :: participant).orElse(null);
		if (this.gene.isPresent())
		{
			if (!(actor instanceof InteractionParticipant.EntityView view))
				return false;
			Entity entity = plan.level().getEntity(view.id());
			AttachmentType<GenomeInstance> genome = DataAttachmentsReg.GENOME.get();
			if (entity == null || !entity.isAlive() || entity.isSpectator() || !entity.hasData(genome) ||
					entity.getData(genome).geneInstances().stream().noneMatch(instance -> instance.id().equals(this.gene.get())))
				return false;
		}
		ItemStack stack = resource instanceof StackResources.Item item ? item.stack() : ItemStack.EMPTY;
		return switch (this.kind)
		{
			case COLLECT_FLUID -> actor instanceof InteractionParticipant.FluidView && PeristalticMedium.collectsFluid(cargo) &&
					BlockActions.plan(this, plan, actor, stack);
			case ABRADE -> stack.isDamageableItem() && wear(plan, stack);
			case CONVERT -> this.output.filter(result -> exchange(plan, result)).isPresent();
			case FEED, SHEAR, MILK, DYE, NAME, EQUIP, CURE, POTION, CLEANSE, STATUS, STRIKE, FREEZE, BURN, DOUSE, COLLECT ->
					actor instanceof InteractionParticipant.EntityView view && EntityActions.plan(this, plan, view, stack);
			case REPAIR, BURST, EXPLODE, HATCH, BOUNCE, BLINK, VIBRATION, HEAT, SMELT, WEATHER, STIMULATE ->
					CargoActions.plan(this, plan, cargo, actor, stack);
			default -> BlockActions.plan(this, plan, actor, stack);
		};
	}

	boolean consume(InteractionExecutionPlan plan)
	{
		return plan.consume(this.participant, this.amount);
	}

	boolean exchange(InteractionExecutionPlan plan, TransportResource result)
	{
		if (plan.resource(this.participant).orElseThrow().amount() == this.amount)
			return plan.replaceResource(this.participant, result.copy());
		return consume(plan) && plan.product(result, Optional.of(this.participant), InteractionRouting.Target.DEFAULT);
	}

	boolean wear(InteractionExecutionPlan plan, ItemStack stack)
	{
		if (stack.isEmpty())
			return false;
		ItemStack copy = stack.copy();
		copy.hurtAndBreak(this.amount, plan.level(), null, broken ->
		{
		});
		return copy.isEmpty() ? plan.consume(this.participant, stack.getCount()) :
				plan.replaceResource(this.participant, new StackResources.Item(copy));
	}

	static boolean automated(ServerLevel level, BlockPos pos, ItemStack stack, Predicate<FakePlayer> operation)
	{
		if (!level.isInWorldBounds(pos) || !level.isAreaLoaded(pos, 1) || !level.getWorldBorder().isWithinBounds(pos))
			return false;
		FakePlayer player = FakePlayerFactory.get(level, AUTOMATION);
		if (!level.mayInteract(player, pos))
			return false;
		ItemStack previous = player.getMainHandItem();
		player.setItemInHand(InteractionHand.MAIN_HAND, stack.copy());
		player.setPos(pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5);
		try
		{
			return operation.test(player);
		}
		finally
		{
			player.setItemInHand(InteractionHand.MAIN_HAND, previous);
		}
	}
}
