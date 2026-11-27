package com.says.modernwarfare.weapon;

import com.says.modernwarfare.ModernWarfarePlugin;
import com.says.modernwarfare.config.Settings;
import com.says.modernwarfare.item.ItemFactory;
import com.says.modernwarfare.util.Scheduler;
import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import org.bukkit.FluidCollisionMode;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.World;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 枪械的射击、射线命中、换弹与弹药扣除。
 *
 * <p>手枪左键单发；冲锋枪按住左键时由玩家区域线程上的固定频率任务持续开火。
 * 使用 hitscan（瞬间射线）而不是生成投掷物实体，避免弹道实体跨区域调度。</p>
 */
public final class GunService {

    private final ModernWarfarePlugin plugin;
    private final Map<UUID, Long> lastFire = new ConcurrentHashMap<>();
    private final Map<UUID, GunType> reloading = new ConcurrentHashMap<>();
    private final java.util.Set<UUID> applyingGunDamage = ConcurrentHashMap.newKeySet();
    private static final long RELOAD_BLOCKED_MESSAGE_MS = 800L;

    private final Map<UUID, Long> reloadEnds = new ConcurrentHashMap<>();
    private final Map<UUID, Long> reloadBlockedUntil = new ConcurrentHashMap<>();
    private final Map<UUID, ScheduledTask> reloadCountdowns = new ConcurrentHashMap<>();
    private final Map<UUID, ShotgunReloadState> shotgunReloads = new ConcurrentHashMap<>();
    private final SmgFireController smgController;

    public GunService(ModernWarfarePlugin plugin) {
        this.plugin = plugin;
        this.smgController = new SmgFireController(plugin, this::fireAutoShot);
    }

    /**
     * 左键按下。手枪走单发冷却；冲锋枪开火并启动持续射击任务。
     */
    public void leftClick(Player player) {
        if (player.getGameMode() == GameMode.SPECTATOR) {
            return;
        }
        ItemStack held = player.getInventory().getItemInMainHand();
        ItemFactory items = plugin.items();
        GunType type = items.gunType(held);
        if (type == null) {
            return;
        }
        if (reloading.containsKey(player.getUniqueId())) {
            if (type == GunType.SHOTGUN && shotgunReloads.containsKey(player.getUniqueId())) {
                // 霰弹枪：开火立即终止逐颗装填，然后照常打出这一发。
                cancelShotgunReload(player);
            } else {
                reloadBlockedUntil.put(player.getUniqueId(),
                        System.currentTimeMillis() + RELOAD_BLOCKED_MESSAGE_MS);
                player.sendActionBar("§e正在换弹，无法开枪");
                return;
            }
        }

        if (type.automatic()) {
            smgController.press(player);
            return;
        }

        long now = System.currentTimeMillis();
        long cooldown = Math.max(0L, type.fireIntervalMs(plugin.settings()));
        Long previous = lastFire.get(player.getUniqueId());
        if (previous != null && now - previous < cooldown) {
            return;
        }
        lastFire.put(player.getUniqueId(), now);
        fireOnce(player, type);
    }

    /**
     * 冲锋枪右键单发。不启动左键全自动状态机。
     */
    public void rightClick(Player player) {
        if (player.getGameMode() == GameMode.SPECTATOR) {
            return;
        }
        ItemStack held = player.getInventory().getItemInMainHand();
        ItemFactory items = plugin.items();
        GunType type = items.gunType(held);
        if (type != GunType.SMG) {
            return;
        }
        if (reloading.containsKey(player.getUniqueId())) {
            reloadBlockedUntil.put(player.getUniqueId(),
                    System.currentTimeMillis() + RELOAD_BLOCKED_MESSAGE_MS);
            player.sendActionBar("§e正在换弹，无法开枪");
            return;
        }

        smgController.stop(player);
        long now = System.currentTimeMillis();
        long cooldown = Math.max(0L, type.fireIntervalMs(plugin.settings()));
        Long previous = lastFire.get(player.getUniqueId());
        if (previous != null && now - previous < cooldown) {
            return;
        }
        lastFire.put(player.getUniqueId(), now);
        fireOnce(player, type);
    }

