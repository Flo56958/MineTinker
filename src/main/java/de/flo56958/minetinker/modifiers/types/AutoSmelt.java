package de.flo56958.minetinker.modifiers.types;

import com.google.common.base.Splitter;
import de.flo56958.minetinker.MineTinker;
import de.flo56958.minetinker.api.events.MTBlockBreakEvent;
import de.flo56958.minetinker.data.ToolType;
import de.flo56958.minetinker.modifiers.PlayerConfigurableModifier;
import de.flo56958.minetinker.utils.ChatWriter;
import de.flo56958.minetinker.utils.ConfigurationManager;
import de.flo56958.minetinker.utils.LanguageManager;
import de.flo56958.minetinker.utils.data.DataHandler;
import de.flo56958.minetinker.utils.playerconfig.PlayerConfigurationManager;
import de.flo56958.minetinker.utils.playerconfig.PlayerConfigurationOption;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Pattern;

public class AutoSmelt extends PlayerConfigurableModifier implements Listener {

	private static AutoSmelt instance;
	private final EnumMap<Material, @NotNull Triplet> conversions = new EnumMap<>(Material.class);

	private int percentagePerLevel;
	private boolean worksUnderWater;
	private boolean toggleable;

	private AutoSmelt() {
		super(MineTinker.getPlugin());
		customModelData = 10_004;
	}

	public static AutoSmelt instance() {
		synchronized (AutoSmelt.class) {
			if (instance == null)
				instance = new AutoSmelt();
		}

		return instance;
	}

	@Override
	public String getKey() {
		return "Auto-Smelt";
	}

	@Override
	public List<ToolType> getAllowedTools() {
		return Arrays.asList(ToolType.AXE, ToolType.PICKAXE, ToolType.SHOVEL, ToolType.SHEARS);
	}

