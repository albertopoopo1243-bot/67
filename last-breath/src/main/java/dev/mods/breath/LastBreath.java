package dev.mods.breath;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundClientCommandPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public class LastBreath implements ModInitializer {
    private static final int GHOST_TICKS = 60;       // 3 seconds
    private static final double MAX_DISTANCE = 24.0; // blocks from where you died
    private static final String TAG = "last_breath_";

    private record Spot(ServerLevel level, Vec3 pos, float yRot, float xRot) {
        static Spot of(ServerPlayer player) {
            return new Spot(player.level(), player.position(), player.getYRot(), player.getXRot());
        }

        void send(ServerPlayer player) {
            player.teleportTo(level, pos.x, pos.y, pos.z, Set.of(), yRot, xRot, true);
        }
    }

    private static final class Ghost {
        final Spot death;
        final Spot home;
        final GameType mode;
        int ticks = GHOST_TICKS;

        Ghost(Spot death, Spot home, GameType mode) {
            this.death = death;
            this.home = home;
            this.mode = mode;
        }
    }

    private final Map<UUID, Spot> deaths = new HashMap<>();
    private final Set<UUID> needRespawn = new HashSet<>();
    private final Set<UUID> needGhost = new HashSet<>();
    private final Map<UUID, Ghost> ghosts = new HashMap<>();

    @Override
    public void onInitialize() {
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (!(entity instanceof ServerPlayer player)) return;
            if (player.level().getServer().isHardcore()) return;
            deaths.put(player.getUUID(), Spot.of(player));
            needRespawn.add(player.getUUID());
        });

        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
            if (!alive && deaths.containsKey(newPlayer.getUUID())) {
                needRespawn.remove(newPlayer.getUUID());
                needGhost.add(newPlayer.getUUID());
            }
        });

        ServerTickEvents.END_SERVER_TICK.register(this::tick);

        // Quitting mid-ghost must not leave you stuck in spectator.
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            UUID id = handler.player.getUUID();
            Ghost ghost = ghosts.remove(id);
            if (ghost != null) end(handler.player, ghost);
            deaths.remove(id);
            needRespawn.remove(id);
            needGhost.remove(id);
        });

        // Backup for a crash mid-ghost: the tag is saved with the player.
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            for (GameType mode : GameType.values()) {
                if (handler.player.removeTag(TAG + mode.getName())) handler.player.setGameMode(mode);
            }
        });
    }

    private void tick(MinecraftServer server) {
        // Press "Respawn" for the player, one tick after death.
        for (UUID id : Set.copyOf(needRespawn)) {
            needRespawn.remove(id);
            ServerPlayer player = server.getPlayerList().getPlayer(id);
            if (player != null && player.isDeadOrDying()) {
                player.connection.handleClientCommand(new ServerboundClientCommandPacket(
                        ServerboundClientCommandPacket.Action.PERFORM_RESPAWN));
            }
        }

        for (UUID id : Set.copyOf(needGhost)) {
            needGhost.remove(id);
            ServerPlayer player = server.getPlayerList().getPlayer(id);
            Spot death = deaths.remove(id);
            if (player == null || death == null) continue;
            GameType mode = player.gameMode.getGameModeForPlayer();
            if (mode == GameType.SPECTATOR) continue;

            // Don't start underneath the world after a void death.
            double y = Math.max(death.pos.y, death.level.getMinY() + 1);
            Spot start = new Spot(death.level, new Vec3(death.pos.x, y, death.pos.z), death.yRot, death.xRot);
            ghosts.put(id, new Ghost(start, Spot.of(player), mode));
            player.addTag(TAG + mode.getName());
            player.setGameMode(GameType.SPECTATOR);
            start.send(player);
        }

        for (UUID id : Set.copyOf(ghosts.keySet())) {
            Ghost ghost = ghosts.get(id);
            ServerPlayer player = server.getPlayerList().getPlayer(id);
            if (player == null) {
                ghosts.remove(id);
                continue;
            }
            if (--ghost.ticks <= 0) {
                ghosts.remove(id);
                end(player, ghost);
                player.sendOverlayMessage(Component.literal("You have passed on."));
                continue;
            }
            if (player.level() != ghost.death.level
                    || player.position().distanceTo(ghost.death.pos) > MAX_DISTANCE) {
                ghost.death.send(player);
            }
            if (ghost.ticks % 2 == 0) {
                int filled = (ghost.ticks * 20 + GHOST_TICKS - 1) / GHOST_TICKS;
                String bar = "|".repeat(filled) + ".".repeat(20 - filled);
                String time = String.format("%.1f", ghost.ticks / 20.0);
                player.sendOverlayMessage(Component.literal("Last breath " + time + "s  [" + bar + "]"));
            }
        }
    }

    private static void end(ServerPlayer player, Ghost ghost) {
        ghost.home.send(player);
        player.setGameMode(ghost.mode);
        player.removeTag(TAG + ghost.mode.getName());
    }
}
