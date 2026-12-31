/**
 * @author ArcAnc
 * Created at: 28.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.data.lang;

import com.arcanc.biomorphosis.content.registration.DamageTypeReg;
import com.arcanc.biomorphosis.content.registration.EntityReg;
import com.arcanc.biomorphosis.util.Database;
import net.minecraft.data.PackOutput;
import net.neoforged.neoforge.common.data.LanguageProvider;

public final class RuRuProvider extends LanguageProvider
{
	public RuRuProvider(PackOutput output)
	{
		super(output, Database.MOD_ID, "ru_ru");
	}

	@Override
	protected void addTranslations()
	{
		this.addEntityType(EntityReg.COLLAPSE.getEntityHolder(), "Коллапс");
		this.add(Database.GUI.DeathMessages.key(DamageTypeReg.COLLAPSE.location()), "%1$s погибает в Коллапсе %2$s");
		this.addEntityType(EntityReg.FORETELLING.getEntityHolder(), "Предначертание");
		this.add(Database.GUI.DeathMessages.key(DamageTypeReg.FORETELLING.location()), "%1$s погибает от Предначертания %2$s");
		this.addEntityType(EntityReg.STAR_LANCE.getEntityHolder(), "Звёздное копьё");
		this.add(Database.GUI.DeathMessages.key(DamageTypeReg.STAR_LANCE.location()), "%1$s поражён Звёздным копьём %2$s");
		this.addEntityType(EntityReg.MOB_SEER.getEntityHolder(), "Прорицательница");
		this.addItem(EntityReg.MOB_SEER.getEggHolder(), "Яйцо призыва Прорицательницы");
		this.add("biomorphosis.ballistics.limits_title", "Метатель · пороги выстрела");
		this.add("biomorphosis.ballistics.limits_no_items", "Нет предметов");
		this.add("biomorphosis.ballistics.limits_no_fluid", "Нет жидкости");
		this.add("biomorphosis.ballistics.limits_items", "Минимум предметов");
		this.add("biomorphosis.ballistics.limits_fluid", "Мин. объём (мБ)");
		this.add("biomorphosis.ballistics.limits_mass", "Мин. общая масса");
		this.add("biomorphosis.ballistics.limits_hint", "0 отключает порог · Shift для шага ×10");
		this.add("biomorphosis.ballistics.limits_invalid", "Проверьте количество и массу");
		this.add("biomorphosis.ballistics.limits_apply", "Применить");
		this.add("biomorphosis.ballistics.limits_reset", "Сбросить");
		this.add("biomorphosis.ballistics.limits_aim", "Наведите или привяжите приёмник");
		this.add("biomorphosis.ballistics.limits_ready", "Порция готова · %s");
		this.add("biomorphosis.ballistics.limits_capacity", "Порог недостижим · предел порции %s");
		this.add("biomorphosis.ballistics.limits_wait", "Ожидание подходящей порции");
		this.add("biomorphosis.ballistics.limits_stats", "Масса %s   Скорость %s   Энергия %s");
		this.add("biomorphosis.ballistics.limits_saved", "Пороги метателя сохранены.");
		this.add("biomorphosis.ballistics.limits_failed", "Не удалось сохранить. Смотрите на метатель с пустой рукой.");
		this.add("biomorphosis.ballistics.aim_payload", "Груз %s   Масса %s   Энергия удара %s");
		this.add("biomorphosis.ballistics.aim_impossible", "Пробитие этим выстрелом недоступно");
		this.add("biomorphosis.ballistics.aim_enough", "Энергии хватит для стекла · минимум %s");
		this.add("biomorphosis.ballistics.aim_requires", "Для стекла нужно от %s за выстрел");
		this.add("biomorphosis.ballistics.aim_angles", "Поворот %s°   Подъём %s°   Скорость %s бл/тик");
		this.add("biomorphosis.ballistics.aim_controls", "ПКМ / Enter сохранить     Esc отменить");
		this.add("biomorphosis.ballistics.aim_failed", "Подойдите к метателю с манипулятором.");
		this.add("biomorphosis.ballistics.aim_fragile", "Хрупкий блок · путь после %s бл. неизвестен");
		this.add("biomorphosis.ballistics.aim_impact", "Преграда · %s бл.");
		this.add("biomorphosis.ballistics.aim_limit", "Предел прогноза · %s бл.");
		this.add("biomorphosis.ballistics.aim_portal", "Вход в портал · %s бл.");
		this.add("biomorphosis.ballistics.aim_receiver", "Приёмник на пути · %s бл.");
		this.add("biomorphosis.ballistics.aim_unloaded", "Местность не загружена · %s бл.");
		this.add("biomorphosis.ballistics.aim_move", "Мышь / стрелки — наводка   Колесо — мощность   Shift — точность");
		this.add("biomorphosis.ballistics.aim_saved", "Наведение сохранено. Груз поймает любой подходящий приёмник.");
	}
}
