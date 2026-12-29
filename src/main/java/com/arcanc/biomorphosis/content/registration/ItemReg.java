/**
 * @author ArcAnc
 * Created at: 07.02.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.registration;

import com.arcanc.biomorphosis.content.item.BioArmorItem;
import com.arcanc.biomorphosis.content.item.BioBaseBlockItem;
import com.arcanc.biomorphosis.content.item.BioBaseItem;
import com.arcanc.biomorphosis.content.item.BioBook;
import com.arcanc.biomorphosis.content.item.BioHoeItem;
import com.arcanc.biomorphosis.content.item.BioIconItem;
import com.arcanc.biomorphosis.content.item.BioTiers;
import com.arcanc.biomorphosis.content.item.FluidCapsuleItem;
import com.arcanc.biomorphosis.content.item.GeneInjector;
import com.arcanc.biomorphosis.content.item.ReceptorFilterItem;
import com.arcanc.biomorphosis.content.item.SquadCommanderItem;
import com.arcanc.biomorphosis.content.item.WrenchItem;
import com.arcanc.biomorphosis.util.Database;
import com.arcanc.biomorphosis.util.enumextensions.RarityExtension;

import java.util.function.Consumer;
import java.util.function.Function;
import net.minecraft.Util;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.HoeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ItemReg
{
	public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Database.MOD_ID);

	static final Consumer<Item.Properties> baseProps = props -> props.rarity(RarityExtension.BIO_COMMON.getValue());

	public static final DeferredItem<BioIconItem> CREATIVE_TAB_ICON = registerIcon("creative_tab_icon");
	public static final DeferredItem<BioBaseItem> QUEENS_BRAIN = register("queens_brain", BioBaseItem :: new, properties -> properties.rarity(RarityExtension.BIO_RARE.getValue()));
	public static final DeferredItem<BioBaseItem> ANTENNAS = register("antennas", BioBaseItem::new, properties -> properties.rarity(RarityExtension.BIO_COMMON.getValue()));
	public static final DeferredItem<BioBaseItem> GUARD_ARMOR_PIECE = register("guard_armor_piece", BioBaseItem::new, properties -> properties.rarity(RarityExtension.BIO_COMMON.getValue()));
	public static final DeferredItem<BioBaseItem> INFESTOR_STING = register("infestor_sting", BioBaseItem::new, properties -> properties.rarity(RarityExtension.BIO_COMMON.getValue()));
	public static final DeferredItem<BioBaseItem> SWARMLING_HEAD = register("swarmling_head", BioBaseItem::new, properties -> properties.rarity(RarityExtension.BIO_COMMON.getValue()));
	public static final DeferredItem<BioBaseItem> ZIRIS_WING = register("ziris_wing", BioBaseItem::new, properties -> properties.rarity(RarityExtension.BIO_COMMON.getValue()));
	public static final DeferredItem<SquadCommanderItem> SQUAD_COMMANDER = register("squad_commander", SquadCommanderItem :: new,
			properties -> properties.stacksTo(1).rarity(RarityExtension.BIO_COMMON.getValue()));
	public static final DeferredItem<WrenchItem> WRENCH = register("wrench", WrenchItem :: new, properties -> properties.rarity(RarityExtension.BIO_COMMON.getValue()));
	public static final DeferredItem<ReceptorFilterItem> RECEPTOR_FILTER = register("receptor_filter", ReceptorFilterItem :: new,
			properties -> properties.stacksTo(1).rarity(RarityExtension.BIO_COMMON.getValue()));
	public static final DeferredItem<BioBaseItem> FLESH_PIECE = register("flesh_piece", BioBaseItem ::new, properties -> properties.rarity(RarityExtension.BIO_COMMON.getValue()));
	public static final DeferredItem<FluidCapsuleItem.Residue> CAPSULE_RESIDUE = register("capsule_residue", FluidCapsuleItem.Residue :: new, properties -> properties.stacksTo(1));
	public static final DeferredItem<FluidCapsuleItem> FLUID_CAPSULE = register("fluid_capsule", FluidCapsuleItem :: new, properties -> properties.stacksTo(1).rarity(RarityExtension.BIO_COMMON.getValue()));
	public static final DeferredItem<BioBook> BOOK = register("book", BioBook :: new, properties -> properties.stacksTo(1).rarity(RarityExtension.BIO_COMMON.getValue()));
	public static final DeferredItem<Item> FORGE_UPGRADE = register("forge_upgrade", BioBaseItem :: new, properties -> properties.stacksTo(1).rarity(RarityExtension.BIO_RARE.getValue()));
	public static final DeferredItem<GeneInjector> INJECTOR = register("injector", GeneInjector :: new, properties -> properties.stacksTo(1).durability(100).attributes(ItemAttributeModifiers.builder().
					add(
							Attributes.ATTACK_DAMAGE,
							new AttributeModifier(Item.BASE_ATTACK_DAMAGE_ID, 3, AttributeModifier.Operation.ADD_VALUE),
							EquipmentSlotGroup.MAINHAND
					).
					add(
							Attributes.ATTACK_SPEED,
							new AttributeModifier(Item.BASE_ATTACK_SPEED_ID, -1.4d, AttributeModifier.Operation.ADD_VALUE),
							EquipmentSlotGroup.MAINHAND
					).
					build()).
					rarity(RarityExtension.BIO_COMMON.getValue()));

	public static final DeferredItem<BioBaseBlockItem> MEAT_MELON_SEEDS = register("meat_melon_seeds", props -> new BioBaseBlockItem(BlockReg.MEAT_MELON_STEM.get(), props)
			{
				@Override
				public String getDescriptionId()
				{
					return this.getOrCreateDescriptionId();
				}

				@Override
				protected String getOrCreateDescriptionId()
				{
					if (this.descriptionId == null)
						this.descriptionId = Database.itemDescriptionKey(this);
					return this.descriptionId;
				}
			},
			properties -> properties.rarity(RarityExtension.BIO_COMMON.getValue()));

	public static final DeferredItem<BioHoeItem> FLESH_HOE = register("flesh_hoe", properties -> new BioHoeItem(BioTiers.FLESH, properties),
			properties -> properties.rarity(RarityExtension.BIO_COMMON.getValue()).
					attributes(HoeItem.createAttributes(BioTiers.FLESH, 0, -3)));

	public static final DeferredHolder<Item, BioArmorItem> LIFELESS_HELMET = register("lifeless_helmet",
			properties ->
					new BioArmorItem(ArmorMaterialReg.LIFELESS, ArmorItem.Type.HELMET, properties),
			properties -> properties.rarity(RarityExtension.BIO_COMMON.getValue()).durability(150));

	public static final DeferredHolder<Item, BioArmorItem> LIFELESS_CHESTPLATE = register("lifeless_chestplate",
			properties ->
					new BioArmorItem(ArmorMaterialReg.LIFELESS, ArmorItem.Type.CHESTPLATE, properties),
			properties -> properties.rarity(RarityExtension.BIO_COMMON.getValue()).durability(150));

	public static final DeferredHolder<Item, BioArmorItem> LIFELESS_LEGGINGS = register("lifeless_leggings",
			properties ->
					new BioArmorItem(ArmorMaterialReg.LIFELESS, ArmorItem.Type.LEGGINGS, properties),
			properties -> properties.rarity(RarityExtension.BIO_COMMON.getValue()).durability(150));

	public static final DeferredHolder<Item, BioArmorItem> LIFELESS_BOOTS = register("lifeless_boots",
			properties ->
					new BioArmorItem(ArmorMaterialReg.LIFELESS, ArmorItem.Type.BOOTS, properties),
			properties -> properties.rarity(RarityExtension.BIO_COMMON.getValue()).durability(150));

	private static DeferredItem<BioIconItem> registerIcon(String name)
	{
		Item.Properties props = setId(name, new Item.Properties().stacksTo(1), false);
		return ITEMS.register(name, ()-> new BioIconItem(props));
	}

	static <I extends Item> DeferredItem<I> register(String name, Function<Item.Properties, I> item, Consumer<Item.Properties> additionalProps)
	{
		Item.Properties props = setId(name, props(additionalProps), false);
		return ITEMS.register(name, ()-> item.apply(props));
	}

	//FIXME: this method is missed in 1.21.1 mc version, but present in newest. Remove here
	@Deprecated(since = "1.21.1")
	static Item.Properties setId(String id, Item.Properties props, boolean blockItem)
	{
		//ResourceKey<Item> resourceKey = ResourceKey.create(Registries.ITEM, Database.rl(id));
		return props;//.setId(resourceKey).overrideDescription(resourceKey.location().withPrefix(blockItem ? "block." : "item." ).toLanguageKey().replace(':', '.').replace('/', '.'));
	}

	static Item.Properties props (Consumer<Item.Properties> additionalProps)
	{
		return Util.make(new Item.Properties(), additionalProps);
	}

	static void init (final IEventBus bus)
	{
		ITEMS.register(bus);
	}
}
