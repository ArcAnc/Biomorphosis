/**
 * @author ArcAnc
 * Created at: 09.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.book.biomorphosis;

import com.arcanc.biomorphosis.content.book.api.content.BookContentContext;
import com.arcanc.biomorphosis.content.book.api.content.IBookContent;
import com.arcanc.biomorphosis.content.book.api.presentation.IBookComponentFactory;
import com.arcanc.biomorphosis.content.book.api.presentation.IBookTheme;
import com.arcanc.biomorphosis.content.book.integration.client.StandardBookComponents;
import com.arcanc.biomorphosis.content.gui.component.icon.Icon;
import com.arcanc.biomorphosis.content.gui.component.icon.ItemIcon;
import com.arcanc.biomorphosis.content.gui.framework.GuiDocument;
import com.arcanc.biomorphosis.content.gui.framework.animation.AnimatedValue;
import com.arcanc.biomorphosis.content.gui.framework.animation.Easing;
import com.arcanc.biomorphosis.content.gui.framework.animation.Tween;
import com.arcanc.biomorphosis.content.gui.framework.component.*;
import com.arcanc.biomorphosis.content.gui.framework.effect.BreathingEffect;
import com.arcanc.biomorphosis.content.gui.framework.effect.MuscleContractionEffect;
import com.arcanc.biomorphosis.content.gui.framework.effect.RippleEffect;
import com.arcanc.biomorphosis.content.gui.framework.mesh.GuiMesh.Uv;
import com.arcanc.biomorphosis.content.gui.framework.render.GuiRenderContext;
import com.arcanc.biomorphosis.content.gui.framework.shader.GuiMaterials;
import com.arcanc.biomorphosis.util.Database;
import com.arcanc.biomorphosis.util.helper.MathHelper;
import com.arcanc.biomorphosis.util.helper.RenderHelper;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

final class WikiComponents implements IBookComponentFactory
{
	private static final Style BOOK_FONT = Style.EMPTY.withFont(Database.rl("default"));
	private static final Uv MEMBRANE_UV = new Uv(0, 0, 320 / 512f, 148 / 256f);
	private static final Uv RIBBON_UV = new Uv(0, 0, 448 / 512f, 1);
	private final StandardBookComponents standard;
	private final Font font;

	WikiComponents(Font font, StandardBookComponents standard)
	{
		this.font = font;
		this.standard = standard;
	}

	@Override
	public GuiElement title(Component label, int width, IBookTheme theme)
	{
		return this.standard.title(label.copy().withStyle(BOOK_FONT), width, theme);
	}

	@Override
	public GuiElement button(Component label, boolean selected, int width, IBookTheme theme, Runnable action)
	{
		return this.standard.button(label, selected, width, theme, action);
	}

	@Override
	public GuiElement navigation(Component label, Optional<Component> icon, BooleanSupplier selected, int width, IBookTheme theme, Runnable action)
	{
		return new IconButton(this.font, label, parseIcon(label, icon), selected, action, width, theme);
	}

	@Override
	public GuiElement content(IBookContent content, BookContentContext context, int width, IBookTheme theme)
	{
		GuiElement element = this.standard.content(content, context, width, theme);
		if (element instanceof GuiParagraph paragraph)
			paragraph.defaultStyle(BOOK_FONT);
		return element;
	}

	@Override
	public GuiScrollPane scrollPane(IBookTheme theme)
	{
		return new GuiScrollPane(0, 0, (graphics, width, height, thumbTop, thumbHeight, opacity) ->
		{
			graphics.flush();
			drawMembrane(graphics, 2, 0, width, height, 0xc065384c, opacity);
			drawMembrane(graphics, 2, (int) Math.floor(thumbTop), width, (int) Math.ceil(thumbTop + thumbHeight), 0xffefaec4, opacity);
		});
	}

	private static void drawMembrane(GuiGraphics graphics, int left, int top, int right, int bottom, int tint, float opacity)
	{
		int color = tint & 0xffffff | Math.round((tint >>> 24) * opacity) << 24;
		RenderHelper.blit(graphics, OrganicWikiTheme.MEMBRANE, left, right, top, bottom, 0,
				MEMBRANE_UV.minU(), MEMBRANE_UV.maxU(), MEMBRANE_UV.minV(), MEMBRANE_UV.maxV(), color);
	}

	@Override
	public SearchField searchField(IBookTheme theme, Consumer<String> changed)
	{
		TexturedElement panel = surface(OrganicWikiTheme.RIBBON, RIBBON_UV);
		GuiTextField field = panel.add(new GuiTextField(this.font, 1, theme.rowHeight(),
				Component.translatable("gui.recipebook.search_hint").withColor(0xffceacb8), changed));
		field.style(0xfffae0e7, false);
		return new SearchField()
		{
			@Override
			public GuiElement element()
			{
				return panel;
			}

			@Override
			public void resize(int width, int height)
			{
				panel.width.set(width);
				panel.height.set(height);
				int inset = OrganicWikiTheme.ribbonInset(width);
				field.position(inset, Math.max(0, (height - font.lineHeight) / 2));
				field.resize(width - 2 * inset, Math.max(1, height - 8));
			}

			@Override
			public void query(String query)
			{
				field.value(query);
			}
		};
	}

	@Override
	public GuiElement panel(IBookTheme theme, Surface surface)
	{
		return switch (surface)
		{
			case BACKDROP -> new GuiElement(0, 0).visible(false);
			case CHAPTERS, ENTRIES -> breathingSurface(OrganicWikiTheme.RIBBON, RIBBON_UV, 0.009f);
			case TITLE, ARTICLE -> surface(OrganicWikiTheme.MEMBRANE, MEMBRANE_UV);
		};
	}

	private static TexturedElement surface(ResourceLocation texture, Uv uv)
	{
		return new TexturedElement(texture, 0, 0).material(GuiMaterials.flat(texture)).uv(uv);
	}

	private static TexturedElement breathingSurface(ResourceLocation texture, Uv uv, float amplitude)
	{
		TexturedElement panel = new TexturedElement(texture, 0, 0).material(GuiMaterials.breathing(texture)).meshResolution(20, 12).uv(uv);
		panel.addEffect(new BreathingEffect().period(5.5f).amplitude(amplitude).spatialPhase(0.65f));
		return panel;
	}

	@Override
	public Optional<GuiElement> accessory(IBookTheme theme)
	{
		return Optional.of(new WikiShowcase(this.font));
	}

	private static Icon parseIcon(Component label, Optional<Component> source)
	{
		try
		{
			Icon icon = Icon.IconParser.parseTitle(label, source).icon();
			if (icon != null)
				return icon;
		}
		catch (RuntimeException exception)
		{
			Database.LOGGER.warn("Invalid wiki icon for {}: {}", label.getString(), exception.toString());
		}
		return new ItemIcon(Items.PAPER);
	}

	private static final class IconButton extends TexturedElement
	{
		private static final int IDLE_TINT = 0xff77505b;
		private static final int HOVER_TINT = 0xffb67a89;
		private static final int SELECTED_TINT = 0xffd399ab;
		private final Font font;
		private final Component title;
		private final Icon icon;
		private final ItemStack tooltipStack;
		private final BooleanSupplier selected;
		private final Runnable action;
		private final MuscleContractionEffect muscle;
		private final RippleEffect ripple;
		private final AnimatedValue glow = new AnimatedValue(0, this :: invalidate);
		private int skinTint = IDLE_TINT;
		private boolean hovered;

		private IconButton(Font font, Component title, Icon icon, BooleanSupplier selected, Runnable action, int width, IBookTheme theme)
		{
			super(OrganicWikiTheme.MEMBRANE, width, theme.rowHeight());
			this.font = font;
			this.title = title;
			this.icon = icon;
			this.tooltipStack = icon.tooltipStack();
			this.selected = selected;
			this.action = action;
			meshResolution(10, 8).uv(MEMBRANE_UV).tint(this.skinTint);
			this.muscle = addEffect(new MuscleContractionEffect().strength(0.25f).radius(20).attack(0.06f).recovery(0.2f));
			this.ripple = addEffect(new RippleEffect().amplitude(0.8f).radius(18).decay(4));
		}

		@Override
		protected boolean interactive()
		{
			return true;
		}

		@Override
		public boolean mousePressed(double x, double y, int button)
		{
			if (button != 0)
				return false;
			this.muscle.trigger(x, y);
			this.ripple.trigger(x, y);
			this.action.run();
			return true;
		}

		@Override
		public boolean mouseReleased(double x, double y, int button)
		{
			return button == 0;
		}

		@Override
		public void hover(boolean hovered)
		{
			this.hovered = hovered;
			if (this.document != null && !this.document.closed() && !closed())
				this.document.animations().play(Tween.to(this.glow, hovered ? 1 : 0, hovered ? 120 : 170, Easing.OUT_CUBIC));
			else
				this.glow.set(hovered ? 1 : 0);
		}

		@Override
		protected void onClose()
		{
			this.glow.cancelAnimation();
			super.onClose();
		}

		@Override
		public void update(double delta)
		{
			int tint = this.selected.getAsBoolean() ? SELECTED_TINT :
					MathHelper.ColorHelper.lerp(this.glow.floatValue(), IDLE_TINT, HOVER_TINT);
			if (this.skinTint != tint)
			{
				this.skinTint = tint;
				tint(tint);
			}
			super.update(delta);
		}

		@Override
		protected void draw(GuiRenderContext context, GuiGraphics graphics, float opacity)
		{
			int width = (int) this.width.get(), height = (int) this.height.get();
			super.draw(context, graphics, opacity);

			int size = Math.max(1, Math.min(width, height) - 6);
			float[] color = RenderSystem.getShaderColor().clone();
			graphics.flush();
			RenderSystem.setShaderColor(color[0], color[1], color[2], color[3] * opacity);
			try
			{
				this.icon.render(graphics, (width - size) / 2, (height - size) / 2, size, size);
				graphics.flush();
			}
			finally
			{
				RenderSystem.setShaderColor(color[0], color[1], color[2], color[3]);
			}
			GuiDocument document = this.document;
			if (this.hovered && document != null)
				context.tooltip(this.font, List.of(this.title), Optional.empty(), this.tooltipStack,
						(int) document.pointerX(), (int) document.pointerY());
		}
	}
}
