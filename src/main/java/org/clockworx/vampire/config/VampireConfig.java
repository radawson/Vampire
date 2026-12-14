package org.clockworx.vampire.config;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.logging.Level;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Registry;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.EntityType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.clockworx.vampire.VampirePlugin;
import org.clockworx.vampire.util.VampireMessages;

public class VampireConfig {
    /**
     * Block names Minecraft has renamed. Existing configs keep the old key until load
     * rewrites it. CHAIN became IRON_CHAIN in 1.21.9 (copper chains).
     */
    private static final Map<String, String> LEGACY_BLOCK_MATERIALS = Map.of(
            "CHAIN", "IRON_CHAIN",
            "GRASS", "SHORT_GRASS",
            "GRASS_PATH", "DIRT_PATH"
    );

    /**
     * Potion effect names from before the 1.20.5 registry rename.
     * Keys are the old Bukkit enum names; values are the current namespaced ids.
     */
    private static final Map<String, String> LEGACY_POTION_EFFECTS = Map.of(
            "INCREASE_DAMAGE", "strength",
            "DAMAGE_BOOST", "strength",
            "CONFUSION", "nausea",
            "DAMAGE_RESISTANCE", "resistance",
            "SLOW", "slowness",
            "FAST_DIGGING", "haste",
            "SLOW_DIGGING", "mining_fatigue",
            "HARM", "instant_damage",
            "HEAL", "instant_health",
            "JUMP", "jump_boost"
    );

    private final VampirePlugin plugin;
    private FileConfiguration config;
    private File configFile;
    
    // Database settings
    private String databaseType;
    private Map<String, Object> databaseConfig;
    private String databaseUrl;
    private String databaseUser;
    private String databasePassword;
    private String databaseTablePrefix;
    
    // General settings
    private boolean debug;
    private String language;
    private boolean saveOnQuit;
    private boolean autoSave;
    private int autoSaveInterval;
    
    // Vampire settings
    private double maxBlood;
    private double bloodRegenRate;
    private boolean nightVision;
    private boolean sunDamage;
    private double sunDamageAmount;
    private boolean canInfect;
    private double infectionChance;
    private int infectionDuration;
    private boolean canOfferBlood;
    private double maxBloodOffer;
    private double bloodlustThreshold;
    private double bloodlustBloodDecrease;
    private int taskDelay;
    private double infectionRate;
    private double sunlightDamage;
    private double bloodDecreaseRate;
    private double lowBloodThreshold;
    
    // *** New Config Fields ***
    /** Bonus to max blood per vampire level. */
    private double maxBloodBonusPerLevel;
    /** Cooldown in seconds after taking damage before blood regeneration resumes. */
    private int regenDamageCooldownSeconds;
    /** Food level below which blood regeneration is penalized. */
    private int regenHungerThreshold;
    /** Multiplier applied to blood regeneration when below hunger threshold. */
    private double regenHungerMultiplier;
    /** Food level above which blood regeneration is boosted. */
    private int regenSatiatedThreshold;
    /** Multiplier applied to blood regeneration when above satiated threshold. */
    private double regenSatiatedMultiplier;
    /** Multiplier applied to blood regeneration when sleeping. */
    private double regenRestingMultiplier;
    /** Cost in blood points to attempt infecting another entity. */
    private double infectBloodCost;
    /** Amount of infection applied per infecting attack. */
    private double infectInfectionAmount;
    /** Whether blood regeneration is disabled in direct sunlight. */
    private boolean regenDisableInSunlight;
    // *** End New Config Fields ***
    
    // *** New Gift Offer Config Fields ***
    /** Whether the Offer Gift mechanic is enabled. */
    private boolean giftEnabled;
    /** Maximum distance in blocks between players for offering/accepting the gift. */
    private double giftMaxDistance;
    /** Cost in blood for the offering vampire. */
    private double giftBloodCost;
    /** Time in seconds the gift offer remains valid. */
    private int giftOfferToleranceSeconds;
    // *** End New Gift Offer Config Fields ***
    
    // *** New Blood Source Config Fields ***
    /** Map storing blood gain per hit for specific EntityTypes. */
    private Map<EntityType, Double> bloodGainPerHit;
    /** Damage dealt to player when vampire gains blood from them. */
    private double playerHealthCostOnHit;
    // *** End New Blood Source Config Fields ***
    
    // *** New Item Config Fields ***
    private double bloodVialInfectionAmount;
    private double holyWaterVampireDamage;
    private double holyWaterUndeadDamage;
    private double holyWaterInfectionCureAmount;
    // *** End New Item Config Fields ***
    
    // Altar settings
    private boolean altarsEnabled;
    private int altarSearchRadius;
    private double altarMinRatio;
    private Map<String, Object> darkAltarConfig;
    private Map<String, Object> lightAltarConfig;
    
    // --- Sunlight Interaction Settings ---
    /** Opacity contribution of various blocks to block sunlight. */
    private Map<Material, Double> blockOpacity;
    /** Base opacity value provided by different armor materials (e.g., LEATHER, IRON). */
    private Map<String, Double> armorBaseMaterialOpacities;
    /** Multiplier based on armor type/slot (e.g., HELMET, CHESTPLATE). */
    private Map<String, Double> armorTypeWeights;
    /** Base damage per second from sunlight at full irradiation (1.0). */
    private double sunlightBaseDamage;
    /** Irradiation threshold (0.0-1.0) to apply Weakness effect. */
    private double sunlightWeaknessThreshold;
    /** Irradiation threshold (0.0-1.0) to apply Slowness effect. */
    private double sunlightSlownessThreshold;
    /** Irradiation threshold (0.0-1.0) to apply Blindness effect. */
    private double sunlightBlindnessThreshold;
    // --- End Sunlight Interaction Settings ---
    
    // Night vision settings
    private boolean nightVisionEnabled;
    private int nightVisionLevel;
    
    // Bloodlust settings
    private int bloodlustDuration;
    private double bloodlustDamageBoost;
    private double bloodlustSpeedBoost;
    private int bloodlustCooldown;
    
    public VampireConfig(VampirePlugin plugin) {
        this.plugin = plugin;
        this.config = null;
        this.databaseType = "sqlite";
        this.databaseConfig = new HashMap<>();
        this.darkAltarConfig = new HashMap<>();
        this.lightAltarConfig = new HashMap<>();
        this.blockOpacity = new HashMap<>();
        this.armorBaseMaterialOpacities = new HashMap<>();
        this.armorTypeWeights = new HashMap<>();
        this.bloodGainPerHit = new HashMap<>();
        loadConfig();
    }
    
