/**
 * @author ArcAnc
 * Created at: 16.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.transport.receptor.client;

import com.arcanc.biomorphosis.content.gui.component.icon.FluidIcon;
import com.arcanc.biomorphosis.content.gui.framework.component.*;
import com.arcanc.biomorphosis.content.gui.framework.render.GuiRenderContext;
import com.arcanc.biomorphosis.content.gui.framework.render.GuiScene;
import com.arcanc.biomorphosis.content.item.ReceptorFilterItem;
import com.arcanc.biomorphosis.content.network.NetworkEngine;
import com.arcanc.biomorphosis.content.network.packets.C2SReceptorEdit;
import com.arcanc.biomorphosis.content.network.packets.S2CReceptorView;
import com.arcanc.biomorphosis.content.registration.Registration;
import com.arcanc.biomorphosis.content.transport.BlockTransportEndpoint;
import com.arcanc.biomorphosis.content.transport.StackResources;
import com.arcanc.biomorphosis.content.transport.TransportRegistries;
import com.arcanc.biomorphosis.content.transport.TransportResource;
import com.arcanc.biomorphosis.content.transport.receptor.*;
import com.arcanc.biomorphosis.util.Database;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import org.lwjgl.glfw.GLFW;

import java.util.*;

public final class ReceptorScreen extends Screen
{
	private static final int SOURCE_ROWS = 8;
	private static final int WIDTH = 292;
	private static final int FORM_TOP = 48;
	private static final int ROW_HEIGHT = 24;
	private static final int SLOT_SIZE = 18;
	private static final int SLOT_STEP = 20;
	private static final int TEXT = 0xfff7eaf0;
	private static final int MUTED = 0xffcdb6c4;
	private final S2CReceptorView view;
	private final Inventory inventory;
	private final EnumMap<ReceptorMode.Field, String> values = new EnumMap<>(ReceptorMode.Field.class);
	private final LinkedHashSet<BlockTransportEndpoint> sources;
	private List<Optional<TransportResource>> samples;
	private ReceptorFilterRules rules;
	private Optional<ResourceLocation> legacyPredicate;
	private int sampleSlot = ReceptorTool.KEEP_SAMPLE;
	private Optional<BlockTransportEndpoint> source, recipient;
	private List<BlockTransportEndpoint> sourceOptions = List.of();
	private int sourcePage = -1;
	private ReceptorMode mode;
	private ReceptorSettings.Direction direction;
	private ReceptorSettings.Extraction extraction;
	private boolean deny;
	private int selectedInventorySlot = -1;
	private int panelHeight;
	private GuiScene scene = new GuiScene(WIDTH, 0);

	private ReceptorScreen(S2CReceptorView view, Inventory inventory)
	{
		super(Component.translatable(Database.GUI.Receptors.TITLE));
		this.view = view;
		this.inventory = inventory;
		this.mode = view.configuration().mode();
		ReceptorSettings options = view.configuration().settings();
		this.source = options.source();
		this.recipient = options.recipient();
		this.sources = new LinkedHashSet<>(options.sources());
		this.direction = options.direction();
		this.extraction = options.extraction();
		this.deny = options.deny();
		this.samples = options.samples();
		this.rules = options.rules();
		this.legacyPredicate = options.predicate();
		this.values.put(ReceptorMode.Field.AMOUNT, Integer.toString(options.amount()));
		this.values.put(ReceptorMode.Field.INTERVAL, Integer.toString(options.interval()));
		this.values.put(ReceptorMode.Field.PRIORITY, Integer.toString(options.priority()));
		this.values.put(ReceptorMode.Field.RESERVE, Integer.toString(options.stock()));
		this.values.put(ReceptorMode.Field.TARGET_STOCK, Integer.toString(options.stock()));
	}

	public static void open(S2CReceptorView view)
	{
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft.player != null && minecraft.player.level().dimension().location().equals(view.dimension()))
			minecraft.setScreen(new ReceptorScreen(view, minecraft.player.getInventory()));
	}

	@Override
	protected void init()
	{
		rebuild();
	}

	private void rebuild()
	{
		this.scene.close();
		int formBottom = FORM_TOP + this.mode.fields().size() * ROW_HEIGHT;
		boolean hasSamples = this.mode.fields().contains(ReceptorMode.Field.SAMPLE);
		this.panelHeight = this.sourcePage >= 0 ? 288 : formBottom + (hasSamples ? 142 : 50);
		this.scene = new GuiScene(WIDTH, this.panelHeight);
		this.scene.add(new GuiPanel(WIDTH, this.panelHeight, 0xff81576e));
		this.scene.add(new GuiPanel(WIDTH - 2, this.panelHeight - 2, 0xff261b24)).position(1, 1);
		if (this.sourcePage >= 0)
		{
			sourceList();
			return;
		}
		label(this.title.getString(), 12, 13);
		String status = this.view.paused() ? Database.GUI.Receptors.PAUSED :
				this.view.powered() ? Database.GUI.Receptors.ONLINE : Database.GUI.Receptors.OFFLINE;
		label(Component.translatable(status).getString() + "  " +
				this.view.network().map(id -> id.toString().substring(0, 8)).orElse(""), 12, 30);
		button(Component.translatable(this.mode.translationKey()), 154, 9, 125, this :: nextMode);
		int row = FORM_TOP;
		for (ReceptorMode.Field field : this.mode.fields())
		{
			label(Component.translatable(field.translationKey()).getString(), 12, row + 4);
			switch (field)
			{
				case SOURCE -> endpoint(this.source, row, () ->
				{
					this.source = cycle(this.source);
					rebuild();
				});
				case RECIPIENT -> endpoint(this.recipient, row, () ->
				{
					this.recipient = cycle(this.recipient);
					rebuild();
				});
				case SOURCES -> button(sourceSummary(), 112, row, 167, this :: openSources);
				case EXTRACTION -> this.scene.add(new ExtractionButton()).position(112, row);
				case DIRECTION -> button(Component.translatable(this.direction.translationKey()),
						112, row, 167, () ->
						{
							ReceptorSettings.Direction[] choices = ReceptorSettings.Direction.values();
							this.direction = choices[(this.direction.ordinal() + 1) % choices.length];
							rebuild();
						});
				case DENY -> button(Component.translatable(this.deny ? Database.GUI.Receptors.DENY_MATCH : Database.GUI.Receptors.ALLOW_MATCH),
						112, row, 167, () ->
						{
							this.deny = !this.deny;
							rebuild();
						});
				case SAMPLE -> this.scene.add(new SampleSlot(-1, true)).position(112, row);
				default ->
				{
					GuiTextField editor = this.scene.add(new GuiTextField(this.font, 167, 17, Component.empty(), value -> this.values.put(field, value)));
					editor.position(112, row);
					editor.value(this.values.getOrDefault(field, ""));
				}
			}
			row += ROW_HEIGHT;
		}
		if (hasSamples)
			inventory(formBottom);
		button(Component.translatable(Database.GUI.Receptors.REFRESH), 12, this.panelHeight - 28, 105, () -> send(true));
		button(Component.translatable(Database.GUI.Receptors.APPLY), 173, this.panelHeight - 28, 106, () -> send(false));
	}

	private Component sourceSummary()
	{
		return this.sources.isEmpty() ? Component.translatable(Database.GUI.Receptors.SOURCE_ALL) :
				Component.translatable(Database.GUI.Receptors.SOURCE_COUNT, this.sources.size(), ReceptorSettings.MAX_SOURCES);
	}

	private void openSources()
	{
		// Keep the order stable while toggling rows, including saved endpoints outside the current view.
		LinkedHashSet<BlockTransportEndpoint> options = new LinkedHashSet<>(this.sources);
		for (BlockTransportEndpoint endpoint : this.view.endpoints())
			if (this.recipient.filter(endpoint :: sameFace).isEmpty())
				options.add(endpoint);
		this.sourceOptions = List.copyOf(options);
		this.sourcePage = 0;
		rebuild();
	}

	private void closeSources()
	{
		this.sourcePage = -1;
		rebuild();
	}

	private void sourceList()
	{
		label(Component.translatable(Database.GUI.Receptors.SOURCES).getString(), 12, 12);
		label(sourceSummary().getString(), 151, 12);
		label(Component.translatable(Database.GUI.Receptors.SOURCE_HELP).getString(), 12, 29);
		int first = this.sourcePage * SOURCE_ROWS;
		if (this.sourceOptions.isEmpty())
			label(Component.translatable(Database.GUI.Receptors.SOURCE_EMPTY).getString(), 12, FORM_TOP);
		for (int index = first; index < Math.min(first + SOURCE_ROWS, this.sourceOptions.size()); index++)
		{
			BlockTransportEndpoint endpoint = this.sourceOptions.get(index);
			boolean selected = this.sources.contains(endpoint);
			boolean available = this.view.endpoints().contains(endpoint) && this.recipient.filter(endpoint :: sameFace).isEmpty();
			boolean enabled = selected || available && this.sources.size() < ReceptorSettings.MAX_SOURCES;
			MutableComponent text = Component.literal(selected ? "[x]  " : "[ ]  ").append(describe(Optional.of(endpoint)));
			if (!available)
				text.append("  ").append(Component.translatable(Database.GUI.Receptors.SOURCE_UNAVAILABLE));
			int color = !available ? 0xffffb492 : enabled ? TEXT : 0xff9d8995;
			GuiButton row = this.scene.add(new GuiButton(this.font, text, WIDTH - 24, 19, selected ? 0xff285953 : 0xff53384a,
					selected ? 0xff39776e : 0xff80556d, color, () ->
			{
				if (!enabled)
					return;
				if (!this.sources.remove(endpoint))
					this.sources.add(endpoint);
				rebuild();
			}));
			row.position(12, FORM_TOP + (index - first) * 22);
		}
		int pages = Math.max(1, Math.ceilDiv(this.sourceOptions.size(), SOURCE_ROWS));
		if (this.sourcePage > 0)
			button(Component.literal("<"), 12, 228, 30, () -> changeSourcePage(-1));
		if (this.sourcePage + 1 < pages)
			button(Component.literal(">"), WIDTH - 42, 228, 30, () -> changeSourcePage(1));
		label((this.sourcePage + 1) + " / " + pages, 130, 233);
		button(Component.translatable(Database.GUI.Receptors.SOURCE_RESET), 12, 258, 128, () ->
		{
			this.sources.clear();
			openSources();
		});
		button(Component.translatable("gui.done"), 152, 258, 128, this :: closeSources);
	}

	private void changeSourcePage(int delta)
	{
		int page = this.sourcePage + delta;
		if (page < 0 || page * SOURCE_ROWS >= this.sourceOptions.size())
			return;
		this.sourcePage = page;
		rebuild();
	}

	private void nextMode()
	{
		List<ReceptorMode> modes = ReceptorTypes.MODES.stream().toList();
		int previous = this.mode.defaultAmount();
		this.mode = modes.get((modes.indexOf(this.mode) + 1) % modes.size());
		if (Integer.toString(previous).equals(this.values.get(ReceptorMode.Field.AMOUNT)))
			this.values.put(ReceptorMode.Field.AMOUNT, Integer.toString(this.mode.defaultAmount()));
		rebuild();
	}

	private void inventory(int y)
	{
		label(Component.translatable(Database.GUI.Receptors.SAMPLE_HELP).getString(), 12, y + 2);
		int columns = Inventory.getSelectionSize();
		int left = (WIDTH - columns * SLOT_STEP) / 2;
		for (int slot = 0; slot < Inventory.INVENTORY_SIZE; slot++)
		{
			int row = Math.floorMod(slot - columns, Inventory.INVENTORY_SIZE) / columns;
			this.scene.add(new SampleSlot(slot, false)).position(left + slot % columns * SLOT_STEP, y + 17 + row * SLOT_STEP);
		}
	}

	private void endpoint(Optional<BlockTransportEndpoint> endpoint, int row, Runnable changed)
	{
		button(Component.literal(describe(endpoint)), 112, row, 167, changed);
	}

	private String describe(Optional<BlockTransportEndpoint> value)
	{
		return value.map(endpoint -> Component.translatable(Database.GUI.Receptors.ENDPOINT, endpoint.block().pos().toShortString(),
				endpoint.side().getName(), endpoint.resourceTypes().contains(TransportRegistries.FLUID.get()) ?
						Component.translatable(Database.GUI.Receptors.FLUID) : Component.translatable(Database.GUI.Receptors.ITEM)).
				getString()).orElseGet(() -> Component.translatable(Database.GUI.Receptors.NONE).getString());
	}

	private Optional<BlockTransportEndpoint> cycle(Optional<BlockTransportEndpoint> current)
	{
		List<BlockTransportEndpoint> endpoints = this.view.endpoints();
		int next = current.map(endpoints :: indexOf).orElse(-1) + 1;
		return next >= endpoints.size() ? Optional.empty() : Optional.of(endpoints.get(next));
	}

	private void label(String label, int x, int y)
	{
		this.scene.add(new GuiText(label, MUTED)).position(x, y);
	}

	private void button(Component label, int x, int y, int width, Runnable action)
	{
		this.scene.add(new GuiButton(this.font, label, width, 18, 0xff53384a, 0xff80556d, TEXT, action)).position(x, y);
	}

	private int number(ReceptorMode.Field field)
	{
		return Integer.parseInt(this.values.get(field));
	}

	private void copySample()
	{
		if (this.selectedInventorySlot < 0)
			return;
		int index = this.selectedInventorySlot;
		ItemStack stack = this.inventory.getItem(index);
		if (!stack.isEmpty())
		{
			this.samples = ReceptorTool.readSamples(stack);
			this.rules = ReceptorFilterItem.rules(stack);
			this.legacyPredicate = Optional.empty();
			this.sampleSlot = index;
		}
		this.selectedInventorySlot = -1;
	}

	private void send(boolean refresh)
	{
		ReceptorConfiguration configuration = this.view.configuration();
		if (!refresh)
			try
			{
				ReceptorSettings options = new ReceptorSettings(this.source, this.recipient, this.legacyPredicate,
						this.samples, this.rules, number(ReceptorMode.Field.AMOUNT), number(ReceptorMode.Field.INTERVAL),
						number(ReceptorMode.Field.PRIORITY), number(this.mode.fields().contains(ReceptorMode.Field.TARGET_STOCK) ?
						ReceptorMode.Field.TARGET_STOCK : ReceptorMode.Field.RESERVE), this.direction, this.deny, List.copyOf(this.sources),
						this.mode.fields().contains(ReceptorMode.Field.EXTRACTION) ? this.extraction : ReceptorSettings.Extraction.FIRST);
				configuration = new ReceptorConfiguration(this.mode, options);
			}
			catch (RuntimeException exception)
			{
				label(Component.translatable(Database.GUI.Receptors.INVALID).getString(), 12, this.panelHeight - 43);
				return;
			}
		NetworkEngine.sendToServer(new C2SReceptorEdit(this.view.dimension(), this.view.id(), this.view.revision(), configuration,
				refresh ? ReceptorTool.KEEP_SAMPLE : this.sampleSlot, refresh));
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick)
	{
		graphics.fill(0, 0, this.width, this.height, 0x77000000);
		float scale = Math.min(1, Math.min((this.width - 12f) / WIDTH, (this.height - 12f) / this.panelHeight));
		graphics.pose().pushPose();
		graphics.pose().translate((this.width - WIDTH * scale) / 2, (this.height - this.panelHeight * scale) / 2, 0);
		graphics.pose().scale(scale, scale, 1);
		this.scene.render(graphics, mouseX, mouseY, partialTick);
		graphics.pose().popPose();
	}

	@Override
	public boolean mouseClicked(double x, double y, int button)
	{
		return this.scene.mouseClicked(x, y, button) || super.mouseClicked(x, y, button);
	}

	@Override
	public boolean mouseReleased(double x, double y, int button)
	{
		return this.scene.mouseReleased(x, y, button) || super.mouseReleased(x, y, button);
	}

	@Override
	public boolean mouseScrolled(double x, double y, double horizontal, double vertical)
	{
		if (this.sourcePage >= 0 && vertical != 0)
		{
			changeSourcePage(vertical > 0 ? -1 : 1);
			return true;
		}
		return super.mouseScrolled(x, y, horizontal, vertical);
	}

	@Override
	public boolean keyPressed(int key, int scanCode, int modifiers)
	{
		if (this.sourcePage >= 0 && key == GLFW.GLFW_KEY_ESCAPE)
		{
			closeSources();
			return true;
		}
		return this.scene.keyPressed(key, scanCode, modifiers) || super.keyPressed(key, scanCode, modifiers);
	}

	@Override
	public boolean charTyped(char key, int modifiers)
	{
		return this.scene.charTyped(key, modifiers) || super.charTyped(key, modifiers);
	}

	@Override
	public boolean isPauseScreen()
	{
		return false;
	}

	@Override
	public void removed()
	{
		this.scene.close();
		super.removed();
	}

	private final class ExtractionButton extends GuiElement
	{
		private static final int BUTTON_WIDTH = 167;
		private static final int BUTTON_HEIGHT = 20;
		private static final ReceptorSettings.Extraction[] MODES = ReceptorSettings.Extraction.values();
		private boolean hovered;

		private ExtractionButton()
		{
			super(BUTTON_WIDTH, BUTTON_HEIGHT);
		}

		@Override
		protected boolean interactive()
		{
			return true;
		}

		@Override
		public void hover(boolean hovered)
		{
			this.hovered = hovered;
			invalidate();
		}

		@Override
		public boolean mousePressed(double x, double y, int button)
		{
			if (button != 0)
				return false;
			extraction = MODES[(extraction.ordinal() + 1) % MODES.length];
			invalidate();
			return true;
		}

		@Override
		public boolean mouseReleased(double x, double y, int button)
		{
			return button == 0;
		}

		@Override
		protected void draw(GuiRenderContext context, GuiGraphics graphics, float opacity)
		{
			int accent = switch (extraction)
			{
				case FIRST -> 0xffffbf78;
				case ROUND_ROBIN -> 0xff80e4cb;
				case RANDOM -> 0xffd3abff;
			};
			graphics.fill(0, 0, BUTTON_WIDTH, BUTTON_HEIGHT, this.hovered ? accent : 0xff81576e);
			graphics.fill(1, 1, BUTTON_WIDTH - 1, BUTTON_HEIGHT - 1, this.hovered ? 0xff704960 : 0xff53384a);
			graphics.fill(1, 1, 23, BUTTON_HEIGHT - 1, 0xff332833);
			drawIcon(graphics, accent);
			MutableComponent name = Component.translatable(extraction.translationKey());
			graphics.drawString(font, font.plainSubstrByWidth(name.getString(), 109), 29,
					(BUTTON_HEIGHT - font.lineHeight) / 2, TEXT, false);
			for (ReceptorSettings.Extraction mode : MODES)
			{
				int left = 142 + 7 * mode.ordinal();
				graphics.fill(left, 8, left + 4, 12, mode == extraction ? accent : 0xff966b82);
			}
			if (this.hovered && this.document != null)
				context.tooltip(font, List.of(name.withColor(accent & 0xffffff),
								Component.translatable(extraction.translationKey() + ".help"),
								Component.translatable(Database.GUI.Receptors.EXTRACTION + ".hint").withColor(MUTED & 0xffffff)),
						Optional.empty(), ItemStack.EMPTY, (int)this.document.pointerX(), (int)this.document.pointerY());
		}

		private void drawIcon(GuiGraphics graphics, int color)
		{
			switch (extraction)
			{
				case FIRST ->
				{
					// The highlighted top row is the first matching slot.
					graphics.fill(5, 4, 15, 6, color);
					graphics.fill(5, 9, 15, 11, MUTED);
					graphics.fill(5, 14, 15, 16, MUTED);
					graphics.fill(15, 2, 17, 8, color);
					graphics.fill(17, 3, 18, 7, color);
					graphics.fill(18, 4, 19, 6, color);
				}
				case ROUND_ROBIN ->
				{
					graphics.fill(6, 4, 16, 6, color);
					graphics.fill(5, 5, 7, 10, color);
					graphics.fill(15, 2, 17, 8, color);
					graphics.fill(17, 3, 18, 7, color);
					graphics.fill(18, 4, 19, 6, color);
					graphics.fill(8, 14, 18, 16, color);
					graphics.fill(17, 10, 19, 15, color);
					graphics.fill(7, 12, 9, 18, color);
					graphics.fill(6, 13, 7, 17, color);
					graphics.fill(5, 14, 6, 16, color);
				}
				case RANDOM ->
				{
					graphics.fill(6, 3, 18, 17, color);
					graphics.fill(5, 4, 19, 16, color);
					for (int x = 8; x <= 14; x += 6)
						for (int y = 6; y <= 12; y += 6)
							graphics.fill(x, y, x + 2, y + 2, 0xff332833);
					graphics.fill(11, 9, 13, 11, 0xff332833);
				}
			}
		}
	}

	private final class SampleSlot extends GuiElement
	{
		private final int slot;
		private final boolean sample;
		private boolean hovered;

		private SampleSlot(int slot, boolean sample)
		{
			super(SLOT_SIZE, SLOT_SIZE);
			this.slot = slot;
			this.sample = sample;
		}

		@Override
		protected boolean interactive()
		{
			return true;
		}

		@Override
		public void hover(boolean hovered)
		{
			this.hovered = hovered;
		}

		@Override
		public boolean mousePressed(double x, double y, int button)
		{
			if (button == 1 && this.sample)
			{
				samples = List.of();
				rules = ReceptorFilterRules.EMPTY;
				legacyPredicate = Optional.empty();
				sampleSlot = ReceptorTool.CLEAR_SAMPLE;
			}
			else if (button == 0 && !this.sample)
				selectedInventorySlot = inventory.getItem(this.slot).isEmpty() ? -1 : this.slot;
			else if (button == 0)
				copySample();
			return button == 0 || button == 1 && this.sample;
		}

		@Override
		public boolean mouseReleased(double x, double y, int button)
		{
			if (button == 0 && !this.sample && this.document != null &&
					this.document.hit(globalX(x, y), globalY(x, y)) instanceof SampleSlot target && target.sample)
				copySample();
			return button == 0 || button == 1 && this.sample;
		}

		@Override
		protected void draw(GuiRenderContext context, GuiGraphics graphics, float opacity)
		{
			boolean selected = !this.sample && selectedInventorySlot == this.slot;
			graphics.fill(0, 0, SLOT_SIZE, SLOT_SIZE, selected ? 0xffe8bd8a : this.hovered ? 0xffc591ae : 0xff81576e);
			graphics.fill(1, 1, SLOT_SIZE - 1, SLOT_SIZE - 1, this.sample ? 0xff423247 : 0xff332833);
			if (this.sample)
			{
				drawSamples(context, graphics);
				return;
			}
			ItemStack stack = inventory.getItem(this.slot);
			if (stack.isEmpty())
				return;
			graphics.renderItem(stack, 1, 1);
			graphics.renderItemDecorations(font, stack, 1, 1);
			if (this.hovered && this.document != null)
				context.tooltip(font, getTooltipFromItem(Minecraft.getInstance(), stack), stack.getTooltipImage(), stack,
						(int)this.document.pointerX(), (int)this.document.pointerY());
		}

		private void drawSamples(GuiRenderContext context, GuiGraphics graphics)
		{
			List<TransportResource> resources = samples.stream().flatMap(Optional :: stream).toList();
			if (resources.size() > 1 || !rules.entries().isEmpty() || legacyPredicate.isPresent())
			{
				graphics.renderItem(new ItemStack(Registration.ItemReg.RECEPTOR_FILTER.get()), 1, 1);
				MutableComponent label = legacyPredicate.isPresent() ? Component.translatable(Database.GUI.Receptors.FILTER_LEGACY) :
						Component.translatable(Database.GUI.Receptors.FILTER_COUNT, resources.size() + rules.entries().size());
				graphics.drawString(font, label, 24, 5, MUTED, false);
				if (this.hovered && this.document != null)
				{
					ArrayList<Component> lines = new ArrayList<Component>();
					legacyPredicate.ifPresent(id -> lines.add(Component.literal(id.toString())));
					resources.stream().map(TransportResource :: displayName).forEach(lines :: add);
					rules.entries().stream().map(ReceptorFilterScreen :: ruleLabel).forEach(lines :: add);
					context.tooltip(font, lines, Optional.empty(), ItemStack.EMPTY,
							(int)this.document.pointerX(), (int)this.document.pointerY());
				}
				return;
			}
			if (resources.isEmpty())
				return;
			TransportResource resource = resources.getFirst();
			if (resource instanceof StackResources.Fluid fluid)
			{
				FluidStack stack = fluid.stack();
				new FluidIcon(stack).render(graphics, 1, 1, 16, 16);
				if (this.hovered && this.document != null)
					context.tooltip(font, List.of(stack.getHoverName()), Optional.empty(), ItemStack.EMPTY,
							(int)this.document.pointerX(), (int)this.document.pointerY());
				return;
			}

			if (resource instanceof StackResources.Item item)
			{
				ItemStack stack = item.stack();
				graphics.renderItem(stack, 1, 1);
				if (this.hovered && this.document != null)
					context.tooltip(font, getTooltipFromItem(Minecraft.getInstance(), stack), stack.getTooltipImage(), stack,
							(int)this.document.pointerX(), (int)this.document.pointerY());
			}
		}
	}
}
