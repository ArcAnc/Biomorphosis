/**
 * @author ArcAnc
 * Created at: 29.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.transport;

import com.arcanc.biomorphosis.util.Database;
import net.minecraft.gametest.framework.GameTestHelper;

import java.util.Arrays;
import java.util.function.IntConsumer;

/** One reproducible workload per server tick in a dedicated GameTest batch. */
public final class TransportLoad
{
	public static final int SEED = 41021;

	private TransportLoad()
	{
	}

	public static void run(GameTestHelper test, String name, int count, IntConsumer workload)
	{
		for (int index = 0; index < count; index++)
		{
			int sample = index;
			test.runAfterDelay(index + 1, () -> workload.accept(sample));
		}
		test.runAfterDelay(count + 1, () ->
		{
			long[] ticks = Arrays.stream(test.getLevel().getServer().getTickTimesNanos()).filter(value -> value > 0).sorted().toArray();
			test.assertTrue(ticks.length == 100, "Missing server tick history");
			Runtime runtime = Runtime.getRuntime();
			Database.LOGGER.info("TransportLoad {} seed={} steps={} last100 meanMs={} p95Ms={} p99Ms={} heapBytes={}",
					name, SEED, count, Arrays.stream(ticks).average().orElseThrow() / 1e6, ticks[94] / 1e6, ticks[98] / 1e6,
					runtime.totalMemory() - runtime.freeMemory());
			test.succeed();
		});
	}
}