	@Override
	public void reload() {
		FileConfiguration config = getConfig();
		config.options().copyDefaults(true);

		config.addDefault("Allowed", true);
		config.addDefault("Color", "%YELLOW%");
		config.addDefault("MaxLevel", 1);
		config.addDefault("SlotCost", 1);
		config.addDefault("ModifierItemMaterial", Material.FURNACE.name());
		config.addDefault("PercentagePerLevel", 100);
		config.addDefault("WorksUnderWater", true);
		config.addDefault("Toggleable", false);

		config.addDefault("EnchantCost", 10);
		config.addDefault("Enchantable", false);
		config.addDefault("MinimumToolLevelRequirement", 1);

		config.addDefault("Recipe.Enabled", true);
		config.addDefault("Recipe.Top", "FFF");
		config.addDefault("Recipe.Middle", "FBF");
		config.addDefault("Recipe.Bottom", "FFF");

		Map<String, String> recipeMaterials = new HashMap<>();
		recipeMaterials.put("F", Material.FURNACE.name());
		recipeMaterials.put("B", Material.BLAZE_ROD.name());

		config.addDefault("Recipe.Materials", recipeMaterials);

		conversions.clear();
		Tag.LOGS_THAT_BURN.getValues().forEach(m -> conversions.put(m, new Triplet(Material.CHARCOAL, 1)));
		Tag.LEAVES.getValues().forEach(m -> conversions.put(m, new Triplet(Material.STICK, 1)));

		conversions.put(Material.STONE, new Triplet(Material.STONE, 1));
		conversions.put(Material.COBBLESTONE, new Triplet(Material.STONE, 1));
		conversions.put(Material.SAND, new Triplet(Material.GLASS, 1));
		conversions.put(Material.SANDSTONE, new Triplet(Material.SMOOTH_SANDSTONE, 1));
		conversions.put(Material.RED_SANDSTONE, new Triplet(Material.SMOOTH_RED_SANDSTONE, 1));
		conversions.put(Material.SNOW, new Triplet(Material.AIR, 0));
		conversions.put(Material.SNOW_BLOCK, new Triplet(Material.AIR, 0));
		conversions.put(Material.SNOW_BRICKS, new Triplet(Material.AIR, 0));
		conversions.put(Material.SNOW_BRICK_SLAB, new Triplet(Material.AIR, 0));
		conversions.put(Material.SNOW_BRICK_STAIRS, new Triplet(Material.AIR, 0));
		conversions.put(Material.SNOW_BRICK_WALL, new Triplet(Material.AIR, 0));
		conversions.put(Material.RED_SAND, new Triplet(Material.RED_STAINED_GLASS, 1));
		conversions.put(Material.WHITE_TERRACOTTA, new Triplet(Material.WHITE_GLAZED_TERRACOTTA, 1));
		conversions.put(Material.ORANGE_TERRACOTTA, new Triplet(Material.ORANGE_GLAZED_TERRACOTTA, 1));
		conversions.put(Material.MAGENTA_TERRACOTTA, new Triplet(Material.MAGENTA_GLAZED_TERRACOTTA, 1));
		conversions.put(Material.LIGHT_BLUE_TERRACOTTA, new Triplet(Material.LIGHT_BLUE_GLAZED_TERRACOTTA, 1));
		conversions.put(Material.YELLOW_TERRACOTTA, new Triplet(Material.YELLOW_GLAZED_TERRACOTTA, 1));
		conversions.put(Material.LIME_TERRACOTTA, new Triplet(Material.LIME_GLAZED_TERRACOTTA, 1));
		conversions.put(Material.PINK_TERRACOTTA, new Triplet(Material.PINK_GLAZED_TERRACOTTA, 1));
		conversions.put(Material.GRAY_TERRACOTTA, new Triplet(Material.GRAY_GLAZED_TERRACOTTA, 1));
		conversions.put(Material.LIGHT_GRAY_TERRACOTTA, new Triplet(Material.LIGHT_GRAY_GLAZED_TERRACOTTA, 1));
		conversions.put(Material.CYAN_TERRACOTTA, new Triplet(Material.CYAN_GLAZED_TERRACOTTA, 1));
		conversions.put(Material.PURPLE_TERRACOTTA, new Triplet(Material.PURPLE_GLAZED_TERRACOTTA, 1));
		conversions.put(Material.BLUE_TERRACOTTA, new Triplet(Material.BLUE_GLAZED_TERRACOTTA, 1));
		conversions.put(Material.BROWN_TERRACOTTA, new Triplet(Material.BROWN_GLAZED_TERRACOTTA, 1));
		conversions.put(Material.GREEN_TERRACOTTA, new Triplet(Material.GREEN_GLAZED_TERRACOTTA, 1));
		conversions.put(Material.RED_TERRACOTTA, new Triplet(Material.RED_GLAZED_TERRACOTTA, 1));
		conversions.put(Material.BLACK_TERRACOTTA, new Triplet(Material.BLACK_GLAZED_TERRACOTTA, 1));

		conversions.put(Material.IRON_ORE, new Triplet(Material.IRON_INGOT, 1, true));
		conversions.put(Material.GOLD_ORE, new Triplet(Material.GOLD_INGOT, 1, true));
		conversions.put(Material.NETHERRACK, new Triplet(Material.NETHER_BRICK, 1, true));
		conversions.put(Material.KELP_PLANT, new Triplet(Material.DRIED_KELP, 1));
		conversions.put(Material.WET_SPONGE, new Triplet(Material.SPONGE, 1));
		conversions.put(Material.COAL_ORE, new Triplet(Material.AIR, 0));
		conversions.put(Material.COAL_BLOCK, new Triplet(Material.AIR, 0));
		conversions.put(Material.CLAY, new Triplet(Material.BRICK, 4, true));

		// 1.16 Additions
		conversions.put(Material.ANCIENT_DEBRIS, new Triplet(Material.NETHERITE_SCRAP, 1, true));
		conversions.put(Material.NETHER_GOLD_ORE, new Triplet(Material.GOLD_INGOT, 1, true));

		//1.17 Additions
		conversions.put(Material.DEEPSLATE, new Triplet(Material.DEEPSLATE, 1));

		conversions.put(Material.DEEPSLATE_COAL_ORE, new Triplet(Material.AIR, 0));
		conversions.put(Material.DEEPSLATE_COPPER_ORE, new Triplet(Material.COPPER_INGOT, 1, true));
		conversions.put(Material.DEEPSLATE_GOLD_ORE, new Triplet(Material.GOLD_INGOT, 1, true));
		conversions.put(Material.DEEPSLATE_IRON_ORE, new Triplet(Material.IRON_INGOT, 1, true));

		conversions.put(Material.RAW_COPPER_BLOCK, new Triplet(Material.COPPER_INGOT, 9));
		conversions.put(Material.RAW_GOLD_BLOCK, new Triplet(Material.GOLD_INGOT, 9));
		conversions.put(Material.RAW_IRON_BLOCK, new Triplet(Material.IRON_INGOT, 9));
		conversions.put(Material.COPPER_ORE, new Triplet(Material.COPPER_INGOT, 1, true));

		// No muddy roots
		conversions.put(Material.MANGROVE_ROOTS, new Triplet(Material.CHARCOAL, 1));
		conversions.put(Material.MUD, new Triplet(Material.CLAY, 1));

		conversions.put(Material.BAMBOO_BLOCK, new Triplet(Material.CHARCOAL, 1));
		conversions.put(Material.SUSPICIOUS_SAND, new Triplet(Material.GLASS, 1));

		conversions.put(Material.TUFF, new Triplet(Material.TUFF_BRICKS, 1));

		for (Material m : Material.values()) {
			if (m.isBurnable() && m.isBlock()) {
				conversions.putIfAbsent(m, new Triplet(Material.AIR, 1));
			}
		}

		//Saving Conversions as String
		Map<String, String> conversionsSTR = new HashMap<>();
		conversions.forEach((k, v) -> conversionsSTR.put(k.toString(), v.toString()));
		config.addDefault("Conversions", conversionsSTR);
		conversions.clear();

		ConfigurationManager.saveConfig(config);
		ConfigurationManager.loadConfig("Modifiers" + File.separator, getFileName());

		init();

		this.percentagePerLevel = config.getInt("PercentagePerLevel", 100);
		this.worksUnderWater = config.getBoolean("WorksUnderWater", true);
		this.toggleable = config.getBoolean("Toggleable", false);

		this.description = this.description.replace("%chance", String.valueOf(this.percentagePerLevel));

		ConfigurationSection conversionConfig = config.getConfigurationSection("Conversions");
		if (conversionConfig == null) return;

		Map<String, Object> conversionValues = conversionConfig.getValues(false);
		conversionValues.forEach((k, v) -> {
			Material material = Material.getMaterial(k);
			boolean error = false;
			if (material != null && v instanceof String s) {
				Triplet t = Triplet.fromString(s);
				if (t != null) {
					conversions.put(material, t);
				} else error = true;
			} else error = true;
			if (error) ChatWriter.logError(this.getKey() + ".yml: Error in conversion value for " + k);
		});
	}