    /**
     * 手臂挥动心跳。按住左键时客户端会持续挥臂，用来续期全自动射击。
     */
    public void onSwing(Player player) {
        ItemStack held = player.getInventory().getItemInMainHand();
        GunType type = plugin.items().gunType(held);
        if (type != null && type.automatic() && !player.isSneaking()) {
            // 自动武器左键连发只在潜行时生效；右键连射由右键事件自行续期。
            return;
        }
        smgController.swing(player);
    }

    public void stopAutoFire(Player player) {
        smgController.stop(player);
    }

    public boolean isReloading(Player player) {
        return reloading.containsKey(player.getUniqueId());
    }

    /**
     * 射线伤害事件正在由枪械产生，监听器应放行而不是当成近战攻击再次开枪。
     */
    public boolean isApplyingGunDamage(Player player) {
        return player != null && applyingGunDamage.contains(player.getUniqueId());
    }

    private boolean fireAutoShot(Player player) {
        ItemStack held = player.getInventory().getItemInMainHand();
        ItemFactory items = plugin.items();
        GunType type = items.gunType(held);
        if (type == null || !type.automatic()) {
            return false;
        }
        return fireOnce(player, type);
    }

    public void reload(Player player) {
        stopAutoFire(player);

        ItemStack held = player.getInventory().getItemInMainHand();
        ItemFactory items = plugin.items();
        GunType type = items.gunType(held);
        if (type == null) {
            return;
        }

        UUID uuid = player.getUniqueId();
        if (type == GunType.SHOTGUN) {
            startShotgunReload(player, held, type, uuid);
            return;
        }
        if (reloading.containsKey(uuid)) {
            player.sendActionBar("§e正在换弹...");
            return;
        }

        int magazine = type.magazine(plugin.settings());
        int ammo = items.ammo(held);
        if (ammo >= magazine) {
            player.sendActionBar("§7弹夹已满 §f" + ammo + "§7/§f" + magazine);
            player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.5F, 1.5F);
            return;
        }