    public void loadConfig() {
        // Ensure data folder exists
        if (!plugin.getDataFolder().exists()) {
            plugin.getDataFolder().mkdirs();
        }
        
        configFile = new File(plugin.getDataFolder(), "config.yml");
        if (!configFile.exists()) {
            try {
                // Use Bukkit's saveResource to copy from JAR
                plugin.saveResource("config.yml", false);
                
                // Verify the file was actually created
                if (configFile.exists()) {
                    plugin.getLogger().info("Created default config.yml from JAR resource.");
                } else {
                    // File was not created - this could indicate a file system issue
                    plugin.getLogger().log(Level.SEVERE, "*********************************************************************");
                    plugin.getLogger().log(Level.SEVERE, "Failed to create config.yml: File was not created after resource extraction.");
                    plugin.getLogger().log(Level.SEVERE, "Target location: " + configFile.getAbsolutePath());
                    plugin.getLogger().log(Level.SEVERE, "Please check file permissions and available disk space.");
                    plugin.getLogger().log(Level.SEVERE, "The plugin cannot load without a valid config.yml file.");
                    plugin.getLogger().log(Level.SEVERE, "*********************************************************************");
                    throw new IllegalStateException("config.yml was not created after resource extraction");
                }
            } catch (Exception e) {
                // Resource not found in JAR or other error
                plugin.getLogger().log(Level.SEVERE, "*********************************************************************");
                plugin.getLogger().log(Level.SEVERE, "Failed to create config.yml: Resource not found in plugin JAR or extraction failed.");
                plugin.getLogger().log(Level.SEVERE, "Expected location: plugins/Vampire/config.yml");
                plugin.getLogger().log(Level.SEVERE, "Please ensure the plugin JAR contains config.yml in src/main/resources/");
                plugin.getLogger().log(Level.SEVERE, "The plugin cannot load without a valid config.yml file.");
                plugin.getLogger().log(Level.SEVERE, "*********************************************************************");
                throw new IllegalStateException("config.yml resource missing from JAR", e);
            }
        }
        
        config = YamlConfiguration.loadConfiguration(configFile);

        // Rewrite renamed block keys before the version merge so a user's CHAIN
        // opacity is kept as IRON_CHAIN instead of being treated as an unknown material.
        migrateLegacyBlockOpacityKeys();
        
        // Normalize version field - detect and fix placeholder versions
        String loadedConfigVersion = config.getString("version", "0.0.0");
        String pluginVersion = plugin.getPluginMeta().getVersion();
        
        // Normalize plugin version if it contains placeholders
        pluginVersion = normalizeVersion(pluginVersion);
        
        // Normalize config version if it contains placeholders
        if (isPlaceholderVersion(loadedConfigVersion)) {
            plugin.getLogger().warning("Detected placeholder version in config.yml: " + loadedConfigVersion);
            plugin.getLogger().info("Normalizing config version to plugin version: " + pluginVersion);
            loadedConfigVersion = pluginVersion;
            // Update the config in memory
            config.set("version", pluginVersion);
            // Save the fix immediately
            try {
                config.save(configFile);
                plugin.getLogger().info("Fixed placeholder version in config.yml");
            } catch (Exception e) {
                plugin.getLogger().log(Level.WARNING, "Failed to save normalized version to config.yml", e);
            }
        }
        
        if (!pluginVersion.equals(loadedConfigVersion)) {
            plugin.getLogger().info("Config version mismatch detected. Updating config from " + loadedConfigVersion + " to " + pluginVersion + "...");
            
            // Load default config from JAR
            FileConfiguration defaultConfig = ConfigUpdater.loadDefaultConfigFromJar(plugin, "config.yml");
            
            if (defaultConfig != null) {
                // Create updater and update config
                ConfigUpdater updater = new ConfigUpdater(plugin);
                boolean updateSuccess = updater.updateConfig(configFile, defaultConfig, pluginVersion);
                
                if (updateSuccess) {
                    // Reload the updated config
                    config = YamlConfiguration.loadConfiguration(configFile);
                    plugin.getLogger().info("Config updated and reloaded successfully.");
                } else {
                    plugin.getLogger().warning("Config update failed. Continuing with existing config (may cause errors).");
                }
            } else {
                plugin.getLogger().warning("Could not load default config from JAR. Continuing with existing config (may cause errors).");
            }
        }
        
        // Load database settings
        loadDatabaseSettings();
        
        // Load general settings
        loadGeneralSettings();
        
        // Load vampire settings
        loadVampireSettings();
        
        // Load Gift Offer settings
        loadGiftSettings();
        
        // Load Blood Source settings (New)
        loadBloodSourceSettings();
        
        // Load Item settings (New)
        loadItemSettings();
        
        // Load night vision settings
        loadNightVisionSettings();
        
        // Load bloodlust settings
        loadBloodlustSettings();
        
        // Load altar settings
        loadAltarSettings();
        
        // Load sunlight settings (block opacity and armor)
        loadSunlightSettings();
        
        plugin.getLogger().info("Configuration loaded successfully");
    }
    
    private void loadDefaults() {
        config.addDefault("vampire.effects.vampire.type", "STRENGTH");
        config.addDefault("vampire.effects.vampire.duration", 100000);
        config.addDefault("vampire.effects.vampire.amplifier", 1);
        
        config.addDefault("vampire.effects.bloodlust.type", "SPEED");
        config.addDefault("vampire.effects.bloodlust.duration", 100000);
        config.addDefault("vampire.effects.bloodlust.amplifier", 2);
        
        config.addDefault("vampire.effects.nightvision.type", "NIGHT_VISION");
        config.addDefault("vampire.effects.nightvision.duration", 100000);
        config.addDefault("vampire.effects.nightvision.amplifier", 0);
        
        config.addDefault("vampire.effects.infected.type", "NAUSEA");
        config.addDefault("vampire.effects.infected.duration", 100000);
        config.addDefault("vampire.effects.infected.amplifier", 0);
        
        config.addDefault("vampire.effects.human.type", "RESISTANCE");
        config.addDefault("vampire.effects.human.duration", 100000);
        config.addDefault("vampire.effects.human.amplifier", 0);
        
        config.addDefault("vampire.combat.damageFactor.withBloodlust", 2.0);
        config.addDefault("vampire.combat.damageFactor.withoutBloodlust", 1.5);
        config.addDefault("vampire.combat.infectRisk.withIntent", 0.3);
        config.addDefault("vampire.combat.infectRisk.withoutIntent", 0.1);
        
        config.addDefault("vampire.shriek.cooldown", 30000);
        config.addDefault("vampire.shriek.sound", "ENTITY_ENDER_DRAGON_GROWL");
        
        config.addDefault("vampire.trade.offerTolerance", 30000);
        config.addDefault("vampire.trade.maxDistance", 5.0);
        
        config.addDefault("vampire.truce.breakTime", 300000);
        
        config.addDefault("debug", false);
        
        config.options().copyDefaults(true);
        plugin.saveConfig();
    }
    
    private void loadDatabaseSettings() {
        ConfigurationSection dbSection = config.getConfigurationSection("database");
        if (dbSection == null) {
            plugin.getLogger().warning("Database section not found in config.yml, using defaults");
            databaseType = "sqlite";
            databaseUrl = "jdbc:sqlite:plugins/Vampire/database.db";
            databaseUser = "";
            databasePassword = "";
            databaseTablePrefix = "sqlite".equalsIgnoreCase(databaseType) ? "" : "vampire_";
            return;
        }
        
        databaseType = dbSection.getString("type", "sqlite");
        databaseUrl = dbSection.getString("url", "jdbc:sqlite:plugins/Vampire/database.db");
        databaseUser = dbSection.getString("user", "");
        databasePassword = dbSection.getString("password", "");
        databaseTablePrefix = dbSection.getString("table-prefix", "sqlite".equalsIgnoreCase(databaseType) ? "" : "vampire_");
        
        // Load config
        databaseConfig = dbSection.getValues(false);
    }
    
    private void loadGeneralSettings() {
        ConfigurationSection generalSection = config.getConfigurationSection("general");
        if (generalSection == null) {
            plugin.getLogger().warning("General section not found in config.yml, using defaults");
            debug = false;
            language = "en";
            saveOnQuit = true;
            autoSave = true;
            autoSaveInterval = 5;
            return;
        }
        
        debug = generalSection.getBoolean("debug", false);
        language = generalSection.getString("language", "en");
        saveOnQuit = generalSection.getBoolean("save-on-quit", true);
        autoSave = generalSection.getBoolean("auto-save", true);
        autoSaveInterval = generalSection.getInt("auto-save-interval", 5);
    }
    