	/**
	 * The Effect for the BlockBreak-Listener
	 *
	 * @param event the Event
	 */
	@EventHandler(ignoreCancelled = true)
	public void effect(@NotNull MTBlockBreakEvent event) {
		final Player player = event.getPlayer();
		final ItemStack tool = event.getTool();
		final Block block = event.getBlock();
		final BlockBreakEvent breakEvent = event.getEvent();
		if (!player.hasPermission(getUsePermission())) return;
		if (!modManager.hasMod(tool, this)) return;
		if (!worksUnderWater && (player.isSwimming() || player.getWorld().getBlockAt(player.getLocation()).getType() == Material.WATER))
			return;
		if (toggleable && player.isSneaking()) return;

		if (!(ThreadLocalRandom.current().nextInt(100) <= this.percentagePerLevel * modManager.getModLevel(tool, this)
				&& block.getLocation().getWorld() != null)) return;

		Triplet conv = conversions.get(block.getType());
		if (conv == null) return;

		int amount = conv.amount;
		Material loot = conv.material;
		if (loot == null) return;

		if (conv.luckable) {
			int level = modManager.getModLevel(tool, Luck.instance());

			if (level > 0) {
				int extra = ThreadLocalRandom.current().nextInt(level + 1) * amount; // Times amount is for clay as it drops 4 per block
				amount += extra;

				int luckstat = DataHandler.getTagOrDefault(tool, getKey() + "_stat_luck", PersistentDataType.INTEGER, 0);
				DataHandler.setTag(tool, getKey() + "_stat_luck", luckstat + extra, PersistentDataType.INTEGER);
			}
		}

		if (!(loot == Material.AIR || amount <= 0)) {
			ItemStack items = new ItemStack(loot, amount);

			if (modManager.hasMod(tool, Directing.instance())) {
				if (!player.getInventory().addItem(items).isEmpty()) { //adds items to (full) inventory
					player.getWorld().dropItem(player.getLocation(), items);
				} // no else as it gets added in if-clause
			} else {
				block.getLocation().getWorld().dropItemNaturally(block.getLocation(), items);
			}
		}

		breakEvent.setDropItems(false);

		if (PlayerConfigurationManager.getInstance().getBoolean(player, PARTICLES))
			block.getLocation().getWorld().spawnParticle(Particle.FLAME, block.getLocation(), 5);

		if (PlayerConfigurationManager.getInstance().getBoolean(player, SOUND))
			block.getLocation().getWorld().playSound(block.getLocation(), Sound.ENTITY_GENERIC_BURN, 0.2F, 0.5F);

		//Track stats
		final int stat = DataHandler.getTagOrDefault(tool, getKey() + "_stat_used", PersistentDataType.INTEGER, 0);
		DataHandler.setTag(tool, getKey() + "_stat_used", stat + 1, PersistentDataType.INTEGER);

		ChatWriter.logModifier(player, event, this, tool, "Block(" + breakEvent.getBlock().getType() + ")");
	}

