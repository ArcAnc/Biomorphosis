/**
 * @author ArcAnc
 * Created at: 26.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.transport.ballistic;

import com.arcanc.biomorphosis.content.registration.Registration;
import com.arcanc.biomorphosis.content.transport.StackResources;
import com.arcanc.biomorphosis.content.transport.TransportCargo;
import com.arcanc.biomorphosis.content.transport.TransportDefinitions;
import com.arcanc.biomorphosis.content.transport.interaction.InteractionParticipant;
import com.arcanc.biomorphosis.util.helper.DamageHelper;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;

/** Select the first solid contact before any server action or reflection is applied. */
final class BallisticImpactResolver
{
	private BallisticImpactResolver()
	{
	}

	record Impact(TransportCargo cargo, InteractionParticipant target, Vec3 point, double time, Vec3 normal,
				  Vec3 incoming, Vec3 targetVelocity, double before, double after)
	{
		double normalSpeed()
		{
			return Math.max(0, -this.incoming.subtract(this.targetVelocity).dot(this.normal));
		}
	}

	private static final double THRESHOLD = setting("minimumEnergy", 0.25);
	private static final double MAX_DAMAGE = setting("maxDamage", 8);
	private static final double SCALE = setting("damageScale", 1.5);

	private static double setting(String name, double fallback)
	{
		try
		{
			double value = Double.parseDouble(System.getProperty("biomorphosis.ballistics." + name, Double.toString(fallback)));
			return value >= 0 && value <= 1000 ? value : fallback;
		}
		catch (NumberFormatException ignored)
		{
			return fallback;
		}
	}

	static double energy(double mass, double speed)
	{
		return mass * speed * speed * 0.5;
	}

	static double damage(double energy)
	{
		return energy < THRESHOLD ? 0 : Math.min(MAX_DAMAGE, SCALE * Math.sqrt(energy));
	}

	static double energy(ServerLevel level, Impact impact)
	{
		BallisticMedium.Flight flight = (BallisticMedium.Flight)impact.cargo().movement().orElseThrow();
		double mass = TransportDefinitions.get(level).mass(impact.cargo().resource(), flight.shell());
		return energy(mass, impact.normalSpeed());
	}

	static void kinetic(ServerLevel level, Impact impact)
	{
		if (!(impact.target() instanceof InteractionParticipant.EntityView view) ||
				!(level.getEntity(view.id()) instanceof LivingEntity target) || !target.isAlive() || target.isSpectator() ||
				target instanceof Player || target instanceof TamableAnimal animal && animal.isTame() ||
				target.getBoundingBox().distanceToSqr(impact.point()) > 4)
			return;
		ServerPlayer owner = impact.cargo().origin().owner().map(level.getServer().getPlayerList() :: getPlayer).orElse(null);
		if (owner == null || owner.level() != level || owner.isAlliedTo(target) || !level.mayInteract(owner, target.blockPosition()))
			return;
		if (impact.cargo().resource() instanceof StackResources.Item item)
		{
			ItemStack stack = item.stack();
			if (target instanceof Animal animal && animal.isFood(stack) || target instanceof Sheep && stack.is(Items.SHEARS) ||
					stack.is(Items.POTION) || stack.is(net.minecraft.tags.ItemTags.SWORDS))
				return;
		}
		double damage = damage(energy(level, impact));
		if (damage <= 0)
			return;
		Holder.Reference<DamageType> type = level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(Registration.DamageTypeReg.CAPSULE);
		DamageSource source = new DamageSource(type, null, owner, impact.point());
		if (DamageHelper.dealDamage(source, (float)damage, target) && impact.normal().horizontalDistanceSqr() > 1e-6)
			target.knockback(Math.min(0.45, damage * 0.05), impact.normal().x, impact.normal().z);
	}

	static Optional<Impact> select(BallisticNetwork.Movement move, Optional<Double> collision)
	{
		BallisticSweep.Hit hit = move.motion().hit().orElse(null);
		if (hit == null || hit.participant().isEmpty() || move.motion().capture().isPresent() ||
				collision.filter(time -> time <= hit.time()).isPresent())
			return Optional.empty();
		InteractionParticipant target = hit.participant().get();
		Vec3 velocity = target instanceof InteractionParticipant.EntityView entity ? entity.velocity() : Vec3.ZERO;
		BallisticMedium.Flight flight = (BallisticMedium.Flight)move.before().movement().orElseThrow();
		return Optional.of(new Impact(move.before(), target, move.at(hit.time()), hit.time(), hit.normal(),
				flight.velocity(), velocity, flight.integrity(), move.motion().step().state().integrity()));
	}
}
