package dev.adenvt.stoneportal;

import dev.adenvt.stoneportal.access.PermissionAccessPolicy;
import dev.adenvt.stoneportal.access.PortalAccessPolicy;
import dev.adenvt.stoneportal.command.StonePortalCommand;
import dev.adenvt.stoneportal.config.PluginConfig;
import dev.adenvt.stoneportal.economy.NoCostProvider;
import dev.adenvt.stoneportal.economy.TravelCostProvider;
import dev.adenvt.stoneportal.listener.BlockListener;
import dev.adenvt.stoneportal.listener.PlayerListener;
import dev.adenvt.stoneportal.listener.SignListener;
import dev.adenvt.stoneportal.listener.WandListener;
import dev.adenvt.stoneportal.listener.WorldListener;
import dev.adenvt.stoneportal.portal.PortalActivator;
import dev.adenvt.stoneportal.portal.PortalManager;
import dev.adenvt.stoneportal.portal.PortalRegistry;
import dev.adenvt.stoneportal.portal.PortalTraveler;
import dev.adenvt.stoneportal.portal.VanillaPortalLinker;
import dev.adenvt.stoneportal.util.Messages;
import dev.adenvt.stoneportal.util.SignStyler;
import dev.adenvt.stoneportal.wand.PortalWand;
import org.bukkit.Bukkit;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

public final class StonePortalPlugin extends JavaPlugin {

    private PluginConfig config;
    private Messages messages;
    private PortalRegistry registry;
    private PortalActivator activator;
    private PortalManager manager;
    private PortalTraveler traveler;
    private VanillaPortalLinker vanillaLinks;
    private SignStyler styler;
    private PortalWand wand;
    private BukkitTask revalidateTask;

    @Override
    public void onEnable() {
        saveDefaultConfig();

        messages = new Messages(this);
        messages.load();
        config = PluginConfig.load(getConfig(), getLogger());

        registry = new PortalRegistry(this);
        registry.load();

        activator = new PortalActivator(config);
        styler = new SignStyler(config);
        wand = new PortalWand(this);
        manager = new PortalManager(this, registry, activator, messages, styler, config);
        traveler = new PortalTraveler(this, registry, messages, config);
        vanillaLinks = new VanillaPortalLinker(this);
        resolveProviders();

        PluginManager plugins = getServer().getPluginManager();
        plugins.registerEvents(new SignListener(this), this);
        plugins.registerEvents(new BlockListener(this), this);
        plugins.registerEvents(new PlayerListener(this), this);
        plugins.registerEvents(new WandListener(this), this);
        plugins.registerEvents(new WorldListener(this), this);

        StonePortalCommand command = new StonePortalCommand(this);
        PluginCommand pluginCommand = getCommand("stoneportal");
        if (pluginCommand != null) {
            pluginCommand.setExecutor(command);
            pluginCommand.setTabCompleter(command);
        }

        scheduleRevalidation();
        manager.revalidateAll();
        getLogger().info("StonePortal enabled with " + registry.all().size() + " portal(s).");
    }

    @Override
    public void onDisable() {
        if (revalidateTask != null) {
            revalidateTask.cancel();
            revalidateTask = null;
        }
        if (registry != null) {
            registry.save();
        }
    }

    public void reloadAll() {
        reloadConfig();
        messages.load();
        config = PluginConfig.load(getConfig(), getLogger());
        activator.applyConfig(config);
        styler.applyConfig(config);
        manager.applyConfig(config);
        traveler.applyConfig(config);
        resolveProviders();

        if (revalidateTask != null) {
            revalidateTask.cancel();
        }
        scheduleRevalidation();
        manager.revalidateAll();
    }

    /**
     * Phase 2 swap point: only the two provider objects change, nothing else in the
     * plugin needs to know which implementation is active.
     */
    private void resolveProviders() {
        PortalAccessPolicy accessPolicy = new PermissionAccessPolicy(config);
        TravelCostProvider costProvider = new NoCostProvider();

        if (!"permissions".equalsIgnoreCase(config.accessProvider())) {
            getLogger()
                    .warning("Unknown access.provider '" + config.accessProvider() + "', falling back to permissions.");
        }
        if (!"none".equalsIgnoreCase(config.economyProvider())) {
            getLogger()
                    .warning("Unknown economy.provider '" + config.economyProvider()
                            + "', travel stays free until the Vault provider is implemented.");
        }
        traveler.setProviders(accessPolicy, costProvider);
    }

    private void scheduleRevalidation() {
        long interval = config.revalidateIntervalTicks();
        revalidateTask = Bukkit.getScheduler().runTaskTimer(this, () -> manager.revalidateAll(), interval, interval);
    }

    public PluginConfig config() {
        return config;
    }

    public Messages messages() {
        return messages;
    }

    public PortalRegistry registry() {
        return registry;
    }

    public PortalManager manager() {
        return manager;
    }

    public PortalTraveler traveler() {
        return traveler;
    }

    public VanillaPortalLinker vanillaLinks() {
        return vanillaLinks;
    }

    public SignStyler styler() {
        return styler;
    }

    public PortalWand wand() {
        return wand;
    }
}
