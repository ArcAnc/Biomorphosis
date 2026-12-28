/**
 * @author ArcAnc
 * Created at: 26.11.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.gui.larva.client;

import com.arcanc.biomorphosis.content.entity.larva.Larva;
import com.arcanc.biomorphosis.content.gui.framework.GuiDocument;
import com.arcanc.biomorphosis.content.gui.framework.component.GuiContainer;
import com.arcanc.biomorphosis.content.gui.framework.component.GuiItem;
import com.arcanc.biomorphosis.content.gui.framework.component.GuiPanel;
import com.arcanc.biomorphosis.content.gui.framework.component.GuiText;
import com.arcanc.biomorphosis.content.gui.framework.world.WorldGuiAnchor;
import com.arcanc.biomorphosis.content.gui.framework.world.WorldGuiInstance;
import com.arcanc.biomorphosis.content.gui.framework.world.WorldGuiManager;
import com.arcanc.biomorphosis.content.gui.framework.world.WorldGuiTransform;
import com.arcanc.biomorphosis.content.gui.framework.world.surface.PlaneSurface;
import com.arcanc.biomorphosis.content.network.NetworkEngine;
import com.arcanc.biomorphosis.content.network.packets.C2SLarvaMorphAction;
import com.arcanc.biomorphosis.content.network.packets.S2CLarvaMorphView;
import com.arcanc.biomorphosis.util.Database;
import com.arcanc.biomorphosis.util.helper.RenderHelper;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class LarvaMorphGui
{
	private static final int WIDTH = 222;
	private static final int HEIGHT = 122;
	private static final float WORLD_WIDTH = 1.65f;
	private static final float WORLD_HEIGHT = WORLD_WIDTH * HEIGHT / WIDTH;
	private static final int TEXT = 0xfff9eced;
	private static final int MUTED = 0xffd4b7c1;
	private static final int READY = 0xffbdeaac;
	private static final RenderType CLEARANCE = clearanceRenderType("larva_morph_clearance", RenderType.LEQUAL_DEPTH_TEST);
	private static final RenderType OCCLUDED_CLEARANCE = clearanceRenderType("larva_morph_clearance_occluded", RenderType.NO_DEPTH_TEST);
	private static @Nullable View active;

	private LarvaMorphGui()
	{
	}

	public static void register()
	{
		NeoForge.EVENT_BUS.addListener(LarvaMorphGui :: tick);
		NeoForge.EVENT_BUS.addListener(LarvaMorphGui :: renderClearance);
		NeoForge.EVENT_BUS.addListener(LarvaMorphGui :: logout);
	}

	private static RenderType clearanceRenderType(String name, RenderStateShard.DepthTestStateShard depthTest)
	{
		return RenderType.create(name, DefaultVertexFormat.POSITION_COLOR_NORMAL, VertexFormat.Mode.LINES, 1536, false, true,
				RenderType.CompositeState.builder().
						setShaderState(RenderType.RENDERTYPE_LINES_SHADER).
						setTransparencyState(RenderType.TRANSLUCENT_TRANSPARENCY).
						setDepthTestState(depthTest).
						setWriteMaskState(RenderType.COLOR_WRITE).
						setCullState(RenderType.NO_CULL).
						createCompositeState(false));
	}

	public static void receive(S2CLarvaMorphView packet)
	{
		Minecraft mc = RenderHelper.mc();
		if (mc.level == null || mc.player == null ||
				!(mc.level.getEntity(packet.entityId()) instanceof Larva larva) ||
				!larva.getUUID().equals(packet.larva()) || !larva.isAlive() ||
				!mc.player.canInteractWithEntity(larva, 0))
			return;

		if (packet.open())
		{
			close();
			active = new View(larva);
		}
		if (active != null && active.larva == larva && !active.gui.closed())
			active.update(packet);
	}

	private static void tick(ClientTickEvent.Post event)
	{
		if (active == null)
			return;
		Minecraft mc = RenderHelper.mc();
		if (mc.level != active.larva.level() || mc.player == null || !mc.player.isAlive() ||
				!active.larva.isAlive() || active.gui.closed() || !mc.player.canInteractWithEntity(active.larva, 0) ||
				!mc.player.hasLineOfSight(active.larva))
		{
			close();
			return;
		}

		active.ticks++;
		if (active.ticks % 20 == 0)
			active.request(C2SLarvaMorphAction.Action.VIEW, Optional.empty());
		active.updateIcons();
	}

	private static void renderClearance(RenderLevelStageEvent event)
	{
		if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || active == null ||
				active.gui.closed() || !active.gui.visible() || !active.larva.isAlive() ||
				active.larva.level() != RenderHelper.mc().level || active.clearanceBounds == null)
			return;

		AABB bounds = active.clearanceBounds.inflate(0.002).move(event.getCamera().getPosition().scale(-1));
		if (active.clearance)
			drawClearance(event, CLEARANCE, bounds, 0.35f, 1.0f, 0.65f, 0.85f);
		else
		{
			drawClearance(event, OCCLUDED_CLEARANCE, bounds, 1.0f, 0.23f, 0.16f, 0.35f);
			drawClearance(event, CLEARANCE, bounds, 1.0f, 0.28f, 0.20f, 0.9f);
		}
	}

	private static void drawClearance(RenderLevelStageEvent event, RenderType type, AABB bounds, float red, float green, float blue, float alpha)
	{
		BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.LINES, DefaultVertexFormat.POSITION_COLOR_NORMAL);
		LevelRenderer.renderLineBox(event.getPoseStack(), buffer, bounds, red, green, blue, alpha);
		type.draw(buffer.buildOrThrow());
	}

	private static void logout(ClientPlayerNetworkEvent.LoggingOut event)
	{
		close();
	}

	private static void close()
	{
		if (active != null)
		{
			WorldGuiManager.get().remove(active.gui);
			active = null;
		}
	}

	private static void label(GuiContainer parent, Component text, int x, int y, int width, int color)
	{
		String clipped = RenderHelper.mc().font.plainSubstrByWidth(text.getString(), width);
		parent.add(new GuiText(clipped, color)).position(x, y);
	}

	private static void centered(GuiContainer parent, Component text, int x, int y, int width, int color)
	{
		String clipped = RenderHelper.mc().font.plainSubstrByWidth(text.getString(), width);
		parent.add(new GuiText(clipped, color)).
				position(x + (width - RenderHelper.mc().font.width(clipped)) / 2, y);
	}

	private static void counter(GuiContainer parent, int current, int total, int x, int y, int width, int color)
	{
		String text = current + "/" + total;
		int textWidth = RenderHelper.mc().font.width(text);
		GuiText label = parent.add(new GuiText(text, color));
		label.position(x + Math.max(0, (width - textWidth) / 2), y).pivot(0, 0);
		label.scaleX.set(Math.min(1.0, (double) width / textWidth));
	}

	private static final class View
	{
		private final Larva larva;
		private final WorldGuiInstance gui;
		private final GuiDocument document = new GuiDocument(WIDTH, HEIGHT);
		private final List<Icon> icons = new ArrayList<>();
		private @Nullable GuiContainer content;
		private @Nullable S2CLarvaMorphView snapshot;
		private @Nullable AABB clearanceBounds;
		private boolean clearance;
		private int page;
		private int ticks;

		private View(Larva larva)
		{
			this.larva = larva;
			this.document.add(new GuiPanel(WIDTH, HEIGHT, 0xffa3657f));
			this.document.add(new GuiPanel(WIDTH - 2, HEIGHT - 2, 0xf2221720)).position(1, 1);

			WorldGuiAnchor entityAnchor = WorldGuiAnchor.entity(larva, new Vec3(0, larva.getBbHeight() + 0.24 + WORLD_HEIGHT / 2, 0));
			Quaternionf rotation = new Quaternionf();
			WorldGuiAnchor anchor = new WorldGuiAnchor()
			{
				@Override
				public boolean update(ClientLevel level, float partialTick,
									  WorldGuiTransform pose)
				{
					if (!entityAnchor.update(level, partialTick, pose))
						return false;
					Vec3 delta = RenderHelper.mc().gameRenderer.getMainCamera().getPosition().subtract(pose.position());
					double tilt = Math.clamp(-Math.atan2(delta.y, delta.horizontalDistance()), -0.85, 0.85);
					pose.orientation(rotation.rotationY((float) Math.atan2(delta.x, delta.z)).rotateX((float) tilt));
					return true;
				}

				@Override
				public boolean expired(ClientLevel level)
				{
					return entityAnchor.expired(level);
				}

				@Override
				public boolean attachedToChunk(ChunkPos unloaded)
				{
					return entityAnchor.attachedToChunk(unloaded);
				}
			};
			this.gui = new WorldGuiInstance(larva.level().dimension(), this.document,
					new PlaneSurface(WORLD_WIDTH, WORLD_HEIGHT), anchor, WIDTH * 3, HEIGHT * 3);
			this.gui.renderDistance(10);
			this.gui.interactionDistance(10);
			WorldGuiManager.get().add(this.gui);
		}

		private void update(S2CLarvaMorphView packet)
		{
			this.page = packet.page();
			this.clearance = packet.clearance();
			this.clearanceBounds = packet.recipe().
					map(recipe -> recipe.result().getDimensions().makeBoundingBox(Vec3.atBottomCenterOf(packet.exit()))).
					orElse(null);
			if (this.snapshot != null && sameView(this.snapshot, packet))
				return;
			this.snapshot = packet;
			if (this.content != null)
				this.document.root().remove(this.content);
			this.icons.clear();
			GuiContainer layout = this.document.add(new GuiContainer(WIDTH, HEIGHT));
			this.content = layout;
			label(layout, Component.translatable(Database.GUI.LarvaMorph.TITLE), 8, 8, 176, TEXT);
			button(layout, Component.literal("×"), 195, 4, 20, LarvaMorphGui :: close);

			S2CLarvaMorphView.RecipeView recipe = packet.recipe().orElse(null);
			switch (packet.state())
			{
				case LOCKED -> centered(layout, Component.translatable(Database.GUI.LarvaMorph.RESERVED), 8, 54, 206, MUTED);
				case MORPHING, BLOCKED, CONTROL_FULL ->
				{
					if (recipe != null)
						centered(layout, recipe.result().getDescription(), 8, 42, 206, TEXT);
					Component progress = switch (packet.state())
					{
						case CONTROL_FULL -> Component.translatable(Database.GUI.LarvaMorph.WAITING_FOR_CONTROL);
						case BLOCKED -> Component.translatable(Database.GUI.LarvaMorph.WAITING);
						default -> Component.translatable(Database.GUI.LarvaMorph.MORPHING, recipe == null ? "–" : recipe.seconds());
					};
					centered(layout, progress, 8, 62, 206, MUTED);
				}
				case BROWSING, READY -> drawRecipe(layout, packet, recipe);
			}
			if (packet.refundable())
				button(layout, Component.translatable(Database.GUI.LarvaMorph.REFUND), 113, 100, 101,
						() -> request(C2SLarvaMorphAction.Action.REFUND, Optional.empty()));
			updateIcons();
		}

		private void drawRecipe(GuiContainer layout, S2CLarvaMorphView packet, @Nullable S2CLarvaMorphView.RecipeView recipe)
		{
			if (recipe == null)
			{
				centered(layout, Component.translatable(Database.GUI.LarvaMorph.NO_RECIPES), 8, 53, 206, MUTED);
				return;
			}
			String name = recipe.result().getDescription().getString();
			label(layout, Component.translatable(Database.GUI.LarvaMorph.RESULT, name, recipe.seconds()), 8, 26, 143, TEXT);
			if (packet.pages() > 1)
			{
				if (packet.page() > 0)
					button(layout, Component.literal("<"), 151, 21, 17, () -> changePage(-1));
				counter(layout, packet.page() + 1, packet.pages(), 168, 26, 29, MUTED);
				if (packet.page() + 1 < packet.pages())
					button(layout, Component.literal(">"), 197, 21, 17, () -> changePage(1));
			}
			for (int index = 0; index < recipe.costs().size(); index++)
			{
				S2CLarvaMorphView.Cost cost = recipe.costs().get(index);
				int x = 9 + (index % 6) * 34;
				int y = 40 + (index / 6) * 28;
				layout.add(new GuiPanel(30, 26, 0xff44303f)).position(x, y);
				GuiItem icon = layout.add(new GuiItem(ItemStack.EMPTY));
				icon.position(x + 7, y);
				this.icons.add(new Icon(icon, cost.examples()));
				if (cost.alternativeCount() > 1)
					label(layout, Component.literal(cost.alternativeCount() > cost.examples().size() ? "…" : "+"),
							x + 23, y + 2, 7, MUTED);
				counter(layout, cost.deposited(), cost.amount(), x, y + 17, 30,
						cost.deposited() == cost.amount() ? READY : MUTED);
			}
			if (packet.state() == S2CLarvaMorphView.State.READY)
				button(layout, Component.translatable(Database.GUI.LarvaMorph.START), 8, 100, 101,
						() -> request(C2SLarvaMorphAction.Action.START, Optional.of(recipe.id())));
			else
			{
				String hint = Component.translatable(Database.GUI.LarvaMorph.FEED).getString();
				int textWidth = RenderHelper.mc().font.width(hint);
				double scale = Math.min(1.0, 101.0 / Math.max(1, textWidth));
				GuiText hintLabel = layout.add(new GuiText(hint, MUTED));
				hintLabel.position(8, 105 + (1 - scale) * 4.5).pivot(0, 0);
				hintLabel.scaleX.set(scale);
				hintLabel.scaleY.set(scale);
			}
		}

		private void changePage(int direction)
		{
			this.page += direction;
			request(C2SLarvaMorphAction.Action.VIEW, Optional.empty());
		}

		private void request(C2SLarvaMorphAction.Action action, Optional<ResourceLocation> recipe)
		{
			NetworkEngine.sendToServer(new C2SLarvaMorphAction(this.larva.getUUID(), this.page, action, recipe));
		}

		private void updateIcons()
		{
			for (Icon icon : this.icons)
				if (!icon.examples.isEmpty())
					icon.item.stack(RenderHelper.getStackAtCurrentTime(icon.examples));
		}
	}

	private static boolean sameView(S2CLarvaMorphView previous, S2CLarvaMorphView next)
	{
		if (previous.page() != next.page() || previous.pages() != next.pages() || previous.state() != next.state() ||
				previous.refundable() != next.refundable())
			return false;
		S2CLarvaMorphView.RecipeView first = previous.recipe().orElse(null);
		S2CLarvaMorphView.RecipeView second = next.recipe().orElse(null);
		if (first == null || second == null)
			return first == second;
		if (!first.id().equals(second.id()) || first.result() != second.result() || first.seconds() != second.seconds() ||
				first.costs().size() != second.costs().size())
			return false;
		for (int index = 0; index < first.costs().size(); index++)
		{
			S2CLarvaMorphView.Cost a = first.costs().get(index);
			S2CLarvaMorphView.Cost b = second.costs().get(index);
			if (a.amount() != b.amount() || a.deposited() != b.deposited() ||
					a.alternativeCount() != b.alternativeCount() || !ItemStack.listMatches(a.examples(), b.examples()))
				return false;
		}
		return true;
	}

	private static void button(GuiContainer parent, Component label, int x, int y, int width, Runnable action)
	{
		parent.add(new Button(width, action)).position(x, y);
		centered(parent, label, x, y + 5, width, TEXT);
	}

	private static final class Button extends GuiPanel
	{
		private final Runnable action;

		private Button(int width, Runnable action)
		{
			super(width, 17, 0xff694358);
			this.action = action;
		}

		@Override
		protected boolean interactive()
		{
			return true;
		}

		@Override
		protected boolean hoverable()
		{
			return true;
		}

		@Override
		public void hover(boolean hovered)
		{
			color(hovered ? 0xff975e78 : 0xff694358);
		}

		@Override
		public boolean mousePressed(double x, double y, int button)
		{
			if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT)
				return false;
			this.action.run();
			return true;
		}
	}

	private record Icon(GuiItem item, List<ItemStack> examples)
	{
	}
}
