package krabgor.boomfist;

import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

public class Commands {

    public static void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
            dispatcher.register(CommandManager.literal("boomfist")
                .then(CommandManager.literal("disable").executes(ctx -> {
                    ServerCommandSource src = ctx.getSource();
                    ServerPlayerEntity player = src.getPlayer();
                    if (player == null) {
                        src.sendError(Text.literal("Only players can use this command."));
                        return 0;
                    }
                    BOOMFIST.disabledPlayers.add(player.getUuid());
                    src.sendFeedback(() -> Text.literal("BoomFist disabled for you."), false);
                    return 1;
                }))
                .then(CommandManager.literal("enable").executes(ctx -> {
                    ServerCommandSource src = ctx.getSource();
                    ServerPlayerEntity player = src.getPlayer();
                    if (player == null) {
                        src.sendError(Text.literal("Only players can use this command."));
                        return 0;
                    }
                    BOOMFIST.disabledPlayers.remove(player.getUuid());
                    src.sendFeedback(() -> Text.literal("BoomFist enabled for you."), false);
                    return 1;
                }))
            );
        });
    }
}