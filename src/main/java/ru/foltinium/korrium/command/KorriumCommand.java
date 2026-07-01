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
                sender.sendMessage("§a[Korrium] Конфигурация успешно перезагружена!");
            } else {
                sender.sendMessage("§cУ вас нет прав для использования этой команды.");
            }
            return true;
        }

        sender.sendMessage("§eИспользование: /korrium reload");
        return true;
    }
}
