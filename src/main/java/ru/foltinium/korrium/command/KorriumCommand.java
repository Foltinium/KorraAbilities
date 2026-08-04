package ru.foltinium.korrium.command;

import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.jspecify.annotations.NonNull;
import ru.foltinium.korrium.config.ConfigManager;

public class KorriumCommand implements CommandExecutor {
    @Override
    public boolean onCommand(@NonNull CommandSender sender, @NonNull Command command, @NonNull String label, String[] args) {
        if (args.length > 0 && args[0].equalsIgnoreCase("reload")) {
            if (sender.hasPermission("korrium.command.reload") || sender.isOp()) {
                ConfigManager.reload();
                sender.sendMessage("§a[Korrium] Configuration successfully reloaded!");
            } else {
                sender.sendMessage("§cYou do not have permission to use this command.");
            }
            return true;
        }

        sender.sendMessage("§eUsage: /korrium reload");
        return true;
    }
}
