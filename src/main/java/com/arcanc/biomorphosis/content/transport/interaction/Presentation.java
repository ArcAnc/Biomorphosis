/**
 * @author ArcAnc
 * Created at: 16.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.transport.interaction;

import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

public interface Presentation
{
	void send(ServerLevel level, Vec3 at);

	record Sound(Holder<SoundEvent> sound, float volume, float pitch) implements Presentation
	{
		@Override
		public void send(ServerLevel level, Vec3 at)
		{
			level.playSound(null, at.x, at.y, at.z, this.sound.value(), SoundSource.BLOCKS, this.volume, this.pitch);
		}
	}

	record Particles(ParticleOptions particles, int count, double spread) implements Presentation
	{
		@Override
		public void send(ServerLevel level, Vec3 at)
		{
			level.sendParticles(this.particles, at.x, at.y, at.z, this.count, this.spread, this.spread, this.spread, 0);
		}
	}
}
