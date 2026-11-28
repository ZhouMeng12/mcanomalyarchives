package net.mcreator.mcanomalyarchives.anomaly.nametag;

import net.mcreator.mcanomalyarchives.anomaly.nametag.effects.EntityNaming;
import net.mcreator.mcanomalyarchives.anomaly.nametag.effects.ItemNaming;
import net.mcreator.mcanomalyarchives.init.McanomalyarchivesModItems;
import net.mcreator.mcanomalyarchives.network.NamedTransformPacket;

import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AnvilUpdateEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import java.util.List;

/**
 * 百变命名牌的全部入口。
 *
 * 【正片确认的三条使用路径（直接决定实现方式）】
 * <ul>
 *   <li><b>实体</b>：拿命名牌直接对生物使用（【旁白 1:26-1:29】牛→鸡）→ 右键实体。</li>
 *   <li><b>物品 / 方块</b>：正片明确"直接命名全部失败"，直到"通过<b>铁砧结合命名牌</b>"才成功
 *       （【旁白 2:11-2:24】）→ 铁砧事件。</li>
 *   <li><b>名字的来源</b>：玩家在铁砧输入框里打出的文本。所以本模组<b>不需要做任何本地化解析</b>
 *       ——服务端拿到的就是字符串。</li>
 * </ul>
 *
 * 【不可逆】正片：【旁白 1:51-1:56】"尝试让 D196 使用普通命名牌替换掉该名字，结果失败。"
 * 这是整个机制的压力来源：玩家每次动手前都得想清楚。
 *
 * 【工程层归属】anomaly.nametag 包（非 MCreator 生成区）。
 */
public final class NameTagHandler {

	private NameTagHandler() {
	}

	public static void init() {
		NeoForge.EVENT_BUS.register(NameTagHandler.class);
	}

	private static boolean isOurTag(ItemStack stack) {
		return !stack.isEmpty() && stack.is(McanomalyarchivesModItems.BAIBIAN_NAME_TAG.get());
	}

	/** 牌上写的名字（铁砧改名写进 CUSTOM_NAME）。 */
	private static String writtenName(ItemStack stack) {
		Component name = stack.get(DataComponents.CUSTOM_NAME);
		return name == null ? null : NameResolver.normalize(name.getString());
	}

	/**
	 * 是本模组自己的实体吗（按注册名命名空间判断：伪云/小伪云/紫怪/怪树/粉羊/NPC 等全算）。
	 *
	 * 依据是作者 2026-09-13 定的规则原文"不作用于玩家/Boss/本模组异常实体"。
	 */
	private static boolean isThisModsEntity(LivingEntity living) {
		ResourceLocation id = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(living.getType());
		return id != null && net.mcreator.mcanomalyarchives.McanomalyarchivesMod.MODID.equals(id.getNamespace());
	}

	private static void consume(Player player, ItemStack stack) {
		if (!player.hasInfiniteMaterials()) {
			stack.shrink(1);
		}
		player.getCooldowns().addCooldown(stack.getItem(), NameTagCosts.USE_COOLDOWN_TICKS);
	}

	/**
	 * 拦下这次使用，**不给任何提示**。
	 *
	 * 作者要求界面不解释（见 {@link NameTagNotifier}）：不可逆、对本模组实体无效、
	 * 牌上没写字，这些情形都只剩行为 —— 手上的牌不会被消耗，但照样进冷却。
	 * 2026-10-11 起最后两条提示语也删了，命名牌不再有任何文字输出。
	 */
	private static void denyQuietly(PlayerInteractEvent.EntityInteract event, ServerPlayer player) {
		event.setCanceled(true);
		event.setCancellationResult(InteractionResult.FAIL);
		player.getCooldowns().addCooldown(event.getItemStack().getItem(), NameTagCosts.USE_COOLDOWN_TICKS);
	}

	// ==================== 右键实体 ====================

	@SubscribeEvent
	public static void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
		if (!(event.getEntity() instanceof ServerPlayer player)) {
			return;
		}
		Entity target = event.getTarget();
		ItemStack held = event.getItemStack();

