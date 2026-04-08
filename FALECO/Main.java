package me.falafel.economy;

import net.milkbowl.vault.economy.Economy;
import org.bukkit.*;
import org.bukkit.command.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.*;

public class Main extends JavaPlugin implements Listener, CommandExecutor {

    private static Economy econ;

    private Map<UUID, List<ItemStack>> auction = new HashMap<>();
    private Map<UUID, List<String>> orders = new HashMap<>();

    @Override
    public void onEnable() {
        if (!setupEconomy()) {
            getLogger().severe("Vault not found! DISABLING...");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        getServer().getPluginManager().registerEvents(this, this);

        for (String cmd : Arrays.asList("bal","pay","baltop","shop","ah","order")) {
            Objects.requireNonNull(getCommand(cmd)).setExecutor(this);
        }
    }

    private boolean setupEconomy() {
        RegisteredServiceProvider<Economy> rsp =
                getServer().getServicesManager().getRegistration(Economy.class);
        if (rsp == null) return false;
        econ = rsp.getProvider();
        return econ != null;
    }

    // ================= COMMANDS =================

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {

        if (!(sender instanceof Player)) return true;
        Player p = (Player) sender;

        switch (cmd.getName().toLowerCase()) {

            case "bal":
                p.sendMessage("§aBalance: §e" + econ.getBalance(p));
                break;

            case "pay":
                if (args.length < 2) {
                    p.sendMessage("§cUsage: /pay <player> <amount>");
                    return true;
                }

                Player target = Bukkit.getPlayer(args[0]);

                double amount;
                try {
                    amount = Double.parseDouble(args[1]);
                } catch (Exception e) {
                    p.sendMessage("§cInvalid number!");
                    return true;
                }

                if (target == null) {
                    p.sendMessage("§cPlayer not found!");
                    return true;
                }

                if (amount <= 0) {
                    p.sendMessage("§cInvalid amount!");
                    return true;
                }

                if (econ.getBalance(p) >= amount) {
                    econ.withdrawPlayer(p, amount);
                    econ.depositPlayer(target, amount);

                    p.sendMessage("§aPaid $" + amount);
                    target.sendMessage("§aYou received $" + amount);
                } else {
                    p.sendMessage("§cNot enough money!");
                }
                break;

            case "baltop":
                List<Player> players = new ArrayList<>(Bukkit.getOnlinePlayers());
                players.sort((a,b) -> Double.compare(econ.getBalance(b), econ.getBalance(a)));

                p.sendMessage("§6=== Baltop ===");
                int i = 1;
                for (Player pl : players) {
                    p.sendMessage("§e" + i + ". " + pl.getName() + " §7- $" + econ.getBalance(pl));
                    i++;
                    if (i > 10) break;
                }
                break;

            case "shop":
                openShop(p);
                break;

            case "ah":
                openAH(p);
                break;

            case "order":
                if (args.length < 2) {
                    p.sendMessage("§cUsage: /order <item> <price>");
                    return true;
                }

                orders.putIfAbsent(p.getUniqueId(), new ArrayList<>());
                orders.get(p.getUniqueId()).add(args[0] + ":" + args[1]);

                p.sendMessage("§aOrder created!");
                break;
        }

        return true;
    }

    // ================= SHOP =================

    public void openShop(Player p) {
        Inventory inv = Bukkit.createInventory(null, 9, "Shop");

        inv.setItem(3, createItem(Material.TOTEM_OF_UNDYING, "§aTotem - $1000"));
        inv.setItem(5, createItem(Material.ENDER_CHEST, "§bEnder Chest - $2000"));

        p.openInventory(inv);
    }

    // ================= AH =================

    public void openAH(Player p) {
        Inventory inv = Bukkit.createInventory(null, 27, "Auction House");

        List<ItemStack> items = new ArrayList<>();
        auction.values().forEach(items::addAll);

        for (int i = 0; i < items.size() && i < 27; i++) {
            inv.setItem(i, items.get(i));
        }

        p.openInventory(inv);
    }

    // ================= EVENTS =================

    @EventHandler
    public void onClick(InventoryClickEvent e) {

        if (!(e.getWhoClicked() instanceof Player)) return;

        Player p = (Player) e.getWhoClicked();
        String title = e.getView().getTitle();

        if (title.equals("Shop")) {
            e.setCancelled(true);

            ItemStack item = e.getCurrentItem();
            if (item == null || item.getType() == Material.AIR) return;

            if (item.getType() == Material.TOTEM_OF_UNDYING) {
                if (econ.getBalance(p) >= 1000) {
                    econ.withdrawPlayer(p, 1000);
                    p.getInventory().addItem(new ItemStack(Material.TOTEM_OF_UNDYING));
                    p.sendMessage("§aBought Totem!");
                } else {
                    p.sendMessage("§cNot enough money!");
                }
            }

            if (item.getType() == Material.ENDER_CHEST) {
                if (econ.getBalance(p) >= 2000) {
                    econ.withdrawPlayer(p, 2000);
                    p.getInventory().addItem(new ItemStack(Material.ENDER_CHEST));
                    p.sendMessage("§aBought Ender Chest!");
                } else {
                    p.sendMessage("§cNot enough money!");
                }
            }
        }

        if (title.equals("Auction House")) {
            e.setCancelled(true);

            ItemStack item = e.getCurrentItem();
            if (item == null || item.getType() == Material.AIR) return;

            if (econ.getBalance(p) >= 500) {
                econ.withdrawPlayer(p, 500);
                p.getInventory().addItem(item.clone());
                p.sendMessage("§aBought from AH!");
            } else {
                p.sendMessage("§cNot enough money!");
            }
        }
    }

    // ================= UTIL =================

    public ItemStack createItem(Material mat, String name) {
        ItemStack item = new ItemStack(mat);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(name);
            item.setItemMeta(meta);
        }
        return item;
    }
}