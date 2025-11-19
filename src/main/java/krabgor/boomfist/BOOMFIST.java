package krabgor.boomfist;

import net.fabricmc.api.ModInitializer;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.World;
import java.lang.Object;
import java.lang.Enum;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.world.World.ExplosionSourceType;
import net.minecraft.world.explosion.ExplosionBehavior;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.Box;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class BOOMFIST implements ModInitializer {
	public static final String MOD_ID = "boomfist";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	private static final long COOLDOWN_NANOS = 5_000_000L; // 5 ms
	private static final Map<UUID, Long> lastActivation = new ConcurrentHashMap<>();
	private static final Set<UUID> disabledPlayers = ConcurrentHashMap.newKeySet();

	@Override
	public void onInitialize() {
		// Register commands to enable/disable boomfist per-player
		net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
			dispatcher.register(net.minecraft.server.command.CommandManager.literal("boomfist")
				.requires(source -> source.hasPermissionLevel(2))
				.then(net.minecraft.server.command.CommandManager.literal("disable")
					.then(net.minecraft.server.command.CommandManager.argument("target", net.minecraft.command.argument.EntityArgumentType.player())
						.executes(ctx -> {
							net.minecraft.server.network.ServerPlayerEntity target = net.minecraft.command.argument.EntityArgumentType.getPlayer(ctx, "target");
							disabledPlayers.add(target.getUuid());
							//ctx.getSource().sendFeedback(net.minecraft.text.Text.literal("Disabled boomfist for " + target.getName().getString()), true);
							LOGGER.info("Disabled boomfist for {}", target.getName().getString());
							return 1;
						})
					)
				)
				.then(net.minecraft.server.command.CommandManager.literal("enable")
					.then(net.minecraft.server.command.CommandManager.argument("target", net.minecraft.command.argument.EntityArgumentType.player())
						.executes(ctx -> {
							net.minecraft.server.network.ServerPlayerEntity target = net.minecraft.command.argument.EntityArgumentType.getPlayer(ctx, "target");
							disabledPlayers.remove(target.getUuid());
							//ctx.getSource().sendFeedback(net.minecraft.text.Text.literal("Enabled boomfist for " + target.getName().getString()), true);
							LOGGER.info("Enabled boomfist for {}", target.getName().getString());
							return 1;
						})
					)
				)
			);
		});

		AttackBlockCallback.EVENT.register((PlayerEntity player, World world, Hand hand, BlockPos pos, Direction direction) -> {
			if (!world.isClient()) {
				// If this player has the effect disabled, ignore
				if (disabledPlayers.contains(player.getUuid()))
					return ActionResult.PASS;
				long now = System.nanoTime();
				UUID playerId = player.getUuid();
				Long last = lastActivation.get(playerId);

				if (last != null) {
					//LOGGER.info("{} {} {}", now, last, (now - last));
					if (now - last < COOLDOWN_NANOS)
						return ActionResult.PASS;
				}

				lastActivation.put(playerId, now);
				double x = pos.getX() + 0.5;
				double y = pos.getY() + 0.5;
				double z = pos.getZ() + 0.5;
				world.createExplosion(player, x, y, z, 4.0f, (ExplosionSourceType.TNT));
				LOGGER.info("Boom at {} {} {} by {}", x, y, z, player.getName().getString());

				float extraDamage = 9.0f;
				double knockbackMultiplier = 3d; 
				float power = 5.0f;
				double radius = power * 2.0;
				Box box = new Box(x - radius, y - radius, z - radius, x + radius, y + radius, z + radius);
				List<LivingEntity> entities = world.getEntitiesByClass(LivingEntity.class, box, (e) -> true);
				if (!entities.isEmpty() && world instanceof ServerWorld) {
					ServerWorld serverWorld = (ServerWorld) world;
					for (LivingEntity e : entities) {
						double dx = e.getX() - x;
						double dy = e.getY() - y;
						double dz = e.getZ() - z;
						double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);
						if (dist == 0) dist = 0.001;
						double nx = dx / dist;
						double nz = dz / dist;
						DamageSource ds = serverWorld.getDamageSources().explosion(null, null);
						e.damage(serverWorld, ds, extraDamage);
						e.addVelocity(nx * knockbackMultiplier, 0.25D * knockbackMultiplier, nz * knockbackMultiplier);
					}
				}
			}
			return ActionResult.PASS;
		});

		LOGGER.info("Hello Fabric world!");
	}
}