    private void loadVampireSettings() {
        ConfigurationSection vampireSection = config.getConfigurationSection("vampire");
        if (vampireSection == null) {
            plugin.getLogger().warning("Vampire section not found in config.yml, using defaults");
            setDefaultVampireSettings();
            // Also set defaults for new settings if section is missing
            setDefaultNewSettings(); 
            return;
        }
        
        // Load existing settings
        maxBlood = validatePositiveDouble(vampireSection, "blood.max-blood", 20.0);
        bloodRegenRate = validatePositiveDouble(vampireSection, "blood.regen-rate", 0.1);
        nightVision = vampireSection.getBoolean("night-vision.enabled", true);
        sunDamage = vampireSection.getBoolean("daylight.enabled", true);
        sunDamageAmount = validatePositiveDouble(vampireSection, "daylight.damage-amount", 1.0);
        canInfect = vampireSection.getBoolean("infection.can-infect", true);
        infectionChance = validatePercentage(vampireSection, "infection.chance", 0.25); // Might be redundant now?
        infectionDuration = validatePositiveInteger(vampireSection, "infection.duration-seconds", 60); // Cure time?
        canOfferBlood = vampireSection.getBoolean("trade.can-offer", true);
        maxBloodOffer = validatePositiveDouble(vampireSection, "trade.max-offer", 5.0);
        bloodlustThreshold = validatePositiveDouble(vampireSection, "bloodlust.threshold", 15.0);
        bloodlustBloodDecrease = validatePositiveDouble(vampireSection, "bloodlust.blood-decrease-rate", 0.1);
        taskDelay = validatePositiveInteger(vampireSection, "task-delay-ticks", 20);
        infectionRate = validatePositiveDouble(vampireSection, "infection.rate-per-second", 0.00017);
        sunlightDamage = validatePositiveDouble(vampireSection, "daylight.damage-per-second", 1.0);
        bloodDecreaseRate = validatePositiveDouble(vampireSection, "blood.decrease-rate-per-second", 0.01); // Passive drain
        lowBloodThreshold = validatePositiveDouble(vampireSection, "blood.low-threshold", 5.0);

        // Load new settings from the same section
        loadNewSettings(vampireSection); 
    }

    /** Loads the newly added configuration settings. */
    private void loadNewSettings(ConfigurationSection section) {
        // Ensure section is not null before proceeding
        if (section == null) {
             plugin.getLogger().warning("Cannot load new settings: Vampire config section not found.");
             setDefaultNewSettings();
             return;
        }
        maxBloodBonusPerLevel = validatePositiveDouble(section, "level.max-blood-bonus-per-level", 1.0);
        regenDamageCooldownSeconds = validatePositiveInteger(section, "blood.regen-damage-cooldown-seconds", 5);
        regenHungerThreshold = validateIntegerRange(section, "blood.regen-hunger-threshold", 6, 0, 20);
        regenHungerMultiplier = validatePercentage(section, "blood.regen-hunger-multiplier", 0.25);
        regenSatiatedThreshold = validateIntegerRange(section, "blood.regen-satiated-threshold", 18, 0, 20);
        regenSatiatedMultiplier = validatePositiveDouble(section, "blood.regen-satiated-multiplier", 1.1);
        regenRestingMultiplier = validatePositiveDouble(section, "blood.regen-resting-multiplier", 2.0);
        infectBloodCost = validatePositiveDouble(section, "combat.infect-blood-cost", 0.5);
        infectInfectionAmount = validatePercentage(section, "combat.infect-infection-amount", 0.05);
        regenDisableInSunlight = section.getBoolean("blood.regen-disable-in-sunlight", true);
    }

    /** Sets default values for the newly added settings. */
    private void setDefaultNewSettings() {
        maxBloodBonusPerLevel = 1.0;
        regenDamageCooldownSeconds = 5;
        regenHungerThreshold = 6;
        regenHungerMultiplier = 0.25;
        regenSatiatedThreshold = 18;
        regenSatiatedMultiplier = 1.1;
        regenRestingMultiplier = 2.0;
        infectBloodCost = 0.5;
        infectInfectionAmount = 0.05;
        regenDisableInSunlight = true;
    }

    // Helper for integer range validation
    private int validateIntegerRange(ConfigurationSection section, String path, int defaultValue, int min, int max) {
        int value = section.getInt(path, defaultValue);
        if (value < min || value > max) {
            plugin.getLogger().warning("Invalid value for " + path + ": " + value + ". Must be between "+min+" and "+max+". Using default: " + defaultValue);
            return defaultValue;
        }
        return value;
    }
    
    private void setDefaultVampireSettings() {
        maxBlood = 20.0;
        bloodRegenRate = 0.1;
        nightVision = true;
        sunDamage = true;
        sunDamageAmount = 1.0;
        canInfect = true;
        infectionChance = 0.25;
        infectionDuration = 60;
        canOfferBlood = true;
        maxBloodOffer = 5.0;
        bloodlustThreshold = 15.0;
        bloodlustBloodDecrease = 0.1;
        taskDelay = 20;
        infectionRate = 0.00017;
        sunlightDamage = 1.0;
    }
    
    private double validatePositiveDouble(ConfigurationSection section, String path, double defaultValue) {
        double value = section.getDouble(path, defaultValue);
        if (value <= 0) {
            plugin.getLogger().warning("Invalid value for " + path + ": " + value + ". Using default: " + defaultValue);
            return defaultValue;
        }
        return value;
    }
    
    private double validatePercentage(ConfigurationSection section, String path, double defaultValue) {
        double value = section.getDouble(path, defaultValue);
        if (value < 0 || value > 1) {
            plugin.getLogger().warning("Invalid percentage for " + path + ": " + value + ". Using default: " + defaultValue);
            return defaultValue;
        }
        return value;
    }
    
    private int validatePositiveInteger(ConfigurationSection section, String path, int defaultValue) {
        int value = section.getInt(path, defaultValue);
        if (value <= 0) {
            plugin.getLogger().warning("Invalid value for " + path + ": " + value + ". Using default: " + defaultValue);
            return defaultValue;
        }
        return value;
    }
    
    private void loadAltarSettings() {
        ConfigurationSection altarSection = config.getConfigurationSection("altar");
        if (altarSection == null) {
            plugin.getLogger().warning("Altar section not found in config.yml, using defaults");
            altarsEnabled = true;
            altarSearchRadius = 3;
            altarMinRatio = 0.5;
            darkAltarConfig = new HashMap<>();
            lightAltarConfig = new HashMap<>();
            return;
        }
        
        altarsEnabled = altarSection.getBoolean("enabled", true);
        altarSearchRadius = altarSection.getInt("search-radius", 3);
        altarMinRatio = altarSection.getDouble("min-ratio", 0.5);
        
        // Load dark altar config
        ConfigurationSection darkSection = altarSection.getConfigurationSection("dark");
        if (darkSection != null) {
            darkAltarConfig = darkSection.getValues(true);
        }
        
        // Load light altar config
        ConfigurationSection lightSection = altarSection.getConfigurationSection("light");
        if (lightSection != null) {
            lightAltarConfig = lightSection.getValues(true);
        }
    }
    