        if (target.getPersistentData().contains(net.mcreator.mcanomalyarchives.anomaly.world.WorldService.ANCHOR)
                && (isOurTag(held) || held.is(Items.NAME_TAG))) {
            denyQuietly(event, player);
            return;
        }

		if (target instanceof LivingEntity living && NamedState.isNamed(living)) {
			// 不可逆：普通命名牌换不回名字
			if (held.is(Items.NAME_TAG)) {
				denyQuietly(event, player);
				return;
			}
			if (isOurTag(held)) {
				denyQuietly(event, player);
				return;
			}
			// 名字已经写死：原版产出（挤奶/剪毛/上鞍）改由"名字"决定
			// ——正片：牛被命名成"鸡"之后"无法再挤出牛奶"
			if (isHarvestTool(held)) {
				event.setCanceled(true);
				event.setCancellationResult(InteractionResult.SUCCESS);
				harvest(player, living, held, event.getHand());
				return;
			}
		}

		if (!isOurTag(held)) {
			return;
		}
		if (!(target instanceof LivingEntity living) || target instanceof Player) {
			denyQuietly(event, player);
			return;
		}
		if (isThisModsEntity(living)) {
			// 作者 2026-09-13 定的规则里一直有"不作用于本模组异常实体"这一条，但实现里从来没做
			// （只有上面 instanceof Player 那一层）→ 结果连伪云都能被命名成一头会走路的牛。
			// 2026-09-18 按原规则补上：本模组自己的实体一律不接受改写。
			denyQuietly(event, player);
			return;
		}
		String raw = writtenName(held);
		if (raw == null || raw.isEmpty()) {
			denyQuietly(event, player);
			return;
		}

