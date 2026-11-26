package com.says.modernwarfare.command;

import com.says.modernwarfare.ModernWarfarePlugin;
import com.says.modernwarfare.util.Scheduler;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * /mw 命令。give 方便管理员测试，普通玩家玩法不需要命令。
 */
public final class MwCommand implements CommandExecutor, TabCompleter {

    private final ModernWarfarePlugin plugin;

    public MwCommand(ModernWarfarePlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0 || args[0].equalsIgnoreCase("help")) {
            help(sender, label);
            return true;
        }

        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "info" -> {
                info(sender);
                return true;
            }
            case "reload" -> {
                if (!sender.hasPermission("modernwarfare.admin")) {
                    sender.sendMessage("§c你没有权限。");
                    return true;
                }
                plugin.reload();
                sender.sendMessage("§aRan的枪械插件配置已重载。");
                sender.sendMessage("§7合成台数量: §f" + plugin.stationStore().size());
                return true;
            }
            case "give" -> {
                return give(sender, args);
            }
            default -> {
                help(sender, label);
                return true;
            }
        }
    }

    private void info(CommandSender sender) {
        sender.sendMessage("§8§m----------§r §6Ran的枪械插件 §8§m----------");
        sender.sendMessage("§7平台: §f" + (Scheduler.isFolia() ? "Folia" : "Paper"));
        sender.sendMessage("§7服务端: §f" + Bukkit.getVersion());
        sender.sendMessage("§7版本: §f" + plugin.getPluginMeta().getVersion());
        sender.sendMessage("§7合成台: §f" + plugin.stationStore().size() + " 台");
        sender.sendMessage("§7手枪: §f弹夹 " + plugin.settings().magazineSize()
                + " · 伤害 " + plugin.settings().damage()
                + " · 射程 " + plugin.settings().range() + " 格 · 换弹 "
                + String.format(java.util.Locale.ROOT, "%.1f", plugin.settings().reloadTimeMs() / 1000.0D) + " 秒");
        sender.sendMessage("§7冲锋枪: §f弹夹 " + plugin.settings().smgMagazineSize()
                + " · 伤害 " + plugin.settings().smgDamage()
                + " · 射程 " + plugin.settings().smgRange() + " 格 · 射速 "
                + plugin.settings().smgFireRateRpm() + " 发/分 · 换弹 "
                + String.format(java.util.Locale.ROOT, "%.1f", plugin.settings().smgReloadTimeMs() / 1000.0D) + " 秒");
        sender.sendMessage("§7步枪: §f弹夹 " + plugin.settings().rifleMagazineSize()
                + " · 伤害 " + plugin.settings().rifleDamage()
                + " · 射程 " + plugin.settings().rifleRange() + " 格 · 射速 "
                + plugin.settings().rifleFireRateRpm() + " 发/分 · 换弹 "
                + String.format(java.util.Locale.ROOT, "%.1f", plugin.settings().rifleReloadTimeMs() / 1000.0D) + " 秒");
        sender.sendMessage("§7狙击枪: §f弹夹 " + plugin.settings().sniperMagazineSize()
                + " · 伤害 " + plugin.settings().sniperDamage()
                + " · 射程 " + plugin.settings().sniperRange() + " 格 · 换弹 "
                + String.format(java.util.Locale.ROOT, "%.1f", plugin.settings().sniperReloadTimeMs() / 1000.0D)
                + " 秒 · §d潜行开镜");
        sender.sendMessage("§7霰弹枪: §f弹夹 " + plugin.settings().shotgunMagazineSize()
                + " · 单丸伤害 " + plugin.settings().shotgunDamage()
                + " · " + plugin.settings().shotgunPellets() + " 弹丸 · 射程 "
                + plugin.settings().shotgunRange() + " 格 · 逐颗装填 "
                + String.format(java.util.Locale.ROOT, "%.1f", plugin.settings().shotgunShellLoadTimeMs() / 1000.0D)
                + " 秒/颗（自动到满）");
        sender.sendMessage("§7手枪配方: §f铁锭 ×" + plugin.settings().recipeIron()
                + " + 荧石粉 ×" + plugin.settings().recipeGlowstone()
                + " + 红石 ×" + plugin.settings().recipeRedstone());
        sender.sendMessage("§7冲锋枪配方: §f铁锭 ×" + plugin.settings().smgRecipeIron()
                + " + 橡木木板 ×" + plugin.settings().smgRecipeOak()
                + " + 荧石粉 ×" + plugin.settings().smgRecipeGlowstone()
                + " + 红石 ×" + plugin.settings().smgRecipeRedstone()
                + " + 青金石 ×" + plugin.settings().smgRecipeLapis());
        sender.sendMessage("§7步枪配方: §f铁块 ×" + plugin.settings().rifleRecipeIronBlock()
                + " + 铁锭 ×" + plugin.settings().rifleRecipeIron()
                + " + 橡木原木 ×" + plugin.settings().rifleRecipeOakLog()
                + " + 青金石 ×" + plugin.settings().rifleRecipeLapis()
                + " + 红石 ×" + plugin.settings().rifleRecipeRedstone());
        sender.sendMessage("§7狙击枪配方: §f铁锭 ×" + plugin.settings().sniperRecipeIron()
                + " + 橡木木板 ×" + plugin.settings().sniperRecipeOak()
                + " + 望远镜 ×" + plugin.settings().sniperRecipeSpyglass()
                + " + 红石 ×" + plugin.settings().sniperRecipeRedstone()
                + " + 金锭 ×" + plugin.settings().sniperRecipeGold()
                + " + 钻石 ×" + plugin.settings().sniperRecipeDiamond());
        sender.sendMessage("§7霰弹枪配方: §f铁锭 ×" + plugin.settings().shotgunRecipeIron()
                + " + 橡木原木 ×" + plugin.settings().shotgunRecipeOakLog()
                + " + 烈焰棒 ×" + plugin.settings().shotgunRecipeBlazeRod()
                + " + 金块 ×" + plugin.settings().shotgunRecipeGoldBlock());
        sender.sendMessage("§7子弹配方: §f铜锭 ×" + plugin.settings().recipeCopper()
                + " + 火药 ×" + plugin.settings().recipeGunpowder()
                + " → " + plugin.settings().bulletYield() + " 发");
        sender.sendMessage("§7工作台: §a可正常使用 §7（顶面放橡木压力板制作合成台）");
        sender.sendMessage("§7合成成品: §a自动放入背包");
    }

    private boolean give(CommandSender sender, String[] args) {
        if (!sender.hasPermission("modernwarfare.give")) {
            sender.sendMessage("§c你没有权限。");
            return true;
        }

        Player target = sender instanceof Player player ? player : null;
        String kind;
        int amount = 1;
        int index = 1;

        if (args.length > 1) {
            Player possible = Bukkit.getPlayerExact(args[1]);
            if (possible != null) {
                target = possible;
                index = 2;
            }
        }
        if (args.length <= index) {
            sender.sendMessage("§e用法: §f/mw give <gun|smg|rifle|sniper|shotgun|ammo> [数量]");
            sender.sendMessage("§e或: §f/mw give <玩家> <gun|smg|rifle|sniper|shotgun|ammo> [数量]");
            return true;
        }

        kind = args[index].toLowerCase(Locale.ROOT);
        if (args.length > index + 1) {
            try {
                amount = Integer.parseInt(args[index + 1]);
            } catch (NumberFormatException ex) {
                sender.sendMessage("§c数量必须是数字。");
                return true;
            }
        }

        if (target == null) {
            sender.sendMessage("§c控制台请指定在线玩家: /mw give <玩家> <gun|smg|rifle|sniper|shotgun|ammo> [数量]");
            return true;
        }
        if (!kind.equals("gun") && !kind.equals("smg") && !kind.equals("rifle") && !kind.equals("sniper")
                && !kind.equals("shotgun") && !kind.equals("ammo")) {
            sender.sendMessage("§c未知物品类型，只能是 gun、smg、rifle、sniper、shotgun 或 ammo。");
            return true;
        }

        final Player receiver = target;
        final String finalKind = kind;
        final int finalAmount = Math.max(1, Math.min(2304, amount));
        Scheduler.player(plugin, receiver, () -> {
            if (!receiver.isOnline()) {
                return;
            }
            if (finalKind.equals("gun")) {
                giveOrDrop(receiver, plugin.items().pistol());
                receiver.sendMessage(plugin.settings().prefix() + "§a已获得 §c手枪§a。");
            } else if (finalKind.equals("smg")) {
                giveOrDrop(receiver, plugin.items().smg());
                receiver.sendMessage(plugin.settings().prefix() + "§a已获得 §b冲锋枪§a。");
            } else if (finalKind.equals("rifle")) {
                giveOrDrop(receiver, plugin.items().rifle());
                receiver.sendMessage(plugin.settings().prefix() + "§a已获得 §2步枪§a。");
            } else if (finalKind.equals("sniper")) {
                giveOrDrop(receiver, plugin.items().sniper());
                receiver.sendMessage(plugin.settings().prefix() + "§a已获得 §d狙击枪§a。");
            } else if (finalKind.equals("shotgun")) {
                giveOrDrop(receiver, plugin.items().shotgun());
                receiver.sendMessage(plugin.settings().prefix() + "§a已获得 §6霰弹枪§a。");
            } else {
                int remaining = finalAmount;
                while (remaining > 0) {
                    int stack = Math.min(64, remaining);
                    giveOrDrop(receiver, plugin.items().bullets(stack));
                    remaining -= stack;
                }
                receiver.sendMessage(plugin.settings().prefix() + "§a已获得 §e" + finalAmount + " §a发子弹。");
            }
            receiver.playSound(receiver.getLocation(), org.bukkit.Sound.ENTITY_ITEM_PICKUP, 0.8F, 1.3F);

            if (sender instanceof Player playerSender && !playerSender.equals(receiver)) {
                Scheduler.player(plugin, playerSender, () -> playerSender.sendMessage(
                        "§a已给予 §f" + receiver.getName() + " §a" + finalKind + " ×" + finalAmount
                ));
            }
        });
        return true;
    }

    private static void giveOrDrop(Player player, ItemStack stack) {
        Map<Integer, ItemStack> leftovers = player.getInventory().addItem(stack);
        for (ItemStack leftover : leftovers.values()) {
            player.getWorld().dropItemNaturally(player.getLocation(), leftover);
        }
    }

    private void help(CommandSender sender, String label) {
        sender.sendMessage("§8§m----------§r §6Ran的枪械插件 §8§m----------");
        sender.sendMessage("§e/" + label + " help §8- §7帮助");
        sender.sendMessage("§e/" + label + " info §8- §7运行状态");
        sender.sendMessage("§e/" + label + " reload §8- §7重载配置");
        sender.sendMessage("§e/" + label + " give <gun|smg|rifle|sniper|shotgun|ammo> [数量] §8- §7给自己测试物品");
        sender.sendMessage("§e/" + label + " give <玩家> <gun|smg|rifle|sniper|shotgun|ammo> [数量] §8- §7给其他玩家");
        sender.sendMessage("§7合成台: 工作台顶面放橡木压力板；右键打开，点配方卡选择，左键提交材料，绿羊毛合成。");
        sender.sendMessage("§7成品: 点击合成后自动放入背包。");
        sender.sendMessage("§7枪械: 手枪左键开火/右键换弹；冲锋枪右键连射、潜行时左键连发、潜行+右键换弹；狙击枪左键单发、右键长按开镜/松开开火、潜行+右键换弹。");
        sender.sendMessage("§7左键实体: 枪械会取消近战并开枪。");
        sender.sendMessage("§7冲锋枪: 右键开火，潜行+右键换弹；左键连发保留。");
        sender.sendMessage("§7狙击镜: 右键长按打开真实望远镜视角；装资源包可显示自定义蓝框/遮罩。");
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> result = new ArrayList<>();
        if (args.length == 1) {
            for (String option : List.of("help", "info", "give", "reload")) {
                if (option.startsWith(args[0].toLowerCase(Locale.ROOT))) {
                    result.add(option);
                }
            }
            return result;
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("give")) {
            for (Player player : Bukkit.getOnlinePlayers()) {
                if (player.getName().toLowerCase(Locale.ROOT).startsWith(args[1].toLowerCase(Locale.ROOT))) {
                    result.add(player.getName());
                }
            }
            if ("gun".startsWith(args[1].toLowerCase(Locale.ROOT))) {
                result.add("gun");
            }
            if ("smg".startsWith(args[1].toLowerCase(Locale.ROOT))) {
                result.add("smg");
            }
            if ("rifle".startsWith(args[1].toLowerCase(Locale.ROOT))) {
                result.add("rifle");
            }
            if ("sniper".startsWith(args[1].toLowerCase(Locale.ROOT))) {
                result.add("sniper");
            }
            if ("shotgun".startsWith(args[1].toLowerCase(Locale.ROOT))) {
                result.add("shotgun");
            }
            if ("ammo".startsWith(args[1].toLowerCase(Locale.ROOT))) {
                result.add("ammo");
            }
            return result;
        }
        if (args.length == 3 && args[0].equalsIgnoreCase("give")) {
            if (Bukkit.getPlayerExact(args[1]) != null) {
                if ("gun".startsWith(args[2].toLowerCase(Locale.ROOT))) {
                    result.add("gun");
                }
                if ("smg".startsWith(args[2].toLowerCase(Locale.ROOT))) {
                    result.add("smg");
                }
                if ("rifle".startsWith(args[2].toLowerCase(Locale.ROOT))) {
                    result.add("rifle");
                }
                if ("sniper".startsWith(args[2].toLowerCase(Locale.ROOT))) {
                    result.add("sniper");
                }
                if ("shotgun".startsWith(args[2].toLowerCase(Locale.ROOT))) {
                    result.add("shotgun");
                }
                if ("ammo".startsWith(args[2].toLowerCase(Locale.ROOT))) {
                    result.add("ammo");
                }
            } else if (args[1].equalsIgnoreCase("ammo")) {
                for (String amount : List.of("8", "16", "32", "64")) {
                    if (amount.startsWith(args[2])) {
                        result.add(amount);
                    }
                }
            }
            return result;
        }
        if (args.length == 4 && args[0].equalsIgnoreCase("give")
                && (args[2].equalsIgnoreCase("gun") || args[2].equalsIgnoreCase("smg")
                || args[2].equalsIgnoreCase("rifle") || args[2].equalsIgnoreCase("sniper")
                || args[2].equalsIgnoreCase("shotgun") || args[2].equalsIgnoreCase("ammo"))) {
            for (String amount : List.of("8", "16", "32", "64")) {
                if (amount.startsWith(args[3])) {
                    result.add(amount);
                }
            }
        }
        return result;
    }
}