        if (countBullets(player) <= 0) {
            player.sendActionBar("§c没有子弹 §7· §f合成台制作子弹");
            player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.5F, 0.6F);
            return;
        }

        reloadBlockedUntil.remove(uuid);
        reloading.put(uuid, type);
        long reloadTime = type.reloadTimeMs(plugin.settings());
        player.playSound(player.getLocation(), Sound.ITEM_CROSSBOW_LOADING_START, 0.8F, 1.2F);
        player.sendActionBar("§e换弹中... §7(" + formatSeconds(reloadTime) + " 秒)");
        startReloadCountdown(player, reloadTime);

        long ticks = Math.max(1L, (reloadTime + 49L) / 50L);
        Scheduler.playerLater(plugin, player, ticks, () -> finishReload(player, type));
    }

    private void startShotgunReload(Player player, ItemStack held, GunType type, UUID uuid) {
        if (reloading.containsKey(uuid)) {
            player.sendActionBar("§e正在换弹...");
            return;
        }

        ItemFactory items = plugin.items();
        Settings settings = plugin.settings();
        int magazine = type.magazine(settings);
        int ammo = items.ammo(held);
        if (ammo >= magazine) {
            player.sendActionBar("§7弹夹已满 §f" + ammo + "§7/§f" + magazine);
            player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.5F, 1.5F);
            return;
        }
        if (countBullets(player) <= 0) {
            player.sendActionBar("§c没有子弹 §7· §f合成台制作子弹");
            player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.5F, 0.6F);
            return;
        }

        reloading.put(uuid, type);
        ShotgunReloadState state = new ShotgunReloadState();
        shotgunReloads.put(uuid, state);

        player.playSound(player.getLocation(), Sound.ITEM_CROSSBOW_LOADING_START, 0.8F, 1.2F);

        long shellTime = settings.shotgunShellLoadTimeMs();
        long ticks = Math.max(1L, (shellTime + 49L) / 50L);
        ScheduledTask task = Scheduler.playerTimer(
                plugin, player, ticks, ticks, () -> loadOneShell(player, state)
        );
        if (task == null) {
            cleanupShotgunReload(uuid, state);
            return;
        }
        state.task = task;
        player.sendActionBar(shotgunLoadingBar(ammo, magazine, shellTime));
    }

    private String shotgunLoadingBar(int ammo, int magazine, long shellTime) {
        return "§a装填中... §f" + ammo + "§7/§f" + magazine
                + " §7· §e每颗 §f" + formatSeconds(shellTime) + " §e秒";
    }

    private void loadOneShell(Player player, ShotgunReloadState state) {
        UUID uuid = player.getUniqueId();
        if (shotgunReloads.get(uuid) != state) {
            return;
        }
        if (!player.isOnline()) {
            cleanupShotgunReload(uuid, state);
            return;
        }

        ItemFactory items = plugin.items();
        ItemStack held = player.getInventory().getItemInMainHand();
        if (items.gunType(held) != GunType.SHOTGUN) {
            cleanupShotgunReload(uuid, state);
            return;
        }

        int magazine = GunType.SHOTGUN.magazine(plugin.settings());
        int ammo = items.ammo(held);
        if (ammo >= magazine) {
            finishShotgunReload(player);
            return;
        }
        if (countBullets(player) <= 0) {
            cleanupShotgunReload(uuid, state);
            player.sendActionBar("§c没有子弹了 §7· §f装填停止");
            player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.5F, 0.6F);
            return;
        }

        int loaded = takeBullets(player, 1);
        if (loaded <= 0) {
            cleanupShotgunReload(uuid, state);
            return;
        }
        player.getInventory().setItemInMainHand(items.withAmmo(held, ammo + 1));
        player.playSound(player.getLocation(), Sound.ITEM_CROSSBOW_LOADING_MIDDLE, 0.75F, 1.25F);
        player.sendActionBar(shotgunLoadingBar(ammo + 1, magazine,
                plugin.settings().shotgunShellLoadTimeMs()));

        if (ammo + 1 >= magazine) {
            finishShotgunReload(player);
        }
    }

    private void finishShotgunReload(Player player) {
        UUID uuid = player.getUniqueId();
        ShotgunReloadState state = shotgunReloads.get(uuid);
        if (state != null) {
            cleanupShotgunReload(uuid, state);
        }
        player.playSound(player.getLocation(), Sound.ITEM_CROSSBOW_LOADING_END, 0.9F, 1.25F);
        player.sendActionBar("§a装填完成 §f" + GunType.SHOTGUN.magazine(plugin.settings())
                + "§7/§f" + GunType.SHOTGUN.magazine(plugin.settings()));
    }

    private void cleanupShotgunReload(UUID uuid, ShotgunReloadState state) {
        if (!shotgunReloads.remove(uuid, state)) {
            return;
        }
        if (state.task != null && !state.task.isCancelled()) {
            state.task.cancel();
        }
        cancelReloadCountdown(uuid);
        reloading.remove(uuid, GunType.SHOTGUN);
    }

    public void cancelShotgunReload(Player player) {
        if (player == null) {
            return;
        }
        UUID uuid = player.getUniqueId();
        ShotgunReloadState state = shotgunReloads.get(uuid);
        if (state != null) {
            cleanupShotgunReload(uuid, state);
        }
    }

    /**
     * 切换物品/打开界面/丢弃时终止换弹。普通枪取消延迟换弹，霰弹枪取消逐颗装填。
     */
    public void cancelReload(Player player) {
        if (player == null) {
            return;
        }
        UUID uuid = player.getUniqueId();
        boolean hadReload = shotgunReloads.containsKey(uuid);
        cancelShotgunReload(player);
        if (reloading.remove(uuid) != null) {
            cancelReloadCountdown(uuid);
            hadReload = true;
        }
        if (hadReload) {
            player.sendActionBar("§7换弹已取消");
        }
    }

    private void startReloadCountdown(Player player, long reloadTime) {
        UUID uuid = player.getUniqueId();
        long endAt = System.currentTimeMillis() + Math.max(0L, reloadTime);
        reloadEnds.put(uuid, endAt);

        ScheduledTask task = Scheduler.playerTimer(plugin, player, 1L, 2L, () -> {
            Long end = reloadEnds.get(uuid);
            if (end == null) {
                return;
            }
            long now = System.currentTimeMillis();
            Long blockedUntil = reloadBlockedUntil.get(uuid);
            if (blockedUntil != null) {
                if (now < blockedUntil) {
                    player.sendActionBar("§e正在换弹，无法开枪");
                    return;
                }
                reloadBlockedUntil.remove(uuid);
            }
            long remain = end - now;
            if (remain <= 0) {
                return;
            }
            player.sendActionBar("§e换弹中... §f" + formatSeconds(remain) + " 秒");
        });
        if (task != null) {
            ScheduledTask old = reloadCountdowns.put(uuid, task);
            if (old != null && !old.isCancelled()) {
                old.cancel();
            }
        }
    }

    private void cancelReloadCountdown(UUID uuid) {
        reloadEnds.remove(uuid);
        reloadBlockedUntil.remove(uuid);
        ScheduledTask task = reloadCountdowns.remove(uuid);
        if (task != null && !task.isCancelled()) {
            task.cancel();
        }
    }

    private void finishReload(Player player, GunType expectedType) {
        UUID uuid = player.getUniqueId();
        cancelReloadCountdown(uuid);
        GunType active = reloading.remove(uuid);
        if (active == null || active != expectedType) {
            return;
        }
        if (!player.isOnline()) {
            return;
        }

        ItemStack held = player.getInventory().getItemInMainHand();
        ItemFactory items = plugin.items();
        GunType heldType = items.gunType(held);
        if (heldType != expectedType) {
            player.sendActionBar("§7换弹已取消");
            return;
        }

        int magazine = expectedType.magazine(plugin.settings());
        int ammo = items.ammo(held);
        if (ammo >= magazine) {
            return;
        }

        int loaded = takeBullets(player, magazine - ammo);
        if (loaded <= 0) {
            player.sendActionBar("§c没有子弹，换弹失败");
            player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.5F, 0.6F);
            return;
        }

        player.getInventory().setItemInMainHand(items.withAmmo(held, ammo + loaded));
        player.playSound(player.getLocation(), Sound.ITEM_CROSSBOW_LOADING_END, 0.9F, 1.25F);
        player.sendActionBar("§a换弹完成 §7(" + (ammo + loaded) + "/" + magazine + ")");
    }

    /**
     * 发射一发，不处理手枪的点击冷却。
     *
     * @return false 表示没弹药或手上不再是该枪，自动射击应停止
     */
    private boolean fireOnce(Player player, GunType type) {
        // 自动连发任务可能在换弹开始的同一 tick 仍持有旧引用，这里再兜底一次。
        if (reloading.containsKey(player.getUniqueId())) {
            return false;
        }

        ItemStack held = player.getInventory().getItemInMainHand();
        ItemFactory items = plugin.items();
        if (items.gunType(held) != type) {
            return false;
        }

        int ammo = items.ammo(held);
        if (ammo <= 0) {
            player.sendActionBar(switch (type) {
                case SNIPER, SMG, RIFLE -> "§c弹夹已空 §7· §f潜行右键换弹";
                case SHOTGUN -> "§c弹舱已空 §7· §f右键换弹";
                default -> "§c弹夹已空 §7· §f右键换弹";
            });
            player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.65F, 0.55F);
            return false;
        }

        int left = ammo - 1;
        player.getInventory().setItemInMainHand(items.withAmmo(held, left));
        shoot(player, type);
        player.sendActionBar("§c● §7剩余 §e" + left + "§7/§e" + type.magazine(plugin.settings()));
        return true;
    }

    private int countBullets(Player player) {
        ItemFactory items = plugin.items();
        int count = 0;
        for (ItemStack stack : player.getInventory().getStorageContents()) {
            if (items.isBullet(stack)) {
                count += stack.getAmount();
            }
        }
        ItemStack offhand = player.getInventory().getItemInOffHand();
        if (items.isBullet(offhand)) {
            count += offhand.getAmount();
        }
        return count;
    }

    private static String formatSeconds(long millis) {
        return String.format(java.util.Locale.ROOT, "%.1f", Math.max(0L, millis) / 1000.0D);
    }

    /**
     * 从背包（快捷栏 + 主背包 + 副手）扣子弹，返回实际扣到的数量。
     */
    private int takeBullets(Player player, int need) {
        if (need <= 0) {
            return 0;
        }
        PlayerInventory inventory = player.getInventory();
        ItemFactory items = plugin.items();
        int loaded = 0;

        ItemStack[] storage = inventory.getStorageContents();
        for (int index = 0; index < storage.length && loaded < need; index++) {
            ItemStack stack = storage[index];
            if (!items.isBullet(stack)) {
                continue;
            }
            int take = Math.min(stack.getAmount(), need - loaded);
            loaded += take;
            if (stack.getAmount() <= take) {
                storage[index] = null;
            } else {
                stack.setAmount(stack.getAmount() - take);
                storage[index] = stack;
            }
        }
        if (loaded > 0) {
            inventory.setStorageContents(storage);
        }

        if (loaded < need) {
            ItemStack offhand = inventory.getItemInOffHand();
            if (items.isBullet(offhand)) {
                int take = Math.min(offhand.getAmount(), need - loaded);
                loaded += take;
                if (offhand.getAmount() <= take) {
                    inventory.setItemInOffHand(null);
                } else {
                    offhand.setAmount(offhand.getAmount() - take);
                    inventory.setItemInOffHand(offhand);
                }
            }
        }
        return loaded;
    }

    private void shoot(Player player, GunType type) {
        Settings settings = plugin.settings();
        World world = player.getWorld();
        Location eye = player.getEyeLocation();
        Vector baseDirection = eye.getDirection().normalize();
        double range = type.range(settings);

        if (type == GunType.SHOTGUN) {
            int pellets = Math.max(1, settings.shotgunPellets());
            for (int pellet = 0; pellet < pellets; pellet++) {
                Vector direction = spreadDirection(baseDirection, settings.shotgunSpread());
                Location start = eye.clone().add(direction.clone().multiply(0.42D));
                shootRay(player, type, eye, start, direction, range, world);
            }
            Location muzzle = eye.clone().add(baseDirection.clone().multiply(0.42D));
            world.spawnParticle(Particle.SMOKE, muzzle, 12, 0.08D, 0.08D, 0.08D, 0.02D);
            world.spawnParticle(Particle.FLAME, muzzle, 3, 0.05D, 0.05D, 0.05D, 0.01D);
            world.playSound(muzzle, Sound.ENTITY_FIREWORK_ROCKET_BLAST, 1.2F, 0.85F);
            world.playSound(muzzle, Sound.ITEM_TRIDENT_THROW, 0.8F, 1.1F);
            applyRecoil(player, type, settings);
            return;
        }

        Location start = eye.clone().add(baseDirection.clone().multiply(0.42D));
        shootRay(player, type, eye, start, baseDirection, range, world);
        world.spawnParticle(Particle.SMOKE, start, 4, 0.04D, 0.04D, 0.04D, 0.01D);
        world.spawnParticle(Particle.FLAME, start, 1, 0.02D, 0.02D, 0.02D, 0.0D);
        if (type == GunType.SNIPER) {
            // 狙击枪使用弩发射的声音。
            world.playSound(start, Sound.ITEM_CROSSBOW_SHOOT, 1.0F, 1.0F);
        } else {
            world.playSound(start, Sound.ENTITY_FIREWORK_ROCKET_BLAST, 1.0F, 1.75F);
            world.playSound(start, Sound.ITEM_TRIDENT_THROW, 0.55F, 1.9F);
        }
        applyRecoil(player, type, settings);
    }

    private void applyRecoil(Player player, GunType type, Settings settings) {
        double recoil = type.recoil(settings);
        if (recoil <= 0.0D) {
            return;
        }
        Vector backward = player.getLocation().getDirection();
        backward.setY(0.0D);
        if (backward.lengthSquared() < 1.0E-6D) {
            return;
        }
        backward.normalize().multiply(-recoil);
        player.setVelocity(player.getVelocity().add(backward));
    }

    private void shootRay(Player player, GunType type, Location eye, Location start,
                          Vector direction, double range, World world) {
        Settings settings = plugin.settings();
        RayTraceResult blockHit = world.rayTraceBlocks(
                start, direction, range, FluidCollisionMode.NEVER, true
        );
        RayTraceResult entityHit = world.rayTraceEntities(
                eye, direction, range, 0.35D,
                entity -> canHit(player, entity)
        );

        double blockDistance = blockHit == null ? Double.MAX_VALUE
                : blockHit.getHitPosition().distance(eye.toVector());
        double entityDistance = entityHit == null ? Double.MAX_VALUE
                : entityHit.getHitPosition().distance(eye.toVector());

        Location impact;
        if (entityHit != null && entityDistance <= blockDistance
                && entityHit.getHitEntity() instanceof LivingEntity target) {
            impact = entityHit.getHitPosition().toLocation(world);
            if (!(target instanceof Player targetPlayer)
                    || (targetPlayer.getGameMode() != GameMode.CREATIVE
                    && targetPlayer.getGameMode() != GameMode.SPECTATOR)) {
                // 霰弹的多个弹丸可能在同一 tick 命中，清零保证每颗都生效。
                UUID shooterId = player.getUniqueId();
                applyingGunDamage.add(shooterId);
                try {
                    target.setNoDamageTicks(0);
                    boolean penetrate = ThreadLocalRandom.current().nextDouble()
                            < type.armorPenetrationChance(settings);
                    applyGunDamage(target, player, type.damage(settings), penetrate);
                } finally {
                    applyingGunDamage.remove(shooterId);
                }
            }
            world.spawnParticle(Particle.DAMAGE_INDICATOR, impact, 8, 0.12D, 0.12D, 0.12D, 0.02D);
        } else if (blockHit != null) {
            impact = blockHit.getHitPosition().toLocation(world);
            world.spawnParticle(Particle.CRIT, impact, 6, 0.12D, 0.12D, 0.12D, 0.02D);
            world.spawnParticle(Particle.SMOKE, impact, 3, 0.05D, 0.05D, 0.05D, 0.01D);
        } else {
            impact = start.clone().add(direction.clone().multiply(range));
        }

        drawTracer(world, start, impact);
    }

    private Vector spreadDirection(Vector base, double spread) {
        if (spread <= 0.0D) {
            return base.clone();
        }
        Vector right = base.clone().crossProduct(new Vector(0, 1, 0));
        if (right.lengthSquared() < 1.0E-6D) {
            right = new Vector(1, 0, 0);
        }
        right.normalize();
        Vector up = right.clone().crossProduct(base).normalize();

        double angle = ThreadLocalRandom.current().nextDouble(Math.PI * 2.0D);
        double radius = spread * Math.sqrt(ThreadLocalRandom.current().nextDouble());
        return base.clone()
                .add(right.multiply(Math.cos(angle) * radius))
                .add(up.multiply(Math.sin(angle) * radius))
                .normalize();
    }

    private boolean canHit(Player shooter, Entity entity) {
        if (entity == null || entity.equals(shooter) || !entity.isValid() || entity.isDead()) {
            return false;
        }
        if (entity instanceof ArmorStand) {
            return false;
        }
        if (!(entity instanceof LivingEntity)) {
            return false;
        }
        if (entity instanceof Player target) {
            if (target.getGameMode() == GameMode.SPECTATOR) {
                return false;
            }
            if (!target.getWorld().getPVP()) {
                return false;
            }
        }
        return true;
    }

    /**
     * 普通命中走正常伤害；触发穿透时用魔法伤害绕开护甲，并把保护附魔/
     * 抗性减掉的部分补回，保证实际扣血等于枪械基础伤害。
     */
    private void applyGunDamage(LivingEntity target, Player player, double amount,
                                boolean penetrate) {
        if (!penetrate) {
            target.damage(amount, player);
            return;
        }

        double before = target.getHealth();
        DamageSource source = DamageSource.builder(DamageType.MAGIC)
                .withCausingEntity(player)
                .withDirectEntity(player)
                .build();
        target.damage(amount, source);
        if (target.isDead()) {
            return;
        }

        double intended = Math.max(0.0D, before - amount);
        double after = target.getHealth();
        // 事件被其他插件取消时 after == before，不强行扣血。
        if (after > intended && after < before) {
            target.setHealth(intended);
        }
        if (target.getHealth() <= 0.0D && !target.isDead()) {
            target.damage(0.1D, source);
        }
    }

    private void drawTracer(World world, Location start, Location end) {
        Vector startVector = start.toVector();
        Vector travel = end.toVector().subtract(startVector);
        double length = travel.length();
        if (length <= 0.01D) {
            return;
        }
        Vector step = travel.clone().normalize().multiply(0.55D);
        int points = Math.min(80, (int) Math.ceil(length / 0.55D));
        Location point = start.clone();
        for (int index = 0; index < points; index++) {
            world.spawnParticle(Particle.CRIT, point, 1, 0.0D, 0.0D, 0.0D, 0.0D);
            point.add(step);
        }
    }

    public void clear(Player player) {
        stopAutoFire(player);
        cancelShotgunReload(player);
        cancelReloadCountdown(player.getUniqueId());
        lastFire.remove(player.getUniqueId());
        reloading.remove(player.getUniqueId());
    }

    private static final class ShotgunReloadState {
        private ScheduledTask task;
    }
}