		event.setCanceled(true);
		event.setCancellationResult(InteractionResult.SUCCESS);
		nameEntity(player, living, raw, held);
	}

	/**
	 * 被命名过的生物被"利用"：能不能挤奶、能不能剪毛，由**名字**决定，不由它原本是什么决定。
	 * 牛被命名成"绵羊"就剪得出羊毛；牛被命名成"鸡"就挤不出奶。
	 */
	private static void harvest(ServerPlayer player, LivingEntity living, ItemStack held, net.minecraft.world.InteractionHand hand) {
		if (!(living.level() instanceof ServerLevel level)) {
			return;
		}
		switch (EntityNaming.harvestFor(NamedState.targetOf(living), held)) {
			case MILK -> {
				ItemStack filled = net.minecraft.world.item.ItemUtils.createFilledResult(held, player, new ItemStack(Items.MILK_BUCKET));
				player.setItemInHand(hand, filled);
				level.playSound(null, living.blockPosition(), net.minecraft.sounds.SoundEvents.COW_MILK, net.minecraft.sounds.SoundSource.NEUTRAL, 1.0f, 1.0f);
			}
			case WOOL -> {
				ItemStack wool = new ItemStack(Items.WHITE_WOOL, 1 + level.random.nextInt(3));
				if (!player.getInventory().add(wool)) {
					player.drop(wool, false);
				}
				held.hurtAndBreak(1, player, net.minecraft.world.entity.EquipmentSlot.MAINHAND);
				level.playSound(null, living.blockPosition(), net.minecraft.sounds.SoundEvents.SHEEP_SHEAR, net.minecraft.sounds.SoundSource.NEUTRAL, 1.0f, 1.0f);
			}
			case STEW -> {
				ItemStack filled = net.minecraft.world.item.ItemUtils.createFilledResult(held, player, new ItemStack(Items.MUSHROOM_STEW));
				player.setItemInHand(hand, filled);
				level.playSound(null, living.blockPosition(), net.minecraft.sounds.SoundEvents.MOOSHROOM_SHEAR, net.minecraft.sounds.SoundSource.NEUTRAL, 1.0f, 1.0f);
			}
			// 名字所指的东西挤不出来（比如被命名成"鸡"的牛挤奶）——什么都不掉，也不提示
			case NONE -> {
			}
		}
	}

	private static void nameEntity(ServerPlayer player, LivingEntity living, String raw, ItemStack held) {
		ServerLevel level = (ServerLevel) living.level();
		switch (NameRules.special(raw)) {
			case ERASE -> {
				net.mcreator.mcanomalyarchives.codex.CodexObservations.record(player, "name_erase");
				EntityNaming.erase(level, living);
				consume(player, held);
			}
            case WORLD -> {
                if (net.mcreator.mcanomalyarchives.anomaly.world.WorldService.start(player, living)) consume(player, held);
            }
			case EARTH -> {
				if (net.mcreator.mcanomalyarchives.anomaly.earth.EarthService.start(player, living, raw)) consume(player, held);
			}
			case GARBAGE -> {
				net.mcreator.mcanomalyarchives.codex.CodexObservations.record(player, "name_garbled");
				garbleEntity(living);
				consume(player, held);
			}
			case NONE -> {
				// 用在线玩家的账号名命名：保留目标生物外观，让它无延迟复演该玩家的姿态与移动。
				// 攻击动作只同步动画，不复制伤害、物品栏或玩家操作权限。
				ServerPlayer imitationTarget = level.getServer().getPlayerList().getPlayerByName(raw);
				if (imitationTarget != null) {
					net.mcreator.mcanomalyarchives.codex.CodexObservations.record(player, "name_mimic");
				NameImitation.bind(living, imitationTarget);
					consume(player, held);
					return;
				}
				if (isDiamondPickaxeName(raw)) {
					net.mcreator.mcanomalyarchives.codex.CodexObservations.record(player, "name_mining");
				living.getPersistentData().putBoolean("McanomalyNameTagDiamondPickaxe", true);
					living.setCustomName(Component.literal(raw));
					living.setCustomNameVisible(true);
					if (living instanceof net.minecraft.world.entity.PathfinderMob pathfinder) {
						EntityAiSwap.installDiamondPickaxe(pathfinder);
					}
					NameTagTransform.start(living, level.getGameTime(), NameTagCosts.NAMED_ENTITY_LIFESPAN_TICKS);
					consume(player, held);
					return;
				}
				// 不存在于生物、物品、方块索引中的名称都归入 UO-002 乱码；
				// 若名称确实存在但只指向物品/方块，则仍按类型不匹配处理，不误判成乱码。
				if (NameResolver.candidates(raw) == null) {
					net.mcreator.mcanomalyarchives.codex.CodexObservations.record(player, "name_garbled");
				garbleEntity(living);
					consume(player, held);
					return;
				}
				ResolvedName resolved = NameResolver.resolve(raw, ResolvedName.Kind.ENTITY);
				if (resolved == null) {
					return;
				}
				net.mcreator.mcanomalyarchives.codex.CodexObservations.record(player, "name_rewrite");
				consume(player, held);
				switch (resolved.kind()) {
					case ENTITY -> {
						// 行为由服务端接管；2026-10-24 起客户端同时显示目标生物模型。
						EntityNaming.apply(living, resolved, raw);
						if (living instanceof net.minecraft.world.entity.PathfinderMob pathfinder) {
							EntityAiSwap.swap(pathfinder, resolved);
						}
						NamedTransformPacket.sendToWatchers(living);
					}
					case ITEM -> {
						// 命名成物品后成为可拿取的目标物品，并显示目标外观。
						if (resolved.id().equals(net.minecraft.resources.ResourceLocation.withDefaultNamespace("potato"))) {
							// 正片开场事故：狗被命名成"土豆"后失去活性、遗体长出土豆嫩芽
							EntityNaming.toPotato(level, living);
						} else {
							EntityNaming.convertToMaterial(level, living, resolved);
						}
					}
					case BLOCK -> {
						// 唯一保留过程的：慢慢变成那个方块（身体材质与方块贴图做真正的交叉溶解）
						EntityNaming.apply(living, resolved, raw);
						EntityNaming.loseVitality(living);
						NameTagTicker.startTransform(level, living, resolved, level.getGameTime());
						NamedTransformPacket.sendToWatchers(living);
					}
				}
			}
		}
	}

	private static boolean isDiamondPickaxeName(String raw) {
		String normalized = NameResolver.normalize(raw).toLowerCase(java.util.Locale.ROOT);
		return normalized.equals("钻石镐") || normalized.equals("diamond pickaxe");
	}

	private static void garbleEntity(LivingEntity living) {
		living.getPersistentData().putBoolean("McanomalyNameTagGarbled", true);
		living.setCustomName(Component.literal(net.mcreator.mcanomalyarchives.item.UO002GarbledItem
				.randomizedName(living.getId() ^ living.level().getGameTime())));
		living.setCustomNameVisible(true);
	}

	private static boolean isHarvestTool(ItemStack stack) {
		return stack.is(Items.BUCKET) || stack.is(Items.SHEARS) || stack.is(Items.SADDLE)
				|| stack.is(Items.BOWL) || stack.is(Items.MILK_BUCKET)
				|| stack.is(net.minecraft.world.item.Items.GLASS_BOTTLE);
	}

	// ==================== 铁砧：物品 / 方块的命名 ====================

	@SubscribeEvent
	public static void onAnvilUpdate(AnvilUpdateEvent event) {
		ItemStack left = event.getLeft();
		ItemStack right = event.getRight();
		if (!isOurTag(right)) {
			return; // 右槽没放命名牌：原版逻辑
		}
		if (left.isEmpty() || isOurTag(left)) {
			return; // 只是给命名牌本身改名，交给原版
		}
		String raw = writtenName(right);
		if (raw == null || raw.isEmpty()) {
			// 正片的原始流程：空白命名牌放进右槽，玩家在铁砧输入框里直接打出名字
			// （【旁白 2:17-2:24】"通过铁砧结合命名牌将一把木铲命名成下界合金镐"）。
			String typed = NameResolver.normalize(event.getName());
			String leftName = NameResolver.normalize(left.getHoverName().getString());
			if (typed == null || typed.isEmpty() || typed.equals(leftName)) {
				// 铁砧输入框默认显示的就是左边物品的名字——玩家没动手就别消耗他的牌
				return;
			}
			raw = typed;
		}

		if (NamedState.isNamed(left)) {
			event.setCanceled(true);
			return;
		}

		ItemStack output;
		boolean keepAnomalyDisplayName = false;
		switch (NameRules.special(raw)) {
			case ERASE, EARTH, WORLD -> {
				// 这两类没有安全的物品侧转化结果；「地球」的世界级结算另待规则设计。
				event.setCanceled(true);
				return;
			}
			case GARBAGE -> {
				// 正片：木棍被命名为无规律字符后，立即成为 UO-002 同源的乱码物品。
				output = net.mcreator.mcanomalyarchives.item.UO002GarbledItem.createRandomStack(left.getCount());
				keepAnomalyDisplayName = true;
			}
			case NONE -> {
				// 有效注册名（实体、物品或方块）不属于乱码；只有索引完全未命中时才感染成 UO-002。
				if (NameResolver.candidates(raw) == null) {
					output = net.mcreator.mcanomalyarchives.item.UO002GarbledItem.createRandomStack(left.getCount());
					keepAnomalyDisplayName = true;
					break;
				}
				ResolvedName resolved = NameResolver.resolve(raw, ResolvedName.Kind.ITEM);
				if (resolved == null) {
					event.setCanceled(true);
					return;
				}
                if (left.is(Items.COBBLESTONE) && resolved.kind() == ResolvedName.Kind.BLOCK
                        && resolved.id().equals(net.minecraft.resources.ResourceLocation.withDefaultNamespace("water"))) {
                    output = new ItemStack(net.mcreator.mcanomalyarchives.init.NamedMaterialBlocks.LIQUID_COBBLESTONE_ITEM.get());
                    NamedState.applyConverted(output, resolved, raw, net.minecraft.resources.ResourceLocation.withDefaultNamespace("cobblestone"));
                    break;
                }
				// Other fluid names still require an explicitly supported material conversion.
				if (MaterialUnits.itemFormOf(resolved).isEmpty()) {
					event.setCanceled(true);
					return;
				}
				// 完全转换：本体和显示外观都使用目标物品；代价与不稳定规则保留。
				output = convertOrUnstable(left, resolved, raw);
			}
			default -> {
				return;
			}
		}

		if (!keepAnomalyDisplayName) {
			output.set(DataComponents.CUSTOM_NAME, Component.literal(raw));
		}
		event.setOutput(output);
		event.setCost(1);
		event.setMaterialCost(1);
	}

	/**
	 * 完全转换，或者"撑不住"。
	 *
	 * 撑得住（质料够）→ 产物就是**真正的目标物品**：这块石头之后就是钻石，
	 * 能合成钻石装备、能进信标、**而且不能再当方块放下去**——因为物品本体已经是钻石了。
	 * 外观不变这一条由客户端 mixin 把它画回源物品的模型。
	 *
	 * 撑不住（质料不够）→ 正片木棍→钻石块那一幕：产物是个"不稳定"的东西，
	 * 拿在手上没事，一放到地上/一用就炸，爆炸中心只留下等量转换的极小残渣。
	 */
	private static ItemStack convertOrUnstable(ItemStack left, ResolvedName resolved, String raw) {
		if (MaterialUnits.canHold(left, resolved)) {
			return ItemNaming.convert(left, resolved, raw);
		}
		ItemStack unstable = left.copy();
		int budget = MaterialUnits.budgetOf(left);
		int need = MaterialUnits.requirement(resolved);
		NamedState.markUnstable(unstable, resolved, raw, MaterialUnits.explosionPower(budget, need),
				MaterialUnits.residueCount(budget, need));
		return unstable;
	}

	// ==================== 不稳定产物：放到地上就炸 ====================

	@SubscribeEvent
	public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
		if (!(event.getEntity() instanceof ServerPlayer player)) {
			return;
		}
		if (!NamedState.isUnstable(event.getItemStack())) {
			return;
		}
		event.setCanceled(true);
		event.setCancellationResult(InteractionResult.FAIL);
		detonate(player, event.getItemStack(), event.getPos().getX() + 0.5, event.getPos().getY() + 1.0, event.getPos().getZ() + 0.5);
	}

	@SubscribeEvent
	public static void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
		if (!(event.getEntity() instanceof ServerPlayer player)) {
			return;
		}
		if (!NamedState.isUnstable(event.getItemStack())) {
			return;
		}
		event.setCanceled(true);
		event.setCancellationResult(InteractionResult.FAIL);
		detonate(player, event.getItemStack(), player.getX(), player.getY() + 0.5, player.getZ());
	}

	private static void detonate(ServerPlayer player, ItemStack stack, double x, double y, double z) {
		if (!(player.level() instanceof ServerLevel level)) {
			return;
		}
		net.mcreator.mcanomalyarchives.codex.CodexObservations.record(player, "name_compression");
		float power = Math.max(1.0f, Math.min(NameTagCosts.EXPLOSION_MAX_POWER, NamedState.unstablePower(stack)));
		level.explode(null, x, y, z, power,
				NameTagCosts.EXPLOSION_BREAKS_TERRAIN ? Level.ExplosionInteraction.TNT : Level.ExplosionInteraction.NONE);

		ResolvedName wanted = NamedState.targetOf(stack);
		int residue = Math.max(1, NamedState.unstableResidue(stack));
		ItemStack drop = wanted == null ? ItemStack.EMPTY : MaterialUnits.residueStack(wanted, residue);
		if (!drop.isEmpty()) {
			level.addFreshEntity(new ItemEntity(level, x, y, z, drop));
		}
		consume(player, stack);
	}

	/*
	 * 这里原本有一个 ItemTooltipEvent 处理器，给命名牌加"先过铁砧"的用法提示、
	 * 给被命名的物品加"命名：X · 剩余 N 次"的读数。
	 * 已按作者要求删除：玩法靠玩家自己发现，界面不解释。
	 */

	// ==================== 转化被打断：掉的不是它原本的东西 ====================

	/**
	 * 掉落物也跟着名字走（作者："变生物的话掉落物也要变"）。
	 *
	 * <ul>
	 *   <li><b>变成方块</b>那一支（半路被打断）：掉它正在变成的那个方块，
	 *       矿物方块按进度折算成锭 + 粒（见 {@link MaterialUnits#dropsFor}）。</li>
	 *   <li><b>变成生物</b>那一支：把**名字所指生物的战利品表**掷一遍 ——
	 *       所以一只叫"僵尸"的牛掉的是腐肉，而不是牛肉皮革。
	 *       掷法与 {@code LivingEntity.dropFromLootTable} 完全一致（含抢夺附魔要用的那些上下文参数）。</li>
	 * </ul>
	 */
	@SubscribeEvent
	public static void onLivingDrops(net.neoforged.neoforge.event.entity.living.LivingDropsEvent event) {
		LivingEntity entity = event.getEntity();
		if (!NamedState.isNamed(entity) || !(entity.level() instanceof ServerLevel level)) {
			return;
		}
		ResolvedName target = NamedState.targetOf(entity);
		if (target == null) {
			return;
		}
		if (target.kind() == ResolvedName.Kind.BLOCK) {
			if (!NameTagTransform.isTransforming(entity)) {
				return;
			}
			float progress = NameTagTransform.progressOf(entity, level.getGameTime());
			event.getDrops().clear(); // 先把原生物那套掉落（猪肉之类）清掉
			for (ItemStack stack : MaterialUnits.dropsFor(target, progress)) {
				event.getDrops().add(new ItemEntity(level, entity.getX(), entity.getY() + 0.5, entity.getZ(), stack));
			}
			return;
		}
		if (target.kind() == ResolvedName.Kind.ENTITY) {
			List<ItemStack> loot = rollLootTableOf(level, entity, target, event.getSource());
			if (loot == null) {
				return;
			}
			event.getDrops().clear();
			for (ItemStack stack : loot) {
				if (!stack.isEmpty()) {
					event.getDrops().add(new ItemEntity(level, entity.getX(), entity.getY() + 0.5, entity.getZ(), stack));
				}
			}
		}
	}

	/** 掷一遍"名字所指生物"的战利品表；照抄原版 {@code dropFromLootTable} 的上下文构造。 */
	private static List<ItemStack> rollLootTableOf(ServerLevel level, LivingEntity dying, ResolvedName target,
			net.minecraft.world.damagesource.DamageSource source) {
		net.minecraft.world.entity.EntityType<?> type =
				net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.get(target.id());
		if (type == null) {
			return null;
		}
		net.minecraft.world.level.storage.loot.LootTable table =
				level.getServer().reloadableRegistries().getLootTable(type.getDefaultLootTable());
		net.minecraft.world.level.storage.loot.LootParams.Builder builder =
				new net.minecraft.world.level.storage.loot.LootParams.Builder(level)
						.withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.THIS_ENTITY, dying)
						.withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.ORIGIN, dying.position())
						.withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.DAMAGE_SOURCE, source)
						.withOptionalParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.ATTACKING_ENTITY, source.getEntity())
						.withOptionalParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.DIRECT_ATTACKING_ENTITY, source.getDirectEntity());
		if (source.getEntity() instanceof net.minecraft.world.entity.player.Player player) {
			builder = builder
					.withOptionalParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.LAST_DAMAGE_PLAYER, player)
					.withLuck(player.getLuck());
		}
		net.minecraft.world.level.storage.loot.LootParams params = builder.create(
				net.minecraft.world.level.storage.loot.parameters.LootContextParamSets.ENTITY);
		return new java.util.ArrayList<>(table.getRandomItems(params));
	}

	// ==================== 名字带来的固有性质 ====================

	/** 免疫火焰与岩浆（烈焰人、岩浆怪、凋灵那类）。 */
	@SubscribeEvent
	public static void onIncomingDamage(net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent event) {
		LivingEntity entity = event.getEntity();
		if (!NamedState.isNamed(entity)) {
			return;
		}
		if (!event.getSource().is(net.minecraft.tags.DamageTypeTags.IS_FIRE)) {
			return;
		}
		if (CreatureTraits.has(entity, CreatureTraits.Trait.FIRE_IMMUNE)) {
			event.setCanceled(true);
		}
	}

	/**
	 * 亡灵：治疗药水伤害它、伤害药水治疗它。
	 *
	 * 原版是写在 {@code Mob.isInvertedHealAndHarm()} 里、由药水自己读的，
	 * 我们换不了那个方法，所以在"药水将要生效"时把它换成相反的那一瓶。
	 * 用一个静态集合防止相互转换形成死循环。
	 */
	private static final java.util.Set<Integer> INVERTING = java.util.concurrent.ConcurrentHashMap.newKeySet();

	@SubscribeEvent
	public static void onEffectApplicable(
			net.neoforged.neoforge.event.entity.living.MobEffectEvent.Applicable event) {
		LivingEntity entity = event.getEntity();
		if (!NamedState.isNamed(entity) || INVERTING.contains(entity.getId())) {
			return;
		}
		if (!CreatureTraits.has(entity, CreatureTraits.Trait.INVERTED_POTION)) {
			return;
		}
		var instance = event.getEffectInstance();
		boolean heal = instance.getEffect().is(net.minecraft.world.effect.MobEffects.HEAL);
		boolean harm = instance.getEffect().is(net.minecraft.world.effect.MobEffects.HARM);
		if (!heal && !harm) {
			return;
		}
		event.setResult(net.neoforged.neoforge.event.entity.living.MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
		if (!(entity.level() instanceof ServerLevel level)) {
			return;
		}
		INVERTING.add(entity.getId());
		try {
			entity.addEffect(new net.minecraft.world.effect.MobEffectInstance(
					heal ? net.minecraft.world.effect.MobEffects.HARM : net.minecraft.world.effect.MobEffects.HEAL,
					instance.getDuration(), instance.getAmplifier()));
		} finally {
			INVERTING.remove(entity.getId());
		}
	}

	// ==================== 牛蛋：和鸡蛋一样砸出去，概率孵出下蛋那只生物的幼体 ====================

	/**
	 * 正片【旁白 1:42-1:46】：牛被命名成"鸡"后下的牛蛋，"**这些牛蛋可以孵出正常的牛幼仔**"。
	 *
	 * <p>蛋**照原版那样右键扔出去**（抛物线、落地碎），概率也照原版：1/8 出 1 只、其中 1/32 出 4 只。
	 * 只是孵出来的**不是小鸡**，而是**下蛋那只生物的幼体**。
	 *
	 * <p>钩子选得很取巧：原版 {@code ThrownEgg.onHit} 是**先在世界里生成小鸡、之后才 discard 掉蛋**
	 * （见它的生成循环与结尾的 {@code this.discard()}），所以小鸡入场那一刻，那颗蛋**还在它旁边**。
	 * 于是只要在小鸡入场时看一眼：附近 2 格内有没有我们标记过的飞行中的蛋 —— 有就把小鸡换成对应物种。
	 * 既不用改 {@code onHit}（那要重写整个方法，还得复制父类行为），也不影响没标记过的普通蛋。
	 */
	@SubscribeEvent
	public static void onEntityJoin(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent event) {
		if (!(event.getLevel() instanceof ServerLevel level)) {
			return;
		}
		if (event.getEntity() instanceof net.minecraft.world.entity.PathfinderMob pathfinder
				&& pathfinder.getPersistentData().getBoolean("McanomalyNameTagDiamondPickaxe")) {
			EntityAiSwap.installDiamondPickaxe(pathfinder);
		}
		if (!(event.getEntity() instanceof net.minecraft.world.entity.animal.Chicken chick) || !chick.isBaby()) {
			return;
		}
		// 刚砸开的那颗蛋还在旁边吗？
		for (net.minecraft.world.entity.projectile.ThrownEgg egg : level.getEntitiesOfClass(
				net.minecraft.world.entity.projectile.ThrownEgg.class, chick.getBoundingBox().inflate(2.0))) {
			ResourceLocation species = eggSpecies(egg.getItem());
			if (species == null) {
				continue; // 普通蛋，照旧孵小鸡
			}
			net.minecraft.world.entity.EntityType<?> type =
					net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.get(species);
			Entity spawned = type == null ? null : type.create(level);
			if (spawned == null) {
				return;
			}
			event.setCanceled(true); // 别要那只小鸡
			spawned.moveTo(chick.getX(), chick.getY(), chick.getZ(), chick.getYRot(), 0.0f);
			if (spawned instanceof net.minecraft.world.entity.AgeableMob ageable) {
				ageable.setAge(-24000); // 原版孵出来就是幼体（-24000 = 刚出生）
			}
			level.addFreshEntity(spawned);
			level.playSound(null, chick.blockPosition(), net.minecraft.sounds.SoundEvents.CHICKEN_EGG,
					net.minecraft.sounds.SoundSource.NEUTRAL, 1.0f, 1.2f);
			return;
		}
	}

	/** 这张蛋是"谁下的"；不是我们标记过的蛋就返回 null（普通蛋照旧孵小鸡）。 */
	private static ResourceLocation eggSpecies(ItemStack stack) {
		if (stack.isEmpty() || !stack.is(Items.EGG)) {
			return null;
		}
		net.minecraft.world.item.component.CustomData data = stack.get(DataComponents.CUSTOM_DATA);
		if (data == null || !data.contains(NameTagNotifier.EGG_SPECIES_KEY)) {
			return null;
		}
		return ResourceLocation.tryParse(data.copyTag().getString(NameTagNotifier.EGG_SPECIES_KEY));
	}

	// ==================== 变成物品的那一支：右键拿起 ====================

	/**
	 * 生物变成物品之后，那个物品实体是"它变成的东西"，不是普通掉落物——
	 * 作者要求可以**右键拿起**，拿起来之后就是一件正常的物品，该怎么用怎么用。
	 */
	@SubscribeEvent
	public static void onPickUpTransformed(PlayerInteractEvent.EntityInteract event) {
		if (!(event.getEntity() instanceof ServerPlayer player)) {
			return;
		}
		if (!(event.getTarget() instanceof ItemEntity item)) {
			return;
		}
		if (!item.getPersistentData().getBoolean(NamedState.TAG_FROM_TRANSFORM)) {
			return;
		}
		ItemStack stack = item.getItem();
		if (stack.isEmpty()) {
			return;
		}
		event.setCanceled(true);
		event.setCancellationResult(InteractionResult.SUCCESS);
		ItemStack taken = stack.copy();
		if (!player.getInventory().add(taken)) {
			player.drop(taken, false);
		}
		item.discard();
		player.level().playSound(null, player.blockPosition(), net.minecraft.sounds.SoundEvents.ITEM_PICKUP,
				net.minecraft.sounds.SoundSource.PLAYERS, 0.2f, 1.6f);
	}

	// ==================== 中途进来的玩家也要看得到转化过程 ====================

	@SubscribeEvent
	public static void onStartTracking(net.neoforged.neoforge.event.entity.player.PlayerEvent.StartTracking event) {
		if (event.getTarget() instanceof LivingEntity living && NamedState.isNamed(living)
				&& event.getEntity() instanceof ServerPlayer player) {
			NamedTransformPacket.sendTo(player, living);
		}
	}

	/** 供自检/日志用：把名字直接解析一次，不产生任何副作用。 */
	public static String debugResolve(String rawName) {
		ResolvedName hit = NameResolver.resolve(rawName, null);
		return hit == null ? "null" : hit.token();
	}
}
