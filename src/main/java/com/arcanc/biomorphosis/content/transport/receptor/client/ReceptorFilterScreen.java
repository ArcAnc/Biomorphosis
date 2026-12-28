/**
 * @author ArcAnc
 * Created at: 17.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.transport.receptor.client;

import com.arcanc.biomorphosis.content.network.NetworkEngine;
import com.arcanc.biomorphosis.content.network.packets.C2SReceptorFilterRules;
import com.arcanc.biomorphosis.content.transport.receptor.ReceptorFilterMenu;
import com.arcanc.biomorphosis.content.transport.receptor.ReceptorFilterRules;
import com.arcanc.biomorphosis.content.transport.receptor.ReceptorSettings;
import com.arcanc.biomorphosis.content.transport.receptor.ReceptorTool;
import com.arcanc.biomorphosis.util.Database;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class ReceptorFilterScreen extends AbstractContainerScreen<ReceptorFilterMenu>
{
	private static final int RULES_X = 180;
	private static final int RULES_Y = 52;
	private static final int RULE_ROW = 15;
	private final List<Button> removeRules = new ArrayList<>();
	private ReceptorFilterRules rules;
	private ReceptorFilterRules.Kind kind = ReceptorFilterRules.Kind.TAG;
	private EditBox ruleInput;
	private Button addRule, matchMode;
	private boolean sampleClick;
	private static final int TAG_ROWS = 6;
	private int tagSlot = -1;
	private int tagPage;
	private List<ReceptorFilterRules.Rule> tags = List.of();
	private final List<Button> tagButtons = new ArrayList<>();
	private Button previousPage, nextPage;

	public ReceptorFilterScreen(ReceptorFilterMenu menu, Inventory inventory, Component title)
	{
		super(menu, inventory, title);
		this.rules = menu.rules();
		this.imageWidth = 318;
		this.imageHeight = 167;
		this.inventoryLabelY = 73;
	}

	@Override
	protected void init()
	{
		super.init();
		this.removeRules.clear();
		this.tagButtons.clear();
		if (this.tagSlot >= 0)
		{
			initTags();
			return;
		}
		addRenderableWidget(Button.builder(kindLabel(this.kind), button ->
		{
			ReceptorFilterRules.Kind[] kinds = ReceptorFilterRules.Kind.values();
			this.kind = kinds[(this.kind.ordinal() + 1) % kinds.length];
			button.setMessage(kindLabel(this.kind));
			updateRuleInput();
		}).bounds(this.leftPos + RULES_X, this.topPos + 24, 49, 17).build());
		String input = this.ruleInput == null ? "" : this.ruleInput.getValue();
		this.ruleInput = new EditBox(this.font, this.leftPos + RULES_X + 51, this.topPos + 24, 58, 17,
				Component.translatable(Database.GUI.Receptors.FILTER_RULES));
		this.ruleInput.setMaxLength(128);
		this.ruleInput.setValue(input);
		addRenderableWidget(this.ruleInput);
		this.addRule = addRenderableWidget(Button.builder(Component.literal("+"), button -> addRule()).
				bounds(this.leftPos + RULES_X + 111, this.topPos + 24, 18, 17).build());
		this.ruleInput.setResponder(value -> updateRuleInput());
		for (int index = 0; index < ReceptorFilterRules.MAX_RULES; index++)
		{
			int slot = index;
			this.removeRules.add(addRenderableWidget(Button.builder(Component.literal("×"), button -> removeRule(slot)).
					bounds(this.leftPos + RULES_X + 111, this.topPos + RULES_Y - 3 + index * RULE_ROW, 18, 13).build()));
		}
		this.matchMode = addRenderableWidget(Button.builder(Component.empty(), button ->
				setRules(new ReceptorFilterRules(this.rules.entries(), !this.rules.requireAll()))).
				bounds(this.leftPos + RULES_X, this.topPos + 144, 129, 17).build());
		updateRules();
	}

	private void showTags(int slot)
	{
		this.tagSlot = slot;
		this.tagPage = 0;
		this.tags = slot < 0 ? List.of() : ReceptorTool.sampleTags(this.menu.getSlot(slot).getItem());
		rebuildWidgets();
	}

	private void initTags()
	{
		int x = this.leftPos + RULES_X;
		this.previousPage = addRenderableWidget(Button.builder(Component.literal("<"), button -> changePage(-1)).
				bounds(x, this.topPos + 23, 20, 17).build());
		this.nextPage = addRenderableWidget(Button.builder(Component.literal(">"), button -> changePage(1)).
				bounds(x + 109, this.topPos + 23, 20, 17).build());
		for (int row = 0; row < TAG_ROWS; row++)
		{
			int index = row;
			this.tagButtons.add(addRenderableWidget(Button.builder(Component.empty(), button ->
					toggleTag(this.tags.get(this.tagPage * TAG_ROWS + index))).
					bounds(x, this.topPos + 44 + row * 16, 129, 15).build()));
		}
		addRenderableWidget(Button.builder(Component.translatable("gui.done"), button -> showTags(-1)).
				bounds(x, this.topPos + 144, 129, 17).build());
		updateTags();
	}

	private void changePage(int delta)
	{
		int page = this.tagPage + delta;
		if (page < 0 || page * TAG_ROWS >= this.tags.size())
			return;
		this.tagPage = page;
		updateTags();
	}

	private void toggleTag(ReceptorFilterRules.Rule tag)
	{
		ArrayList<ReceptorFilterRules.Rule> entries = new ArrayList<>(this.rules.entries());
		if (!entries.remove(tag))
		{
			if (entries.size() >= ReceptorFilterRules.MAX_RULES)
				return;
			entries.add(tag);
		}
		setRules(new ReceptorFilterRules(entries, this.rules.requireAll()));
	}

	private void updateTags()
	{
		this.previousPage.active = this.tagPage > 0;
		this.nextPage.active = (this.tagPage + 1) * TAG_ROWS < this.tags.size();
		for (int row = 0; row < TAG_ROWS; row++)
		{
			int index = this.tagPage * TAG_ROWS + row;
			Button button = this.tagButtons.get(row);
			button.visible = index < this.tags.size();
			if (!button.visible)
				continue;
			ReceptorFilterRules.Rule tag = this.tags.get(index);
			boolean selected = this.rules.entries().contains(tag);
			button.active = selected || this.rules.entries().size() < ReceptorFilterRules.MAX_RULES;
			button.setMessage(Component.literal((selected ? "[x] " : "[ ] ") + tag.value()));
			button.setTooltip(Tooltip.create(Component.literal("#" + tag.value())));
		}
	}

	private void updateRules()
	{
		for (int index = 0; index < this.removeRules.size(); index++)
			this.removeRules.get(index).visible = index < this.rules.entries().size();
		this.matchMode.setMessage(Component.translatable(this.rules.requireAll() ? Database.GUI.Receptors.FILTER_ALL : Database.GUI.Receptors.FILTER_ANY));
		this.matchMode.setTooltip(Tooltip.create(Component.translatable(this.rules.requireAll() ?
				Database.GUI.Receptors.FILTER_ALL_HELP : Database.GUI.Receptors.FILTER_ANY_HELP)));
		updateRuleInput();
	}

	private void updateRuleInput()
	{
		this.ruleInput.setHint(Component.literal(switch (this.kind)
		{
			case TAG -> "#minecraft:logs";
			case MOD_ID -> "minecraft";
			case ITEM -> "minecraft:coal";
			case FLUID -> "minecraft:water";
		}));
		Optional<ReceptorFilterRules.Rule> entry = ReceptorFilterRules.Rule.parse(this.kind, this.ruleInput.getValue());
		this.addRule.active = this.rules.entries().size() < ReceptorFilterRules.MAX_RULES &&
				entry.filter(rule -> !this.rules.entries().contains(rule)).isPresent();
		this.ruleInput.setTextColor(entry.isPresent() || this.ruleInput.getValue().isBlank() ? 0xfff7eaf0 : 0xfff5a194);
	}

	private void addRule()
	{
		if (!this.addRule.active)
			return;
		ReceptorFilterRules.Rule.parse(this.kind, this.ruleInput.getValue()).ifPresent(rule ->
		{
			ArrayList<ReceptorFilterRules.Rule> entries = new ArrayList<>(this.rules.entries());
			entries.add(rule);
			setRules(new ReceptorFilterRules(entries, this.rules.requireAll()));
			this.ruleInput.setValue("");
		});
	}

	private void removeRule(int slot)
	{
		ArrayList<ReceptorFilterRules.Rule> entries = new ArrayList<>(this.rules.entries());
		entries.remove(slot);
		setRules(new ReceptorFilterRules(entries, this.rules.requireAll()));
	}

	private void setRules(ReceptorFilterRules rules)
	{
		this.rules = rules;
		NetworkEngine.sendToServer(new C2SReceptorFilterRules(this.menu.containerId, rules));
		if (this.tagSlot >= 0)
			updateTags();
		else
			updateRules();
	}

	static Component kindLabel(ReceptorFilterRules.Kind kind)
	{
		return Component.translatable(Database.GUI.Receptors.FILTER_KIND + kind.getSerializedName());
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick)
	{
		super.render(graphics, mouseX, mouseY, partialTick);
		renderTooltip(graphics, mouseX, mouseY);
		if (this.tagSlot >= 0)
			return;
		int row = mouseY - this.topPos - RULES_Y;
		if (mouseX >= this.leftPos + RULES_X && mouseX < this.leftPos + RULES_X + 109 && row >= 0 &&
				row / RULE_ROW < this.rules.entries().size())
			graphics.renderTooltip(this.font, ruleLabel(this.rules.entries().get(row / RULE_ROW)), mouseX, mouseY);
	}

	@Override
	protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY)
	{
		int x = this.leftPos;
		int y = this.topPos;
		graphics.fill(x, y, x + this.imageWidth, y + this.imageHeight, 0xff81576e);
		graphics.fill(x + 1, y + 1, x + this.imageWidth - 1, y + this.imageHeight - 1, 0xff261b24);
		graphics.fill(x + 175, y + 7, x + 176, y + this.imageHeight - 7, 0xff81576e);
		for (Slot slot : this.menu.slots)
		{
			int left = x + slot.x;
			int top = y + slot.y;
			graphics.fill(left - 1, top - 1, left + 17, top + 17, slot.index == this.tagSlot ? 0xffffcf77 : 0xff81576e);
			graphics.fill(left, top, left + 16, top + 16, slot.index < ReceptorSettings.MAX_SAMPLES ? 0xff423247 : 0xff332833);
		}
	}

	@Override
	protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY)
	{
		graphics.drawString(this.font, this.title, this.titleLabelX, this.titleLabelY, 0xfff7eaf0, false);
		graphics.drawString(this.font, Component.translatable(Database.GUI.Receptors.FILTER_COPY), 8, 18, 0xffcdb6c4, false);
		graphics.drawString(this.font, Component.translatable(Database.GUI.Receptors.FILTER_TAG_HELP), 8, 28, 0xfff7da96, false);
		graphics.drawString(this.font, Component.translatable(Database.GUI.Receptors.FILTER_CLEAR), 8, 38, 0xffcdb6c4, false);
		graphics.drawString(this.font, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY, 0xfff7eaf0, false);
		if (this.tagSlot >= 0)
		{
			graphics.drawString(this.font, Component.translatable(Database.GUI.Receptors.FILTER_TAGS,
					this.rules.entries().size(), ReceptorFilterRules.MAX_RULES), RULES_X, 8, 0xfff7eaf0, false);
			if (this.tags.isEmpty())
				graphics.drawCenteredString(this.font, Component.translatable(Database.GUI.Receptors.FILTER_NO_TAGS),
						RULES_X + 64, 65, 0xffcdb6c4);
			else
				graphics.drawCenteredString(this.font, (this.tagPage + 1) + " / " + Math.ceilDiv(this.tags.size(), TAG_ROWS),
						RULES_X + 64, 28, 0xfff7eaf0);
			return;
		}
		graphics.drawString(this.font, Component.translatable(Database.GUI.Receptors.FILTER_RULES), RULES_X, 8, 0xfff7eaf0, false);
		for (int index = 0; index < this.rules.entries().size(); index++)
			graphics.drawString(this.font, this.font.plainSubstrByWidth(ruleLabel(this.rules.entries().get(index)).getString(), 107),
					RULES_X, RULES_Y + index * RULE_ROW, 0xffcdb6c4, false);
	}

	static Component ruleLabel(ReceptorFilterRules.Rule rule)
	{
		return kindLabel(rule.kind()).copy().append("  ").append(rule.value());
	}

	@Override
	public boolean keyPressed(int key, int scanCode, int modifiers)
	{
		if (this.tagSlot >= 0 && key == GLFW.GLFW_KEY_ESCAPE)
		{
			showTags(-1);
			return true;
		}
		if (this.tagSlot < 0 && this.ruleInput.isFocused() && key != GLFW.GLFW_KEY_ESCAPE && key != GLFW.GLFW_KEY_TAB)
		{
			if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER)
				addRule();
			else
				this.ruleInput.keyPressed(key, scanCode, modifiers);
			return true;
		}
		return super.keyPressed(key, scanCode, modifiers);
	}

	@Override
	public boolean mouseScrolled(double x, double y, double horizontal, double vertical)
	{
		if (this.tagSlot >= 0 && vertical != 0 && x >= this.leftPos + RULES_X && x < this.leftPos + this.imageWidth &&
				y >= this.topPos && y < this.topPos + this.imageHeight)
		{
			changePage(vertical > 0 ? -1 : 1);
			return true;
		}
		return super.mouseScrolled(x, y, horizontal, vertical);
	}

	@Override
	public boolean mouseClicked(double x, double y, int button)
	{
		double column = x - this.leftPos - ReceptorFilterMenu.SLOT_LEFT;
		double row = y - this.topPos - ReceptorFilterMenu.SAMPLES_Y;
		if ((button == 0 || button == 1) && column >= 0 && row >= 0 && row < 16 &&
				column < ReceptorSettings.MAX_SAMPLES * ReceptorFilterMenu.SLOT_STEP && column % ReceptorFilterMenu.SLOT_STEP < 16)
		{
			int index = (int)column / ReceptorFilterMenu.SLOT_STEP;
			Slot slot = this.menu.getSlot(index);
			if (button == 0 && this.menu.getCarried().isEmpty() && slot.hasItem())
				showTags(this.tagSlot == index ? -1 : index);
			else
			{
				slotClicked(slot, index, button, ClickType.PICKUP);
				if (index == this.tagSlot)
					showTags(-1);
			}
			this.sampleClick = true;
			return true;
		}
		return super.mouseClicked(x, y, button);
	}

	@Override
	public boolean mouseReleased(double x, double y, int button)
	{
		if (this.sampleClick && (button == 0 || button == 1))
		{
			this.sampleClick = false;
			return true;
		}
		return super.mouseReleased(x, y, button);
	}
}