    /** Loads settings related to sunlight interaction: block opacity and armor protection. */
    private void loadSunlightSettings() {
        blockOpacity.clear();
        armorBaseMaterialOpacities.clear();
        armorTypeWeights.clear();

        // Get the main sunlight section
        ConfigurationSection sunlightSection = config.getConfigurationSection("sunlight");
        if (sunlightSection == null) {
            plugin.getLogger().warning("Sunlight section not found in config.yml. Using default values for block and armor opacity.");
            setDefaultSunlightSettings(); // Call a method to set defaults if the section is missing
            return;
        }

        // Load Base Damage
        sunlightBaseDamage = validatePositiveDouble(sunlightSection, "base_damage", 1.0);

        // Load Thresholds
        ConfigurationSection thresholdSection = sunlightSection.getConfigurationSection("thresholds");
        if (thresholdSection != null) {
            sunlightWeaknessThreshold = validatePercentage(thresholdSection, "weakness", 0.15);
            sunlightSlownessThreshold = validatePercentage(thresholdSection, "slowness", 0.45);
            sunlightBlindnessThreshold = validatePercentage(thresholdSection, "blindness", 0.80);
        } else {
            plugin.getLogger().warning("sunlight.thresholds subsection not found. Using default sunlight effect thresholds.");
            sunlightWeaknessThreshold = 0.15;
            sunlightSlownessThreshold = 0.45;
            sunlightBlindnessThreshold = 0.80;
        }

        // Load Block Opacity
        ConfigurationSection blockSection = sunlightSection.getConfigurationSection("block_opacity");
        if (blockSection != null) {
            int loadedCount = 0; // Counter for successful loads
            VampireMessages.debug("[ConfigLoad][Sunlight] Loading block opacities...");
            for (String key : blockSection.getKeys(false)) {
                Material material = null; // Initialize null
                try {
                    String upperKey = key.toUpperCase(Locale.ROOT);
                    String resolvedName = LEGACY_BLOCK_MATERIALS.getOrDefault(upperKey, upperKey);
                    material = matchBlockMaterial(resolvedName);

                    if (material != null && material.isBlock()) {
                        double opacity = blockSection.getDouble(key);
                        if (opacity < 0.0 || opacity > 1.0) {
                            plugin.getLogger().warning("Invalid opacity value for block " + key + ": " + opacity + ". Clamping to [0, 1].");
                            opacity = Math.max(0.0, Math.min(1.0, opacity));
                        }
                        blockOpacity.put(material, opacity);
                        if (!resolvedName.equals(upperKey)) {
                            plugin.getLogger().info("[ConfigLoad][Sunlight] Remapped block_opacity " + key + " to " + material.name() + ".");
                        }
                        // Log successful load
                        VampireMessages.debug("[ConfigLoad][Sunlight] Loaded opacity for " + material.name() + ": " + String.format("%.3f", opacity));
                        loadedCount++;
                    } else {
                        // Log failure (invalid material or not a block)
                        String suggestion = "";
                        if (LEGACY_BLOCK_MATERIALS.containsKey(upperKey)) {
                            suggestion = " Note: " + upperKey + " was renamed to " + LEGACY_BLOCK_MATERIALS.get(upperKey) + ".";
                        } else if (upperKey.contains("CHAINMAIL")) {
                            suggestion = " Note: CHAINMAIL is for armor, not blocks. Use armor_base_material_opacities instead.";
                        }
                        plugin.getLogger().warning("[ConfigLoad][Sunlight] Invalid or non-block material specified in block_opacity: " + key + " (Resolved to: " + (material != null ? material.name() : "null") + ")" + suggestion);
                    }
                } catch (IllegalArgumentException e) {
                    // Log failure (matchMaterial threw exception)
                    plugin.getLogger().warning("[ConfigLoad][Sunlight] Invalid material specified in block_opacity (IllegalArgumentException): " + key);
                } catch (Exception e) {
                    // Catch any other unexpected errors during material processing
                    plugin.getLogger().log(Level.WARNING, "[ConfigLoad][Sunlight] Unexpected error processing material key '" + key + "'", e);
                }
            }
            VampireMessages.debug("[ConfigLoad][Sunlight] Finished loading block opacities. Successfully loaded " + loadedCount + " entries.");
        } else {
            plugin.getLogger().warning("sunlight.block_opacity subsection not found. Using default block opacities.");
            setDefaultBlockOpacities();
        }

        // Load Armor Material Opacities
        ConfigurationSection materialSection = sunlightSection.getConfigurationSection("armor_base_material_opacities");
        if (materialSection != null) {
            for (String key : materialSection.getKeys(false)) {
                double opacity = materialSection.getDouble(key);
                if (opacity < 0.0) { // Allow opacity > 1.0 if desired, but not negative
                   plugin.getLogger().warning("Invalid negative opacity value for armor material " + key + ": " + opacity + ". Setting to 0.");
                   opacity = 0.0;
                }
                armorBaseMaterialOpacities.put(key.toUpperCase(), opacity); // Store key as uppercase
            }
        } else {
             plugin.getLogger().warning("sunlight.armor_base_material_opacities subsection not found. Using default material opacities.");
             setDefaultArmorMaterialOpacities();
        }

        // Load Armor Type Weights
        ConfigurationSection typeSection = sunlightSection.getConfigurationSection("armor_type_weights");
        if (typeSection != null) {
            for (String key : typeSection.getKeys(false)) {
                 double weight = typeSection.getDouble(key);
                 if (weight < 0.0) {
                    plugin.getLogger().warning("Invalid negative weight value for armor type " + key + ": " + weight + ". Setting to 0.");
                    weight = 0.0;
                 }
                 armorTypeWeights.put(key.toUpperCase(), weight); // Store key as uppercase
            }
        } else {
            plugin.getLogger().warning("sunlight.armor_type_weights subsection not found. Using default type weights.");
            setDefaultArmorTypeWeights();
        }
    }
    
    // --- Helper methods to set default sunlight values --- 
    private void setDefaultSunlightSettings() {
        sunlightBaseDamage = 1.0; // Default base damage
        setDefaultBlockOpacities();
        setDefaultArmorMaterialOpacities();
        setDefaultArmorTypeWeights();
    }

    private void setDefaultBlockOpacities() {
        blockOpacity.clear();
        // Add essential defaults
        blockOpacity.put(Material.STONE, 0.9);
        blockOpacity.put(Material.DIRT, 0.8);
        blockOpacity.put(Material.GLASS, 0.1);
        blockOpacity.put(Material.WATER, 0.3);
        // Chains are open blocks, similar to iron bars. Unlisted blocks default to fully opaque.
        blockOpacity.put(Material.IRON_CHAIN, 0.15);
        blockOpacity.put(Material.COPPER_CHAIN, 0.15);
        blockOpacity.put(Material.EXPOSED_COPPER_CHAIN, 0.15);
        blockOpacity.put(Material.WEATHERED_COPPER_CHAIN, 0.15);
        blockOpacity.put(Material.OXIDIZED_COPPER_CHAIN, 0.15);
        blockOpacity.put(Material.WAXED_COPPER_CHAIN, 0.15);
        blockOpacity.put(Material.WAXED_EXPOSED_COPPER_CHAIN, 0.15);
        blockOpacity.put(Material.WAXED_WEATHERED_COPPER_CHAIN, 0.15);
        blockOpacity.put(Material.WAXED_OXIDIZED_COPPER_CHAIN, 0.15);
    }

    /**
     * Rewrites renamed block_opacity keys in the on-disk config.
     * The previous value is copied onto the modern name when that name is not already set,
     * then the old key is removed so startup does not warn about it.
     */
    private void migrateLegacyBlockOpacityKeys() {
        if (config == null) {
            return;
        }
        ConfigurationSection blockSection = config.getConfigurationSection("sunlight.block_opacity");
        if (blockSection == null) {
            return;
        }

        boolean changed = false;
        for (String key : new ArrayList<>(blockSection.getKeys(false))) {
            String modern = LEGACY_BLOCK_MATERIALS.get(key.toUpperCase(Locale.ROOT));
            if (modern == null || modern.equalsIgnoreCase(key)) {
                continue;
            }
            if (!sectionContainsIgnoreCase(blockSection, modern)) {
                blockSection.set(modern, blockSection.get(key));
            }
            blockSection.set(key, null);
            changed = true;
            plugin.getLogger().info("Remapped sunlight.block_opacity." + key + " to " + modern + ".");
        }

        if (!changed) {
            return;
        }
        // Edit the key text in place. YamlConfiguration.save() would drop every comment.
        rewriteLegacyBlockOpacityKeys();
    }

    /**
     * Renames legacy block_opacity keys in config.yml without rewriting the rest of the file.
     * Only {@code sunlight.block_opacity} is touched. Quoted keys ({@code "CHAIN"}) count,
     * and a modern name elsewhere in the file does not hide a custom opacity here.
     * A legacy key is replaced only when it is the whole key (CHAIN does not match CHAINMAIL).
     * If the modern name is already present in this section, the legacy line is removed.
     */
    private void rewriteLegacyBlockOpacityKeys() {
        if (configFile == null || !configFile.isFile()) {
            return;
        }
        try {
            List<String> lines = Files.readAllLines(configFile.toPath(), StandardCharsets.UTF_8);
            Files.write(configFile.toPath(), rewriteBlockOpacityLines(lines), StandardCharsets.UTF_8);
        } catch (IOException e) {
            plugin.getLogger().log(Level.WARNING, "Could not rewrite remapped block opacity keys in config.yml", e);
        }
    }