	@Override
	public List<String> getStatistics(ItemStack item) {
		final List<String> lore = new ArrayList<>();
		final int stat = DataHandler.getTagOrDefault(item, getKey() + "_stat_used", PersistentDataType.INTEGER, 0);
		final int luckstat = DataHandler.getTagOrDefault(item, getKey() + "_stat_luck", PersistentDataType.INTEGER, 0);
		lore.add(ChatColor.WHITE + LanguageManager.getString("Modifier.Auto-Smelt.Statistic_Used")
				.replaceAll("%amount", String.valueOf(stat)));
		if (Luck.instance().isAllowed()) {
			lore.add(ChatColor.WHITE + LanguageManager.getString("Modifier.Auto-Smelt.Statistic_Luck")
					.replaceAll("%amount", String.valueOf(luckstat))
					.replaceAll("%modifier", Luck.instance().getColor() + Luck.instance().getName() + ChatColor.WHITE));
		}
		return lore;
	}

	private static class Triplet {
		private static final String regex = ":";

		final int amount;
		final Material material;
		final boolean luckable;

		@Contract(pure = true)
		private Triplet(Material m, int amount) {
			this.amount = amount;
			this.material = m;
			this.luckable = false;
		}

		@Contract(pure = true)
		private Triplet(Material m, int amount, boolean luckable) {
			this.amount = amount;
			this.material = m;
			this.luckable = luckable;
		}

		@Nullable
		static Triplet fromString(@NotNull String input) {
			final List<String> tok = Splitter.on(Pattern.compile(regex)).splitToList(input);
			try {
				if (tok.size() == 2)
					return new Triplet(Material.valueOf(tok.get(0)), Integer.parseInt(tok.get(1)));
				else if (tok.size() == 3)
					return new Triplet(Material.valueOf(tok.get(0)), Integer.parseInt(tok.get(1)), Boolean.parseBoolean(tok.get(2)));
				else
					return null;
			} catch (IllegalArgumentException e) {
				e.printStackTrace();
				return null;
			}
		}

		@NotNull
		@Override
		public String toString() {
			return material.toString() + regex + amount + regex + luckable;
		}
	}

	private final PlayerConfigurationOption PARTICLES =
			new PlayerConfigurationOption(this,"particles", PlayerConfigurationOption.Type.BOOLEAN,
					LanguageManager.getString("Modifier.Propelling.PCO_particle"), true);

	private final PlayerConfigurationOption SOUND =
			new PlayerConfigurationOption(this,"sound", PlayerConfigurationOption.Type.BOOLEAN,
					LanguageManager.getString("Modifier.Propelling.PCO_sound"), true);

	@Override
	public List<PlayerConfigurationOption> getPCIOptions() {
		final ArrayList<PlayerConfigurationOption> playerConfigurationOptions = new ArrayList<>(List.of(PARTICLES, SOUND));
		playerConfigurationOptions.sort(Comparator.comparing(PlayerConfigurationOption::displayName));
		return playerConfigurationOptions;
	}
}
