package com.chaossmp.welcome;

import org.bukkit.plugin.java.JavaPlugin;

public class ChaosWelcomePlugin extends JavaPlugin {

    private WelcomeMenu welcomeMenu;

    @Override
    public void onEnable() {
        this.welcomeMenu = new WelcomeMenu(this);

        if (getCommand("welcomemenu") != null) {
            getCommand("welcomemenu").setExecutor(welcomeMenu);
        }

        getServer().getPluginManager().registerEvents(welcomeMenu, this);
        getLogger().info("ChaosWelcome запущен!");
    }

    @Override
    public void onDisable() {
        getLogger().info("ChaosWelcome остановлен.");
    }

    public WelcomeMenu getWelcomeMenu() {
        return welcomeMenu;
    }
}
