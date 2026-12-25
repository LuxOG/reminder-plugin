package com.itemreminders;

import java.lang.reflect.Proxy;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import net.runelite.api.ItemContainer;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

public class ReminderCheckTest
{
	private static final List<String> REQUIRED = Collections.singletonList("100");
	private static final String MISSING = "You are missing an item!";
	private static final String UNAVAILABLE = "Check your items. Inventory or equipment is unavailable.";
	private final ReminderPlugin plugin = new ReminderPlugin();
	private final ItemContainer empty = container();
	private final ItemContainer present = container(100);

	private static ItemContainer container(Integer... items)
	{
		List<Integer> ids = Arrays.asList(items);
		return (ItemContainer) Proxy.newProxyInstance(ItemContainer.class.getClassLoader(),
			new Class<?>[]{ItemContainer.class}, (proxy, method, args) ->
			{
				if (!"contains".equals(method.getName()))
				{
					throw new AssertionError(method);
				}
				return ids.contains(args[0]);
			});
	}

	@Test
	public void checksTheAvailableContainer()
	{
		for (int i = 0; i < 10; i++)
		{
			assertNull(plugin.checkItems(REQUIRED, present, null, 4));
			assertNull(plugin.checkItems(REQUIRED, null, present, 4));
		}
	}

	@Test
	public void waitsForLoginAndOnlyWarnsOnceIfDataStaysUnavailable()
	{
		assertNull(plugin.checkItems(REQUIRED, null, null, 4));
		assertNull(plugin.checkItems(REQUIRED, null, empty, 4));
		assertEquals(UNAVAILABLE, plugin.checkItems(REQUIRED, null, empty, 4));
		for (int i = 0; i < 10; i++)
		{
			assertNull(plugin.checkItems(REQUIRED, null, empty, 4));
		}
		assertEquals(MISSING, plugin.checkItems(REQUIRED, empty, empty, 4));
	}

	@Test
	public void checksEveryRequiredItemWhenEquipmentIsUnavailable()
	{
		List<String> required = Arrays.asList("100", "200");
		assertNull(plugin.checkItems(required, present, null, 4));
		assertNull(plugin.checkItems(required, present, null, 4));
		assertEquals(UNAVAILABLE, plugin.checkItems(required, present, null, 4));
		assertNull(plugin.checkItems(required, present, container(200), 4));
	}

	@Test
	public void noWarningIfItemsLoadDuringGracePeriod()
	{
		assertNull(plugin.checkItems(REQUIRED, empty, null, 4));
		assertNull(plugin.checkItems(REQUIRED, empty, null, 4));
		assertNull(plugin.checkItems(REQUIRED, empty, present, 4));
		assertNull(plugin.checkItems(REQUIRED, empty, null, 4));
	}

	@Test
	public void preservesTicksBetweenConfirmedReminders()
	{
		assertEquals(MISSING, plugin.checkItems(REQUIRED, empty, empty, 2));
		assertNull(plugin.checkItems(REQUIRED, empty, empty, 2));
		assertNull(plugin.checkItems(REQUIRED, empty, empty, 2));
		assertEquals(MISSING, plugin.checkItems(REQUIRED, empty, empty, 2));
		assertNull(plugin.checkItems(REQUIRED, present, empty, 2));
		assertEquals(MISSING, plugin.checkItems(REQUIRED, empty, empty, 2));
	}
}
