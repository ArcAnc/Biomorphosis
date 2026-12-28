/**
 * @author ArcAnc
 * Created at: 26.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.transport.ballistic.client;

import com.arcanc.biomorphosis.content.block.BioBallisticLauncherBlock;
import com.arcanc.biomorphosis.content.block.BioBallisticOrganBlock;
import com.arcanc.biomorphosis.content.block.block_entity.BioBallisticOrganBlockEntity.Aim;
import com.arcanc.biomorphosis.content.network.NetworkEngine;
import com.arcanc.biomorphosis.content.network.packets.C2SBallisticAim;
import com.arcanc.biomorphosis.content.network.packets.S2CBallisticAim;
import com.arcanc.biomorphosis.content.transport.ballistic.BallisticMedium;
import com.arcanc.biomorphosis.content.transport.ballistic.BallisticSweep;
import com.arcanc.biomorphosis.content.transport.ballistic.LaunchSettings;
import com.arcanc.biomorphosis.content.worldobject.client.WorldObjectClient;
import com.arcanc.biomorphosis.util.helper.RenderHelper;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Marker;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.lwjgl.glfw.GLFW;

import java.util.List;
import java.util.Locale;

public final class BallisticAimScreen extends Screen
{
	private S2CBallisticAim settings;
	private final Entity previous;
	private final CameraType perspective;
	private final Marker camera;
	private float yaw;
	private float pitch;
	private double speed;
	private Vec3 velocity;
	private BallisticSweep.Prediction prediction;

	private BallisticAimScreen(S2CBallisticAim settings, Entity previous, CameraType perspective)
	{
		super(BioBallisticOrganBlock.message("aim"));
		this.settings = settings;
		this.previous = previous;
		this.perspective = perspective;
		this.camera = new Marker(EntityType.MARKER, previous.level());
		this.velocity = settings.velocity();
		this.speed = this.velocity.length();
		this.yaw = (float)Math.toDegrees(Math.atan2(-this.velocity.x, this.velocity.z));
		this.pitch = (float)Math.toDegrees(Math.atan2(-this.velocity.y, this.velocity.horizontalDistance()));
		updateView();
	}

	public static void open(S2CBallisticAim settings)
	{
		Minecraft game = RenderHelper.mc();
		if (game.player == null || game.level == null || game.screen != null || game.getCameraEntity() != game.player ||
				!game.level.dimension().location().equals(settings.dimension()) || !BallisticMedium.validVelocity(settings.velocity()))
			return;
		BallisticAimScreen screen = new BallisticAimScreen(settings, game.player, game.options.getCameraType());
		game.setScreen(screen);
		if (game.screen != screen)
			return;
		game.options.setCameraType(CameraType.FIRST_PERSON);
		game.setCameraEntity(screen.camera);
	}

	public static @Nullable Aim preview(BlockPos pos)
	{
		return RenderHelper.mc().screen instanceof BallisticAimScreen screen && screen.settings.launcher().equals(pos) ?
				Aim.fromVelocity(screen.velocity) : null;
	}

	private void updateView()
	{
		this.pitch = Mth.clamp(this.pitch, -90, 90);
		this.yaw = Mth.wrapDegrees(this.yaw);
		this.velocity = Vec3.directionFromRotation(this.pitch, this.yaw).normalize().scale(this.speed);
		Level level = this.camera.level();
		Vec3 pivot = BallisticSweep.pivot(this.settings.launcher());
		Vec3 backward = Vec3.directionFromRotation(0, this.yaw).scale(-1.25);
		Vec3 eye = pivot.add(backward).add(0, 0.95, 0);
		BlockHitResult ray = level.clip(new ClipContext(pivot, eye, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this.camera)
		{
			@Override
			public VoxelShape getBlockShape(BlockState state, BlockGetter world, BlockPos pos)
			{
				return settings.launcher().equals(pos) ? Shapes.empty() : super.getBlockShape(state, world, pos);
			}
		});
		if (ray.getType() == HitResult.Type.BLOCK)
			eye = ray.getLocation().lerp(pivot, 0.12);
		float viewPitch = Mth.clamp(this.pitch * 0.8f + 14, -80, 85);
		this.camera.moveTo(eye.x, eye.y - this.camera.getEyeHeight(), eye.z, this.yaw, viewPitch);
		this.prediction = BallisticSweep.predict(level, this.settings.launcher(), this.velocity, this.settings.phase(), WorldObjectClient :: query);
	}

	void refresh(S2CBallisticAim update)
	{
		if (LaunchSettingsScreen.matches(this.settings, update))
			this.settings = update;
	}

	@Override
	public void tick()
	{
		Minecraft game = this.minecraft;
		if (game.player != this.previous || !this.previous.isAlive() || game.level != this.camera.level() ||
				game.getCameraEntity() != this.camera || !game.player.canInteractWithBlock(this.settings.launcher(), 0) ||
				!(game.level.getBlockState(this.settings.launcher()).getBlock() instanceof BioBallisticLauncherBlock))
			onClose();
		else if (game.player.tickCount % 5 == 0)
		{
			updateView();
			if (game.player.tickCount % 20 == 0)
				LaunchSettingsScreen.request(this.settings);
		}
	}

	@Override
	public boolean mouseDragged(double x, double y, int button, double dx, double dy)
	{
		if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT)
			return false;
		this.yaw += (float)dx * 0.65f;
		this.pitch += (float)dy * 0.5f;
		updateView();
		return true;
	}

	@Override
	public boolean mouseScrolled(double x, double y, double horizontal, double vertical)
	{
		this.speed = Mth.clamp(this.speed + vertical * (hasShiftDown() ? 0.01 : 0.05), BallisticMedium.MIN_SPEED, BallisticMedium.MAX_SPEED);
		updateView();
		return true;
	}

	@Override
	public boolean mouseClicked(double x, double y, int button)
	{
		if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT)
			apply();
		return true;
	}

	@Override
	public boolean keyPressed(int key, int scan, int modifiers)
	{
		float step = hasShiftDown() ? 0.05f : 0.5f;
		switch (key)
		{
			case GLFW.GLFW_KEY_LEFT -> this.yaw -= step;
			case GLFW.GLFW_KEY_RIGHT -> this.yaw += step;
			case GLFW.GLFW_KEY_UP -> this.pitch -= step;
			case GLFW.GLFW_KEY_DOWN -> this.pitch += step;
			case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER ->
			{
				apply();
				return true;
			}
			default ->
			{
				return super.keyPressed(key, scan, modifiers);
			}
		}
		updateView();
		return true;
	}

	private void apply()
	{
		NetworkEngine.sendToServer(new C2SBallisticAim(this.settings.dimension(), this.settings.launcher(), this.velocity));
		onClose();
	}

	@Override
	public void removed()
	{
		Minecraft game = this.minecraft;
		game.options.setCameraType(this.perspective);
		if (game.getCameraEntity() == this.camera && game.player != null)
			game.setCameraEntity(game.player);
		super.removed();
	}

	@Override
	public boolean isPauseScreen()
	{
		return false;
	}

	private int outcomeColor()
	{
		return switch (this.prediction.outcome())
		{
			case RECEIVER -> 0xff76ff91;
			case IMPACT -> 0xffff7468;
			case PORTAL -> 0xffce9bff;
			case FRAGILE, UNLOADED, LIMIT -> 0xffffc66b;
		};
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick)
	{
		int center = this.width / 2;
		Vec3 end = this.prediction.points().getLast();
		String distance = String.format(Locale.ROOT, "%.1f", BallisticSweep.pivot(this.settings.launcher()).distanceTo(end));
		MutableComponent status = BioBallisticOrganBlock.message("aim_" + this.prediction.outcome().name().toLowerCase(Locale.ROOT), distance).copy();
		this.prediction.receiver().ifPresent(pos -> status.append("  ·  " + pos.toShortString()));
		int half = this.font.width(status) / 2 + 9;
		graphics.fill(center - half, 9, center + half, 29, 0xdc211420);
		graphics.fill(center - half, 28, center + half, 30, outcomeColor());
		graphics.drawCenteredString(this.font, status, center, 15, outcomeColor());
		LaunchSettings.Snapshot snapshot = this.settings.snapshot();
		LaunchSettings.Buffer buffer = snapshot.next(snapshot.settings());
		if (buffer.stored() > 0)
		{
			boolean liquid = buffer == snapshot.fluid();
			boolean impact = this.prediction.outcome() == BallisticSweep.Outcome.FRAGILE ||
					this.prediction.outcome() == BallisticSweep.Outcome.IMPACT;
			Component stats = BioBallisticOrganBlock.message("aim_payload", buffer.amount() + (liquid ? " mB" : ""),
					LaunchSettingsScreen.format(buffer.mass()), impact ?
					LaunchSettingsScreen.format(buffer.energy(this.prediction.normalSpeed())) : "—");
			graphics.drawCenteredString(this.font, stats, center, 36, 0xfff7eaf0);
			if (this.prediction.outcome() == BallisticSweep.Outcome.FRAGILE)
			{
				int required = snapshot.penetration() ? buffer.required(this.prediction.normalSpeed()) : 0;
				boolean enough = required > 0 && required <= buffer.amount();
				Component hint = BioBallisticOrganBlock.message(required == 0 ? "aim_impossible" : enough ? "aim_enough" : "aim_requires",
						required + (liquid ? " mB" : ""));
				graphics.drawCenteredString(this.font, hint, center, 49, enough ? 0xff94e3cf : 0xffffc888);
			}
		}
		graphics.fill(0, this.height - 48, this.width, this.height, 0xbc211420);
		graphics.drawCenteredString(this.font, BioBallisticOrganBlock.message("aim_angles",
				Math.round(this.yaw * 100) / 100f, Math.round(-this.pitch * 100) / 100f, String.format(Locale.ROOT, "%.2f", this.speed)),
				center, this.height - 42, 0xffffc888);
		graphics.drawCenteredString(this.font, BioBallisticOrganBlock.message("aim_move"), center, this.height - 28, 0xfff7eaf0);
		graphics.drawCenteredString(this.font, BioBallisticOrganBlock.message("aim_controls"), center, this.height - 15, 0xff94e3cf);
	}

	public static void hideHands(RenderHandEvent event)
	{
		if (RenderHelper.mc().screen instanceof BallisticAimScreen)
			event.setCanceled(true);
	}

	public static void hideOperator(RenderPlayerEvent.Pre event)
	{
		if (RenderHelper.mc().screen instanceof BallisticAimScreen screen && event.getEntity() == screen.previous)
			event.setCanceled(true);
	}

	public static void renderTrajectory(RenderLevelStageEvent event)
	{
		Minecraft game = RenderHelper.mc();
		if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES || !(game.screen instanceof BallisticAimScreen screen))
			return;
		PoseStack poses = event.getPoseStack();
		MultiBufferSource.BufferSource buffers = game.renderBuffers().bufferSource();
		VertexConsumer vertices = buffers.getBuffer(RenderType.debugQuads());
		Camera camera = event.getCamera();
		List<Vec3> points = screen.prediction.points();
		int trail = screen.prediction.outcome() == BallisticSweep.Outcome.RECEIVER ? screen.outcomeColor() : 0xff81ffda;
		for (int i = 1; i < points.size(); i++)
		{
			Vec3 from = points.get(i - 1);
			Vec3 to = points.get(i);
			int count = Math.max(1, (int)Math.ceil(from.distanceTo(to) / 0.55));
			for (int j = 1; j <= count; j++)
			{
				boolean last = i == points.size() - 1 && j == count;
				Vec3 point = from.lerp(to, (double)j / count).subtract(camera.getPosition());
				float size = (float)Math.max(0.038, point.length() * 0.004) * (last ? 3 : 1);
				int color = last ? screen.outcomeColor() : trail;
				poses.pushPose();
				poses.translate(point.x, point.y, point.z);
				poses.mulPose(camera.rotation());
				Matrix4f matrix = poses.last().pose();
				vertices.addVertex(matrix, -size, 0, 0).setColor(color);
				vertices.addVertex(matrix, 0, -size, 0).setColor(color);
				vertices.addVertex(matrix, size, 0, 0).setColor(color);
				vertices.addVertex(matrix, 0, size, 0).setColor(color);
				poses.popPose();
			}
		}
		buffers.endBatch(RenderType.debugQuads());
	}
}
