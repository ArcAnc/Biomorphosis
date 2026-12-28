/**
 * @author ArcAnc
 * Created at: 17.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.transport.vessel.client;

import com.arcanc.biomorphosis.content.network.NetworkEngine;
import com.arcanc.biomorphosis.content.network.packets.C2SInspectTransport;
import com.arcanc.biomorphosis.content.network.packets.S2CVesselContents;
import com.arcanc.biomorphosis.content.network.packets.S2CVesselFlow;
import com.arcanc.biomorphosis.content.transport.vessel.VesselObject;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3fc;

import java.nio.FloatBuffer;
import java.util.*;

public final class VesselFlowClient
{
	private static final int FADE_TICKS = 4;
	static final int MAX_VESSEL_PULSES = 8;
	private static final Map<UUID, Frame> FRAMES = new HashMap<>();
	private static @Nullable ClientLevel level;
	private static @Nullable UUID inspected;
	private static @Nullable S2CVesselContents contents;
	private static long nextRequest;
	private static long receivedAt;

	private VesselFlowClient()
	{
	}

	/** Poll only while the tooltip is being collected. A missing reply is distinct from an empty vessel. */
	public static @Nullable S2CVesselContents inspect(UUID vessel)
	{
		ClientLevel current = Minecraft.getInstance().level;
		changeLevel(current);
		if (current == null)
			return null;
		long now = current.getGameTime();
		if (!vessel.equals(inspected))
		{
			inspected = vessel;
			contents = null;
		}
		if (now >= nextRequest)
		{
			nextRequest = now + 4;
			NetworkEngine.sendToServer(new C2SInspectTransport(current.dimension().location(), vessel));
		}
		return now - receivedAt <= 12 ? contents : null;
	}

	public static void receive(S2CVesselContents message)
	{
		ClientLevel current = Minecraft.getInstance().level;
		if (current != null && current == level && current.dimension().location().equals(message.dimension()) &&
				message.vessel().equals(inspected))
		{
			contents = message;
			receivedAt = current.getGameTime();
		}
	}

	public static void receive(S2CVesselFlow message)
	{
		ClientLevel current = Minecraft.getInstance().level;
		if (current == null || !current.dimension().location().equals(message.dimension()))
			return;
		changeLevel(current);
		long time = current.getGameTime();
		HashMap<UUID, VesselFlowClient.Frame> frames = new HashMap<UUID, Frame>();
		for (S2CVesselFlow.Pulse pulse : message.pulses())
		{
			S2CVesselFlow.Motion motion = pulse.motion();
			if (!Float.isFinite(motion.from()) || !Float.isFinite(motion.to()) || !Float.isFinite(motion.strength()) ||
					!Float.isFinite(motion.volume()) || motion.volume() <= 0)
				continue;
			VesselFlowClient.Frame frame = frames.computeIfAbsent(pulse.vessel(), id -> new Frame(time, new ArrayList<>()));
			if (frame.pulses().size() < MAX_VESSEL_PULSES)
				frame.pulses().add(new Sample(pulse.version(), motion, message.palette().get(pulse.appearance())));
		}
		FRAMES.putAll(frames);
	}

	public static void tick(ClientTickEvent.Post event)
	{
		ClientLevel current = Minecraft.getInstance().level;
		changeLevel(current);
		if (current != null)
			FRAMES.values().removeIf(frame -> current.getGameTime() - frame.time() >= FADE_TICKS + 1);
	}

	private static void changeLevel(@Nullable ClientLevel current)
	{
		if (current != level)
		{
			FRAMES.clear();
			contents = null;
			inspected = null;
			nextRequest = 0;
			level = current;
		}
	}

	static int writePulses(VesselObject vessel, float partialTick, FloatBuffer data)
	{
		VesselFlowClient.Frame frame = FRAMES.get(vessel.id());
		if (frame == null || level == null || level != Minecraft.getInstance().level)
			return 0;
		float age = level.getGameTime() - frame.time() + partialTick;
		float fade = 1 - Mth.clamp((age - 1) / FADE_TICKS, 0, 1);
		if (fade <= 0)
			return 0;
		int count = 0;
		float limit = (float)vessel.path().length();
		float progress = Mth.clamp(age, 0, 1);
		for (VesselFlowClient.Sample pulse : frame.pulses())
		{
			if (pulse.version() != vessel.geometryVersion())
				continue;
			S2CVesselFlow.Motion motion = pulse.motion();
			float distance = Mth.clamp(Mth.lerp(progress, motion.from(), motion.to()), 0, limit);
			Vector3fc color = VesselResourceColors.get(pulse.appearance());
			data.put(distance).put(Mth.clamp(motion.strength(), 0, 1)).put(fade).
					put(VesselResourceColors.luminous(pulse.appearance()) ? -motion.volume() : motion.volume());
			data.put(color.x()).put(color.y()).put(color.z()).put(Math.signum(motion.to() - motion.from()));
			count++;
		}
		return count;
	}

	private record Frame(long time, List<Sample> pulses)
	{
	}

	private record Sample(int version, S2CVesselFlow.Motion motion, S2CVesselFlow.Appearance appearance)
	{
	}
}
