/**
 * @author ArcAnc
 * Created at: 26.11.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.util.inventory.item;

import com.arcanc.biomorphosis.data.recipe.ingredient.IngredientWithSize;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.List;

/**
 * Assigns each deposited item to exactly one unit of an ingredient, even when ingredients overlap.
 */
public final class IngredientAllocation
{
	private final int[] remaining;
	private final boolean[][] matches;
	private final int[][] assigned;

	public IngredientAllocation(List<IngredientWithSize> ingredients, List<ItemStack> stacks)
	{
		this.remaining = ingredients.stream().mapToInt(IngredientWithSize :: amount).toArray();
		this.matches = new boolean[stacks.size()][ingredients.size()];
		this.assigned = new int[stacks.size()][ingredients.size()];

		for (int stack = 0; stack < stacks.size(); stack++)
			for (int ingredient = 0; ingredient < ingredients.size(); ingredient++)
				this.matches[stack][ingredient] = ingredients.get(ingredient).ingredient().test(stacks.get(stack));
	}

	public int assign(int stack, int count)
	{
		int accepted = 0;
		while (accepted < count)
		{
			int added = assignAlongPath(stack, count - accepted);
			if (added == 0)
				break;
			accepted += added;
		}
		return accepted;
	}

	public int remaining(int ingredient)
	{
		return this.remaining[ingredient];
	}

	private int assignAlongPath(int start, int count)
	{
		int[] stackForIngredient = new int[this.remaining.length];
		int[] previousIngredient = new int[this.assigned.length];
		Arrays.fill(stackForIngredient, -1);
		Arrays.fill(previousIngredient, -1);
		ArrayDeque<Integer> queue = new ArrayDeque<>();
		queue.add(start);

		while (!queue.isEmpty())
		{
			int stack = queue.removeFirst();
			for (int ingredient = 0; ingredient < this.remaining.length; ingredient++)
			{
				if (stackForIngredient[ingredient] != -1 || !this.matches[stack][ingredient])
					continue;
				stackForIngredient[ingredient] = stack;
				if (this.remaining[ingredient] > 0)
					return applyPath(start, ingredient, count, stackForIngredient, previousIngredient);

				// Follow existing assignments to find items that can use another ingredient.
				for (int other = 0; other < this.assigned.length; other++)
				{
					if (other == start || previousIngredient[other] != -1 || this.assigned[other][ingredient] == 0)
						continue;
					previousIngredient[other] = ingredient;
					queue.addLast(other);
				}
			}
		}
		return 0;
	}

	private int applyPath(int start, int end, int count, int[] stackForIngredient, int[] previousIngredient)
	{
		int amount = Math.min(count, this.remaining[end]);
		for (int stack = stackForIngredient[end]; stack != start; stack = stackForIngredient[previousIngredient[stack]])
			amount = Math.min(amount, this.assigned[stack][previousIngredient[stack]]);

		this.remaining[end] -= amount;
		int ingredient = end;
		while (true)
		{
			int stack = stackForIngredient[ingredient];
			this.assigned[stack][ingredient] += amount;
			if (stack == start)
				return amount;

			ingredient = previousIngredient[stack];
			this.assigned[stack][ingredient] -= amount;
		}
	}
}
