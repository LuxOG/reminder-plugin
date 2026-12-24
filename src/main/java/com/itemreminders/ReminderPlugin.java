package com.itemreminders;

import com.google.inject.Provides;
import com.sun.jna.platform.win32.OaIdl;
import javax.inject.Inject;

import lombok.extern.slf4j.Slf4j;
import net.runelite.api.*;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.client.Notifier;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;

import java.util.*;


@Slf4j
@PluginDescriptor(
	name = "ItemReminders"
)
public class ReminderPlugin extends Plugin
{

	private HashMap<Integer, List<String>> pairsMap = new HashMap<>();

	private static final int CONTAINER_GRACE_TICKS = 3;
	private int incompleteTicks;
	private int tickDelay;
	private int lastRegion;

	@Inject
	private Notifier notifier;

	@Inject
	private Client client;

	@Inject
	private ReminderConfig config;

	@Override
	protected void startUp() throws Exception
	{
		loadPairs();
		resetReminder();
	}

	private void resetReminder()
	{
		tickDelay = 0;
		incompleteTicks = 0;
	}

	private void loadPairs()
	{
		pairsMap.clear();

		if (!config.pairsString().trim().equals(""))
		{
			String[] pairsArray = (config.pairsString().split(";"));
			List<String> pairs = new ArrayList<>();
			for (int i = 0; i < pairsArray.length; i++)
			{
				pairs.add(pairsArray[i]);
			}

			for (int i = 0; i < pairs.size(); i++)
			{
				String unbracketedPair = pairs.get(i).substring(1, pairs.get(i).length() - 1);
				String[] pair = unbracketedPair.split(",");
				int key = Integer.parseInt(pair[0]);
				if (pairsMap.containsKey(key))
				{
					List<String> temp = new ArrayList<>();
					temp.add(pair[1]);
					temp.addAll(pairsMap.get(key));
					pairsMap.remove(key);
					pairsMap.put(key, temp);
				}
				else
				{
					List<String> temp = new ArrayList<>();
					temp.add(pair[1]);
					pairsMap.put(key, temp);
				}
			}
		}

	}

	@Subscribe
	public void onGameTick(GameTick tick)
	{
		Player player = client.getLocalPlayer();
		if (player == null || player.getLocalLocation() == null)
		{
			resetReminder();
			return;
		}

		int region = WorldPoint.fromLocalInstance(client, player.getLocalLocation()).getRegionID();
		if (region != lastRegion)
		{
			resetReminder();
			lastRegion = region;
		}

		loadPairs();
		List<String> required = pairsMap.get(region);
		if (required == null)
		{
			return;
		}

		String message = checkItems(required, client.getItemContainer(InventoryID.INVENTORY),
			client.getItemContainer(InventoryID.EQUIPMENT), config.ticksNum());
		if (message != null)
		{
			notifier.notify(message);
		}
	}

	String checkItems(List<String> required, ItemContainer inventory, ItemContainer equipment, int ticksBetween)
	{
		for (String item : required)
		{
			int id = Integer.parseInt(item);
			if ((inventory != null && inventory.contains(id)) || (equipment != null && equipment.contains(id)))
			{
				continue;
			}

			// A container may be unavailable on login. Allow it to load, then give
			// one reminder without claiming the item is definitely missing.
			if (inventory == null || equipment == null)
			{
				tickDelay = 0;
				if (incompleteTicks == CONTAINER_GRACE_TICKS)
				{
					return null;
				}
				incompleteTicks++;
				return incompleteTicks == CONTAINER_GRACE_TICKS
					? "Check your items. Inventory or equipment is unavailable." : null;
			}

			incompleteTicks = 0;
			if (tickDelay > 0)
			{
				tickDelay--;
				return null;
			}
			tickDelay = ticksBetween;
			return "You are missing an item!";
		}

		resetReminder();
		return null;
	}

	@Subscribe
	public void onGameStateChanged(GameStateChanged event)
	{
		if (event.getGameState() == GameState.LOGIN_SCREEN || event.getGameState() == GameState.HOPPING)
		{
			resetReminder();
		}
	}

	@Subscribe
	public void onConfigChanged(ConfigChanged event)
	{
		if ("ItemReminders".equals(event.getGroup()))
		{
			resetReminder();
		}
	}

	@Provides
	ReminderConfig provideConfig(ConfigManager configManager)
	{
		return configManager.getConfig(ReminderConfig.class);
	}
}
