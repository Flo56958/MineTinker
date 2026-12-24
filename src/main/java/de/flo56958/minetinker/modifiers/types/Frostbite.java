package de.flo56958.minetinker.modifiers.types;

import de.flo56958.minetinker.MineTinker;
import de.flo56958.minetinker.api.events.MTEntityDamageByEntityEvent;
import de.flo56958.minetinker.data.ToolType;
import de.flo56958.minetinker.modifiers.Modifier;
import de.flo56958.minetinker.utils.ChatWriter;
import de.flo56958.minetinker.utils.ConfigurationManager;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.util.Arrays;
import java.util.List;

public class Frostbite extends Modifier implements Listener {

	private static Frostbite instance;
	private int duration;
	private double durationMultiplier;
	private int effectAmplifier;
	private boolean preventFreezeDamage;

	private Frostbite() {
		super(MineTinker.getPlugin());
		customModelData = 10_071;
	}

	public static Frostbite instance() {
		synchronized (Frostbite.class) {
			if (instance == null)
				instance = new Frostbite();
		}

		return instance;
	}

	@Override
	public String getKey() {
		return "Frostbite";
	}

	@Override
	public List<ToolType> getAllowedTools() {
		return Arrays.asList(ToolType.AXE, ToolType.BOW, ToolType.CROSSBOW, ToolType.SWORD, ToolType.TRIDENT,
				ToolType.HELMET, ToolType.CHESTPLATE, ToolType.LEGGINGS, ToolType.BOOTS, ToolType.ELYTRA, ToolType.MACE, ToolType.SPEAR);
	}

	@Override
	public void reload() {
		FileConfiguration config = getConfig();
		config.options().copyDefaults(true);

		config.addDefault("Allowed", true);
		config.addDefault("Color", "%AQUA%");
		config.addDefault("MaxLevel", 5);
		config.addDefault("SlotCost", 1);
		config.addDefault("ModifierItemMaterial", "ICE_BALL");
		config.addDefault("Duration", 120); //ticks INTEGER (20 ticks ~ 1 sec)
		config.addDefault("DurationMultiplier", 1.1); //Duration * (Multiplier^Level) DOUBLE
		config.addDefault("EffectAmplifier", 1); //per Level (Level 1 = 0, Level 2 = 1, Level 3 = 2, ...) INTEGER
		config.addDefault("PreventFreezeDamage", true);

		config.addDefault("EnchantCost", 20);
		config.addDefault("Enchantable", true);
		config.addDefault("MinimumToolLevelRequirement", 1);

		config.addDefault("Recipe.Enabled", false);

		ConfigurationManager.saveConfig(config);
		ConfigurationManager.loadConfig("Modifiers" + File.separator, getFileName());

		init();

		this.duration = config.getInt("Duration", 120);
		this.durationMultiplier = config.getDouble("DurationMultiplier", 1.1);
		this.effectAmplifier = config.getInt("EffectAmplifier", 1);
		this.preventFreezeDamage = config.getBoolean("PreventFreezeDamage", true);

		this.description = this.description.replace("%duration", String.valueOf(this.duration))
				.replace("%multiplier", String.valueOf(this.durationMultiplier));
	}

	//Also fires for armor pieces, the entity is then the attacker
	@EventHandler(ignoreCancelled = true)
	public void effect(MTEntityDamageByEntityEvent event) {
		if (!(event.getEntity() instanceof LivingEntity entity)) return;

		Player player = event.getPlayer();
		ItemStack tool = event.getTool();

		if (!player.hasPermission(getUsePermission())) return;
		if (!modManager.hasMod(tool, this)) return;
		if (modManager.hasMod(tool, Shrouded.instance())) return; //Should not trigger twice

		entity.addPotionEffect(getPotionEffect(event, entity, player, tool));
	}

	@EventHandler(ignoreCancelled = true)
	public void onDamage(final EntityDamageEvent event) {
		if (!this.preventFreezeDamage) return;
		if (event.getCause() != EntityDamageEvent.DamageCause.FREEZE) return;
		if (!(event.getEntity() instanceof Player player)) return;
		if (!player.hasPermission(getUsePermission())) return;

		for (final ItemStack stack : player.getInventory().getArmorContents()) {
			if (stack == null || !modManager.hasMod(stack, this)) continue;

			event.setCancelled(true);
			ChatWriter.logModifier(player, event, this, stack, "FreezeDamagePrevented");
			return;
		}
	}

	public PotionEffect getPotionEffect(@Nullable Event event, @NotNull Entity entity, @NotNull Player player, @NotNull ItemStack tool) {
		int level = modManager.getModLevel(tool, this);
		int duration = (int) (this.duration * Math.pow(this.durationMultiplier, (level - 1)));
		int amplifier = this.effectAmplifier * (level - 1);
		ChatWriter.logModifier(player, event, this, tool,
				"Duration(" + duration + ")",
				"Amplifier(" + amplifier + ")",
				"Entity(" + entity.getType() + ")");
		return new PotionEffect(Registry.EFFECT.get(NamespacedKey.minecraft("freezing")), duration, amplifier, false, false);
	}
}
