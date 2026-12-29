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
import com.arcanc.biomorphosis.content.transport.TransportEndpoint;
import com.arcanc.biomorphosis.content.transport.TransportLocation;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

import java.util.Collection;
import java.util.Optional;

public final class InteractionRouting
{
	static final Codec<Vec3> DIRECTION = Vec3.CODEC.validate(vector -> TransportLocation.valid(vector) &&
			Double.isFinite(vector.lengthSqr()) && vector.lengthSqr() > 1e-12 ? DataResult.success(vector) :
			DataResult.error(() -> "Invalid interaction direction"));

	private InteractionRouting()
	{
	}

	public record Target(Optional<Vec3> direction, Optional<TransportEndpoint> recipient, Optional<String> recipientOf)
	{
		public static final Target DEFAULT = new Target(Optional.empty(), Optional.empty(), Optional.empty());
		public static final Codec<Target> CODEC = RecordCodecBuilder.<Target>create(instance -> instance.group(
				DIRECTION.optionalFieldOf("direction").forGetter(Target :: direction),
				TransportEndpoint.CODEC.optionalFieldOf("recipient").forGetter(Target :: recipient),
				InteractionCodecs.NAME.optionalFieldOf("recipient_of").forGetter(Target :: recipientOf)).
				apply(instance, Target :: new)).validate(target -> target.recipient.isPresent() && target.recipientOf.isPresent() ?
				DataResult.error(() -> "Use only one explicit recipient") : DataResult.success(target));
	}

	public interface Policy
	{
		Codec<Policy> CODEC = Codec.lazyInitialized(() -> InteractionTypeReg.ROUTING.byNameCodec().
				dispatch(Policy :: type, Type :: codec));

		Type<?> type();

		Vec3 direction(InteractionContact contact, Collection<InteractionParticipant> roles, RandomSource random);

		record Type<P extends Policy>(MapCodec<P> codec)
		{
		}
	}
}