    /**
     * @param lines the full config.yml text, one entry per line without terminators
     * @return the same lines with legacy keys under sunlight.block_opacity renamed
     */
    static List<String> rewriteBlockOpacityLines(List<String> lines) {
        Pattern keyPattern = Pattern.compile("^(\\s*)([\"']?)([A-Za-z0-9_]+)\\2(\\s*:\\s*)(.*)$");
        int opacityStart = -1;
        int opacityIndent = -1;
        int opacityEnd = lines.size();
        int sunlightIndent = -1;

        for (int i = 0; i < lines.size(); i++) {
            Matcher matcher = keyPattern.matcher(lines.get(i));
            if (!matcher.matches()) {
                continue;
            }
            int indent = matcher.group(1).length();
            String key = matcher.group(3).toUpperCase(Locale.ROOT);
            if (sunlightIndent < 0) {
                if ("SUNLIGHT".equals(key)) {
                    sunlightIndent = indent;
                }
                continue;
            }
            if (indent <= sunlightIndent) {
                if (opacityStart >= 0) {
                    opacityEnd = i;
                    break;
                }
                sunlightIndent = "SUNLIGHT".equals(key) ? indent : -1;
                continue;
            }
            if (opacityStart < 0 && "BLOCK_OPACITY".equals(key)) {
                opacityStart = i;
                opacityIndent = indent;
                continue;
            }
            if (opacityStart >= 0 && indent <= opacityIndent) {
                opacityEnd = i;
                break;
            }
        }

        if (opacityStart < 0) {
            return new ArrayList<>(lines);
        }

        Set<String> present = new HashSet<>();
        for (int i = opacityStart + 1; i < opacityEnd; i++) {
            Matcher matcher = keyPattern.matcher(lines.get(i));
            if (!matcher.matches() || matcher.group(1).length() <= opacityIndent) {
                continue;
            }
            present.add(matcher.group(3).toUpperCase(Locale.ROOT));
        }

        List<String> rewritten = new ArrayList<>(lines.size());
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i);
            if (i <= opacityStart || i >= opacityEnd) {
                rewritten.add(line);
                continue;
            }
            Matcher matcher = keyPattern.matcher(line);
            if (!matcher.matches() || matcher.group(1).length() <= opacityIndent) {
                rewritten.add(line);
                continue;
            }
            String key = matcher.group(3).toUpperCase(Locale.ROOT);
            String modern = LEGACY_BLOCK_MATERIALS.get(key);
            if (modern == null) {
                rewritten.add(line);
                continue;
            }
            if (present.contains(modern)) {
                continue;
            }
            String quote = matcher.group(2);
            rewritten.add(matcher.group(1) + quote + modern + quote + matcher.group(4) + matcher.group(5));
            present.add(modern);
        }
        return rewritten;
    }

    private static boolean sectionContainsIgnoreCase(ConfigurationSection section, String key) {
        for (String existing : section.getKeys(false)) {
            if (existing.equalsIgnoreCase(key)) {
                return true;
            }
        }
        return false;
    }

    private static Material matchBlockMaterial(String name) {
        Material material = Material.matchMaterial(name);
        if (material == null) {
            material = Material.matchMaterial("minecraft:" + name);
        }
        if (material == null) {
            try {
                material = Material.valueOf(name);
            } catch (IllegalArgumentException ignored) {
                // Unknown material name.
            }
        }
        return material;
    }

    private void setDefaultArmorMaterialOpacities() {
        armorBaseMaterialOpacities.clear();
        armorBaseMaterialOpacities.put("LEATHER", 0.15);
        armorBaseMaterialOpacities.put("CHAINMAIL", 0.25);
        armorBaseMaterialOpacities.put("IRON", 0.35);
        armorBaseMaterialOpacities.put("GOLD", 0.20);
        armorBaseMaterialOpacities.put("DIAMOND", 0.45);
        armorBaseMaterialOpacities.put("NETHERITE", 0.60);
        armorBaseMaterialOpacities.put("TURTLE", 0.30);
        armorBaseMaterialOpacities.put("ELYTRA", 0.05); // Elytra has low opacity
    }

    private void setDefaultArmorTypeWeights() {
        armorTypeWeights.clear();
        armorTypeWeights.put("HELMET", 0.25);
        armorTypeWeights.put("CHESTPLATE", 0.40);
        armorTypeWeights.put("LEGGINGS", 0.25);
        armorTypeWeights.put("BOOTS", 0.10);
        armorTypeWeights.put("ELYTRA", 0.40); // Elytra uses the chestplate slot weight
    }
    
    public void saveConfig() {
        try {
            config.save(configFile);
        } catch (IOException e) {
            plugin.getLogger().log(Level.SEVERE, "Could not save config to " + configFile, e);
        }
    }
    
    // Getters for database settings
    public String getDatabaseType() {
        return databaseType;
    }
    
    public String getDatabaseUrl() {
        return databaseUrl;
    }
    
    public String getDatabaseUser() {
        return databaseUser;
    }
    
    public String getDatabasePassword() {
        return databasePassword;
    }
    
    /**
     * Gets the configured database table prefix.
     * Defaults to "vampire_" for non-SQLite types if not specified, empty for SQLite.
     * @return The table prefix string.
     */
    public String getDatabaseTablePrefix() {
        return databaseTablePrefix;
    }

    /**
     * Builds the shared-library connection settings from this configuration.
     * Used by both Flyway migrations and the Hibernate session manager.
     *
     * @return the database settings for the clockworx-data layer
     */
    public org.clockworx.data.DatabaseSettings getDatabaseSettings() {
        return org.clockworx.data.DatabaseSettings.withDefaults(
                org.clockworx.data.DatabaseType.fromString(databaseType),
                databaseUrl, databaseUser, databasePassword, databaseTablePrefix);
    }
    
    public FileConfiguration getConfig() {
        return config;
    }
    
    public Map<String, Object> getDatabaseConfig() {
        return databaseConfig;
    }
    
    // Getters for general settings
    public boolean isDebug() {
        return debug;
    }
    
    /**
     * Sets the debug mode status in memory for the current session.
     * Note: This does not save the change to config.yml.
     * 
     * @param debug The new debug status.
     */
    public void setDebug(boolean debug) {
        this.debug = debug;
    }
    
    public String getLanguage() {
        return language;
    }
    
    public boolean isSaveOnQuit() {
        return saveOnQuit;
    }
    
    public boolean isAutoSave() {
        return autoSave;
    }
    
    public int getAutoSaveInterval() {
        return autoSaveInterval;
    }
    
    // Getters for vampire settings
    public double getMaxBlood() {
        return maxBlood;
    }
    
    public double getBloodRegenRate() {
        return bloodRegenRate;
    }
    
    public boolean isNightVision() {
        return nightVision;
    }
    
    public boolean isSunDamage() {
        return sunDamage;
    }
    
    public double getSunDamageAmount() {
        return sunDamageAmount;
    }
    
    public boolean isCanInfect() {
        return canInfect;
    }
    
    public double getInfectionChance() {
        return infectionChance;
    }
    
    public int getInfectionDuration() {
        return infectionDuration;
    }
    
    public boolean isCanOfferBlood() {
        return canOfferBlood;
    }
    
    public double getMaxBloodOffer() {
        return maxBloodOffer;
    }
    
    public double getBloodlustThreshold() {
        return bloodlustThreshold;
    }
    
    public double getBloodlustBloodDecrease() {
        return bloodlustBloodDecrease;
    }
    
    public int getTaskDelay() {
        return taskDelay;
    }
    
    public double getInfectionRate() {
        return infectionRate;
    }
    
    public double getSunlightDamage() {
        return sunlightDamage;
    }
    
    // Getters for altar settings
    public boolean isAltarsEnabled() {
        return altarsEnabled;
    }
    
    public int getAltarSearchRadius() {
        return altarSearchRadius;
    }
    
    public double getAltarMinRatio() {
        return altarMinRatio;
    }
    
    public Map<String, Object> getDarkAltarConfig() {
        return darkAltarConfig;
    }
    
    public Map<String, Object> getLightAltarConfig() {
        return lightAltarConfig;
    }
    
    // Getters for block opacity settings
    public double getBlockOpacity(Material material) {
        // Default to 1.0 (fully opaque) if material not explicitly defined
        if (material == null) { // Add null check just in case
            return 1.0;
        }
        // Special case check for AIR types is redundant now as they are in the config map
        // if (material == Material.AIR || material == Material.CAVE_AIR || material == Material.VOID_AIR) {
        //    return 0.0;
        // }
        return blockOpacity.getOrDefault(material, 1.0); // <-- Correct Default: 1.0
    }
    
    /**
     * Gets the configured map of base opacity values for different armor materials.
     * Keys are uppercase material names (e.g., "IRON", "LEATHER").
     * Values are the base opacity contribution (>= 0.0).
     * @return The map of armor base material opacities.
     */
    public Map<String, Double> getArmorBaseMaterialOpacities() {
        return Collections.unmodifiableMap(armorBaseMaterialOpacities);
    }

    /**
     * Gets the configured map of weights for different armor types/slots.
     * Keys are uppercase armor types (e.g., "HELMET", "CHESTPLATE").
     * Values are the weight multipliers (>= 0.0).
     * @return The map of armor type weights.
     */
    public Map<String, Double> getArmorTypeWeights() {
        return Collections.unmodifiableMap(armorTypeWeights);
    }
    
    // Helper method to get Material from string
    public Material getMaterial(String materialName) {
        try {
            return Material.valueOf(materialName);
        } catch (IllegalArgumentException e) {
            plugin.getLogger().warning("Invalid material: " + materialName);
            return Material.STONE; // Default material
        }
    }
    
    private PotionEffect createEffect(String path) {
        String effectName = config.getString(path + ".type");
        if (effectName == null || effectName.isEmpty()) {
            plugin.getLogger().warning("Missing potion effect type at " + path);
            return null;
        }
        String registryName = LEGACY_POTION_EFFECTS.getOrDefault(
                effectName.toUpperCase(Locale.ROOT),
                effectName.toLowerCase(Locale.ROOT));
        PotionEffectType type = Registry.POTION_EFFECT_TYPE.get(org.bukkit.NamespacedKey.minecraft(registryName));
        if (type == null) {
            plugin.getLogger().warning("Unknown potion effect '" + effectName + "' at " + path);
            return null;
        }
        int duration = config.getInt(path + ".duration");
        int amplifier = config.getInt(path + ".amplifier");
        return new PotionEffect(type, duration, amplifier);
    }
    
    public PotionEffect getVampireEffect() {
        return createEffect("vampire.effects.vampire");
    }
    
    public PotionEffect getBloodlustEffect() {
        return createEffect("vampire.effects.bloodlust");
    }
    
    public PotionEffect getNightVisionEffect() {
        return createEffect("vampire.effects.nightvision");
    }
    
    public PotionEffect getInfectedEffect() {
        return createEffect("vampire.effects.infected");
    }
    
    public PotionEffect getHumanEffect() {
        return createEffect("vampire.effects.human");
    }
    
    public double getCombatDamageFactorWithBloodlust() {
        return config.getDouble("vampire.combat.damageFactor.withBloodlust");
    }
    
    public double getCombatDamageFactorWithoutBloodlust() {
        return config.getDouble("vampire.combat.damageFactor.withoutBloodlust");
    }
    
    public double getCombatInfectRiskWithIntent() {
        return config.getDouble("vampire.combat.infectRisk.withIntent");
    }
    
    public double getCombatInfectRiskWithoutIntent() {
        return config.getDouble("vampire.combat.infectRisk.withoutIntent");
    }
    
    public long getShriekCooldown() {
        return config.getLong("vampire.shriek.cooldown_seconds", 60) * 1000L; // Convert seconds to ms
    }
    
    /**
     * Gets the sound key string to play when a player uses the shriek ability.
     * Defaults to "minecraft:entity.ghast.scream".
     * @return The sound key string.
     */
    public String getShriekSoundKey() {
        // Read the key string directly, remove Sound.valueOf
        return config.getString("vampire.shriek.sound_key", "minecraft:entity.ghast.scream");
    }
    
    public long getTradeOfferTolerance() {
        return config.getLong("vampire.trade.offerTolerance");
    }
    
    public double getTradeOfferMaxDistance() {
        return config.getDouble("vampire.trade.maxDistance");
    }
    
    public long getTruceBreakTime() {
        return config.getLong("vampire.truce.breakTime");
    }
    
    public boolean isDebugEnabled() {
        return config.getBoolean("debug");
    }

    private void loadNightVisionSettings() {
        ConfigurationSection nightVisionSection = config.getConfigurationSection("vampire.night-vision");
        if (nightVisionSection != null) {
            nightVisionEnabled = nightVisionSection.getBoolean("enabled", true);
            nightVisionLevel = nightVisionSection.getInt("level", 1);
        }
    }

    private void loadBloodlustSettings() {
        ConfigurationSection bloodlustSection = config.getConfigurationSection("vampire.bloodlust");
        if (bloodlustSection != null) {
            bloodlustDuration = bloodlustSection.getInt("duration", 300);
            bloodlustDamageBoost = bloodlustSection.getDouble("damage-boost", 1.5);
            bloodlustSpeedBoost = bloodlustSection.getDouble("speed-boost", 1.2);
            bloodlustCooldown = bloodlustSection.getInt("cooldown", 600);
        }
    }

    // Getters for night vision settings
    public boolean isNightVisionEnabled() {
        return nightVisionEnabled;
    }

    public int getNightVisionLevel() {
        return nightVisionLevel;
    }

    // Getters for bloodlust settings
    public int getBloodlustDuration() {
        return bloodlustDuration;
    }

    public double getBloodlustDamageBoost() {
        return bloodlustDamageBoost;
    }

    public double getBloodlustSpeedBoost() {
        return bloodlustSpeedBoost;
    }

    public int getBloodlustCooldown() {
        return bloodlustCooldown;
    }

    // Getters for vampire settings
    public double getBloodDecreaseRate() {
        return bloodDecreaseRate;
    }

    public double getLowBloodThreshold() {
        return lowBloodThreshold;
    }

    // --- Getters for New Settings --- 

    /**
     * Gets the bonus to maximum blood capacity granted per vampire level.
     * @return Bonus max blood per level.
     */
    public double getMaxBloodBonusPerLevel() {
        return maxBloodBonusPerLevel;
    }

    /**
     * Gets the cooldown in seconds after taking damage before blood regeneration resumes.
     * @return Damage cooldown in seconds.
     */
    public int getRegenDamageCooldownSeconds() {
        return regenDamageCooldownSeconds;
    }

    /**
     * Gets the food level (0-20) below which blood regeneration rate is penalized.
     * @return Hunger threshold for regeneration penalty.
     */
    public int getRegenHungerThreshold() {
        return regenHungerThreshold;
    }

    /**
     * Gets the multiplier (e.g., 0.25 for 25%) applied to blood regeneration when below the hunger threshold.
     * @return Hunger regeneration multiplier.
     */
    public double getRegenHungerMultiplier() {
        return regenHungerMultiplier;
    }

    /**
     * Gets the food level (0-20) at or above which blood regeneration rate is boosted.
     * @return Satiated threshold for regeneration boost.
     */
    public int getRegenSatiatedThreshold() {
        return regenSatiatedThreshold;
    }

    /**
     * Gets the multiplier (e.g., 1.1 for 110%) applied to blood regeneration when at or above the satiated threshold.
     * @return Satiated regeneration multiplier.
     */
    public double getRegenSatiatedMultiplier() {
        return regenSatiatedMultiplier;
    }

    /**
     * Gets the multiplier (e.g., 2.0 for 200%) applied to blood regeneration when the player is sleeping.
     * @return Resting regeneration multiplier.
     */
    public double getRegenRestingMultiplier() {
        return regenRestingMultiplier;
    }

    /**
     * Gets the amount of blood consumed when a vampire successfully hits an entity with infection intent enabled.
     * @return Blood cost per infecting attack.
     */
    public double getInfectBloodCost() {
        return infectBloodCost;
    }

    /**
     * Gets the amount of infection (0.0 to 1.0) applied per successful infecting attack.
     * @return Infection amount per infecting attack.
     */
    public double getInfectInfectionAmount() {
        return infectInfectionAmount;
    }

    /**
     * Gets whether blood regeneration should be disabled when the player is exposed to direct sunlight.
     * Checks config path: vampire.blood.regen-disable-in-sunlight
     * @return True if regeneration is disabled in sunlight, false otherwise.
     */
    public boolean getRegenDisableInSunlight() {
        return regenDisableInSunlight;
    }

    /** Loads the gift offer configuration settings. */
    private void loadGiftSettings() {
        ConfigurationSection giftSection = config.getConfigurationSection("vampire.gift");
        if (giftSection == null) {
            plugin.getLogger().warning("Gift section (vampire.gift) not found in config.yml, using defaults.");
            setDefaultGiftSettings();
            return;
        }
        giftEnabled = giftSection.getBoolean("enabled", true);
        giftMaxDistance = validatePositiveDouble(giftSection, "max-distance", 5.0);
        giftBloodCost = validatePositiveDouble(giftSection, "blood-cost", 5.0);
        giftOfferToleranceSeconds = validatePositiveInteger(giftSection, "offer-tolerance-seconds", 60);
    }

    /** Sets default values for the gift offer settings. */
    private void setDefaultGiftSettings() {
        giftEnabled = true;
        giftMaxDistance = 5.0;
        giftBloodCost = 5.0;
        giftOfferToleranceSeconds = 60;
    }

    // --- Getters for Gift Offer Settings --- 

    /**
     * Checks if the Offer Gift mechanic is enabled.
     * @return True if enabled, false otherwise.
     */
    public boolean isGiftEnabled() {
        return giftEnabled;
    }

    /**
     * Gets the maximum distance allowed between players for offering or accepting the Dark Gift.
     * @return Maximum distance in blocks.
     */
    public double getGiftMaxDistance() {
        return giftMaxDistance;
    }

    /**
     * Gets the amount of blood the offering vampire must pay to turn the target.
     * @return Blood cost for the offerer.
     */
    public double getGiftBloodCost() {
        return giftBloodCost;
    }

    /**
     * Gets the time in seconds an offer for the Dark Gift remains valid before expiring.
     * @return Offer tolerance in seconds.
     */
    public int getGiftOfferToleranceSeconds() {
        return giftOfferToleranceSeconds;
    }

    /** Loads the blood source configuration settings. */
    private void loadBloodSourceSettings() {
        ConfigurationSection bsSection = config.getConfigurationSection("vampire.blood_sources");
        if (bsSection == null) {
            plugin.getLogger().warning("Blood sources section (vampire.blood_sources) not found in config.yml, using defaults.");
            setDefaultBloodSourceSettings();
            // Load stray settings from root as fallback if section is missing
            playerHealthCostOnHit = config.getDouble("damage_per_hit", 0.0); // Load damage_per_hit from root
            // anger_on_hit isn't stored in a field currently, maybe add later?
            // boolean angerOnHit = config.getBoolean("anger_on_hit", true); 
            return;
        }

        // Clear previous values before loading new ones
        bloodGainPerHit.clear();
        ConfigurationSection gainSection = bsSection.getConfigurationSection("gain_per_hit");
        if (gainSection != null) {
            for (String entityTypeName : gainSection.getKeys(false)) {
                try {
                    EntityType type = EntityType.valueOf(entityTypeName.toUpperCase());
                    double amount = gainSection.getDouble(entityTypeName, 0.0);
                    if (amount < 0) {
                        plugin.getLogger().warning("Invalid negative blood gain value for " + entityTypeName + ", setting to 0.");
                        amount = 0.0;
                    }
                    bloodGainPerHit.put(type, amount);
                    VampireMessages.debug("Loaded blood source: " + type + " -> " + amount);
                } catch (IllegalArgumentException e) {
                    plugin.getLogger().warning("Invalid entity type in blood sources config: " + entityTypeName);
                }
            }
        }

        playerHealthCostOnHit = bsSection.getDouble("player_health_cost_on_hit", 0.0);
        if (playerHealthCostOnHit < 0) {
            plugin.getLogger().warning("Invalid negative player health cost: " + playerHealthCostOnHit + ", setting to 0.");
            playerHealthCostOnHit = 0.0;
        }
        VampireMessages.debug("Loaded player health cost on hit: " + playerHealthCostOnHit);

        // Load stray settings from root level as they are misplaced in the current config
        // These override the default if the main section was found but they exist at root
        playerHealthCostOnHit = config.getDouble("damage_per_hit", playerHealthCostOnHit); // Read from root, fallback to section default
        // boolean angerOnHit = config.getBoolean("anger_on_hit", true); // Read from root, maybe store later?
        VampireMessages.debug("Final player health cost (considering root damage_per_hit): " + playerHealthCostOnHit);
    }

    /** Sets default values for the blood source settings. */
    private void setDefaultBloodSourceSettings() {
        bloodGainPerHit = new HashMap<>(); // Ensure it's a new map if defaults are set
        // Add a few key defaults programmatically - config.yml provides the full list
        bloodGainPerHit.put(EntityType.PLAYER, 0.5);
        bloodGainPerHit.put(EntityType.VILLAGER, 1.0);
        bloodGainPerHit.put(EntityType.COW, 0.8);
        bloodGainPerHit.put(EntityType.PIG, 0.7);
        bloodGainPerHit.put(EntityType.CHICKEN, 0.3);
        bloodGainPerHit.put(EntityType.ZOMBIE, 0.0);
        bloodGainPerHit.put(EntityType.SKELETON, 0.0);
        playerHealthCostOnHit = 0.0;
    }

    // --- Getters for Blood Source Settings (New) --- 

    /**
     * Gets the amount of blood gained per hit for a specific entity type.
     * Returns 0.0 if the entity type is not configured or invalid.
     *
     * @param type The EntityType.
     * @return The amount of blood gained, or 0.0.
     */
    public double getBloodGain(EntityType type) {
        return bloodGainPerHit.getOrDefault(type, 0.0);
    }

    /**
     * Gets the amount of health damage dealt to a player when a vampire
     * successfully gains blood from hitting them.
     *
     * @return The health cost (damage amount).
     */
    public double getPlayerHealthCostOnHit() {
        return playerHealthCostOnHit;
    }

    /** Loads the item configuration settings. */
    private void loadItemSettings() {
        ConfigurationSection itemSection = config.getConfigurationSection("items");
        if (itemSection == null) {
            plugin.getLogger().warning("Items section (items) not found in config.yml, using defaults.");
            setDefaultItemSettings();
            return;
        }

        ConfigurationSection bvSection = itemSection.getConfigurationSection("blood_vial");
        if (bvSection != null) {
            bloodVialInfectionAmount = validatePercentage(bvSection, "infection_amount", 0.15);
        } else {
            bloodVialInfectionAmount = 0.15; // Default if subsection missing
        }

        ConfigurationSection hwSection = itemSection.getConfigurationSection("holy_water");
        if (hwSection != null) {
            holyWaterVampireDamage = validatePositiveDouble(hwSection, "vampire_damage", 4.0);
            holyWaterUndeadDamage = validatePositiveDouble(hwSection, "undead_damage", 6.0);
            holyWaterInfectionCureAmount = validatePercentage(hwSection, "infection_cure_amount", 0.25);
        } else {
             // Defaults if subsection missing
             holyWaterVampireDamage = 4.0;
             holyWaterUndeadDamage = 6.0;
             holyWaterInfectionCureAmount = 0.25;
        }
        // Format the debug string before passing it
        String debugMsg = String.format("Loaded item settings: BV Infect=%.2f, HW VampDmg=%.1f, HW UndeadDmg=%.1f, HW Cure=%.2f", 
            bloodVialInfectionAmount, holyWaterVampireDamage, holyWaterUndeadDamage, holyWaterInfectionCureAmount);
        VampireMessages.debug(debugMsg);
    }

    /** Sets default values for the item settings. */
    private void setDefaultItemSettings() {
         bloodVialInfectionAmount = 0.15;
         holyWaterVampireDamage = 4.0;
         holyWaterUndeadDamage = 6.0;
         holyWaterInfectionCureAmount = 0.25;
    }

    // --- Getters for Item Settings (New) --- 

    public double getBloodVialInfectionAmount() {
        return bloodVialInfectionAmount;
    }

    public double getHolyWaterVampireDamage() {
        return holyWaterVampireDamage;
    }

    public double getHolyWaterUndeadDamage() {
        return holyWaterUndeadDamage;
    }

    public double getHolyWaterInfectionCureAmount() {
        return holyWaterInfectionCureAmount;
    }

    // --- Getter for Sunlight Base Damage --- 
    public double getSunlightBaseDamage() {
        return sunlightBaseDamage;
    }

    /**
     * Gets the sound key string for successful Dark Altar activation.
     * Defaults to "minecraft:entity.wither.spawn".
     * @return The sound key string.
     */
    public String getAltarDarkSuccessSoundKey() {
        return config.getString("altar.dark.success_sound_key", "minecraft:entity.wither.spawn");
    }

    /**
     * Gets the sound key string for successful Light Altar activation.
     * Defaults to "minecraft:entity.player.levelup".
     * @return The sound key string.
     */
    public String getAltarLightSuccessSoundKey() {
        return config.getString("altar.light.success_sound_key", "minecraft:entity.player.levelup");
    }

    /**
     * Gets the sound key string for failed altar rituals (movement, etc.).
     * Defaults to "minecraft:entity.enderman.teleport".
     * @return The sound key string.
     */
    public String getAltarFailSoundKey() {
        return config.getString("altar.fail_sound_key", "minecraft:entity.enderman.teleport");
    }

    public double getCombatInfectionChance() {
        return config.getDouble("vampire.combat.infectRisk.withIntent", 0.3);
    }

    /**
     * Gets the sound key string for the infection effect.
     * Defaults to "minecraft:entity.zombie.infect".
     * @return The sound key string.
     */
    public String getInfectionSoundKey() {
        return config.getString("vampire.effects.infection.sound_key", "minecraft:entity.zombie.infect");
    }

    /**
     * Gets the sound key string for the cure effect.
     * Defaults to "minecraft:entity.zombie_villager.cure".
     * @return The sound key string.
     */
    public String getCureSoundKey() {
        return config.getString("vampire.effects.cure.sound_key", "minecraft:entity.zombie_villager.cure");
    }

    // --- Particle Settings Getters ---

    private Map<String, Object> getParticleSettings(String path, Map<String, Object> defaults) {
        ConfigurationSection section = config.getConfigurationSection(path);
        if (section == null) {
            plugin.getLogger().warning("Particle settings section not found: " + path + ". Using defaults.");
            return defaults;
        }
        // Merge defaults with actual values found, giving priority to actual values
        Map<String, Object> settings = new HashMap<>(defaults); 
        settings.putAll(section.getValues(false)); 
        return settings;
    }

    private Map<String, Object> getDefaultInfectionParticleSettings() {
        Map<String, Object> defaults = new HashMap<>();
        defaults.put("type", "WITCH");
        defaults.put("count", 30);
        defaults.put("offset_x", 0.5);
        defaults.put("offset_y", 1.0);
        defaults.put("offset_z", 0.5);
        defaults.put("speed", 0.1);
        return defaults;
    }

    public Map<String, Object> getInfectionParticleSettings() {
        return getParticleSettings("vampire.effects.infection.particles", getDefaultInfectionParticleSettings());
    }

    private Map<String, Object> getDefaultCureParticleSettings() {
        Map<String, Object> defaults = new HashMap<>();
        defaults.put("type", "ENTITY_EFFECT");
        defaults.put("count", 30);
        defaults.put("offset_x", 0.5);
        defaults.put("offset_y", 1.0);
        defaults.put("offset_z", 0.5);
        defaults.put("speed", 0.1);
        return defaults;
    }

    public Map<String, Object> getCureParticleSettings() {
        return getParticleSettings("vampire.effects.cure.particles", getDefaultCureParticleSettings());
    }

    /** Helper to safely get Particle from config settings map */
    public Particle getParticleType(Map<String, Object> settings, Particle defaultType) {
        String typeName = (String) settings.getOrDefault("type", defaultType.name());
        try {
            return Particle.valueOf(typeName.toUpperCase());
        } catch (IllegalArgumentException e) {
            plugin.getLogger().warning("Invalid particle type: " + typeName + ". Defaulting to " + defaultType.name());
            return defaultType;
        }
    }

    /** Helper to safely get integer from config settings map */
    public int getParticleInt(Map<String, Object> settings, String key, int defaultValue) {
        Object value = settings.getOrDefault(key, defaultValue);
        if (value instanceof Number) {
            return ((Number) value).intValue();
        }
        plugin.getLogger().warning("Invalid integer value for particle setting '" + key + "': " + value + ". Using default: " + defaultValue);
        return defaultValue;
    }

    /** Helper to safely get double from config settings map */
    public double getParticleDouble(Map<String, Object> settings, String key, double defaultValue) {
        Object value = settings.getOrDefault(key, defaultValue);
        if (value instanceof Number) {
            return ((Number) value).doubleValue();
        }
        plugin.getLogger().warning("Invalid double value for particle setting '" + key + "': " + value + ". Using default: " + defaultValue);
        return defaultValue;
    }

    // --- Getters for Sunlight Thresholds ---

    public double getSunlightWeaknessThreshold() {
        return sunlightWeaknessThreshold;
    }

    public double getSunlightSlownessThreshold() {
        return sunlightSlownessThreshold;
    }

    public double getSunlightBlindnessThreshold() {
        return sunlightBlindnessThreshold;
    }
    
    /**
     * Checks if a version string contains placeholder values that weren't replaced during build.
     * 
     * @param version The version string to check.
     * @return true if the version contains placeholders, false otherwise.
     */
    private boolean isPlaceholderVersion(String version) {
        if (version == null || version.isEmpty()) {
            return false;
        }
        // Check for common placeholder patterns
        return version.contains("${project.version}") 
            || version.contains("${version}")
            || version.contains("$project.version")
            || version.contains("$version");
    }
    
    /**
     * Normalizes a version string by replacing placeholder values with the actual plugin version.
     * If the version contains placeholders, returns the actual plugin version.
     * Otherwise, returns the version as-is.
     * 
     * @param version The version string to normalize.
     * @return The normalized version string.
     */
    private String normalizeVersion(String version) {
        if (version == null || version.isEmpty()) {
            return plugin.getPluginMeta().getVersion();
        }
        
        if (isPlaceholderVersion(version)) {
            // If plugin version itself has placeholders, we can't fix it - log warning
            String actualVersion = plugin.getPluginMeta().getVersion();
            if (isPlaceholderVersion(actualVersion)) {
                plugin.getLogger().severe("*********************************************************************");
                plugin.getLogger().severe("CRITICAL: Plugin JAR was not built correctly!");
                plugin.getLogger().severe("Plugin version contains placeholders: " + actualVersion);
                plugin.getLogger().severe("This indicates the build process did not replace version placeholders.");
                plugin.getLogger().severe("Please rebuild the plugin with: ./gradlew clean build");
                plugin.getLogger().severe("*********************************************************************");
                // Return a safe default
                return "0.0.0";
            }
            return actualVersion;
        }
        
        return version;
    }
} 