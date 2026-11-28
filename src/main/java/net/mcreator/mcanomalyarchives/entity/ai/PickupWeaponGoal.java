package net.mcreator.mcanomalyarchives.entity.ai;

import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.tags.ItemTags;
import net.minecraft.server.level.ServerLevel;

import net.mcreator.mcanomalyarchives.entity.AnbulaEntity;
import net.mcreator.mcanomalyarchives.compat.TaczCompat;

import java.util.EnumSet;
import java.util.function.Predicate;
import java.util.List;

public class PickupWeaponGoal extends Goal {
	private final Monster mob;
	private final Level level;
	private ItemEntity targetWeapon;
	private final double speed;
	private final PathNavigation navigation;
	private final Predicate<ItemEntity> weaponSelector;
	private static final int SEARCH_RANGE = 16;
	private static final double PICKUP_RANGE = 1.5;
	private static final int REPATH_INTERVAL = 20;
	private int ticksSinceLastRepath, nextSearch, pursuitStart;
    private final java.util.Map<java.util.UUID,Integer> unreachable=new java.util.HashMap<>();
    private Path selectedPath;

	public PickupWeaponGoal(Monster mob) {
		this(mob, 1.0);
	}

	public PickupWeaponGoal(Monster mob, double speed) {
		this.mob = mob;
		this.level = mob.level();
		this.speed = speed;
		this.navigation = mob.getNavigation();
		this.ticksSinceLastRepath = 0;
		this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));

		this.weaponSelector = itemEntity -> {
			ItemStack stack = itemEntity.getItem();
			return AnbulaEntity.isWeapon(stack);
		};
	}

	@Override
	public boolean canUse() {
		if (mob instanceof AnbulaEntity anbula && (anbula.isFaint() || anbula.isCombatActive())) {
			return false;
		}

        if(mob.tickCount<nextSearch) return false;
        nextSearch=mob.tickCount+20;
        unreachable.entrySet().removeIf(e->e.getValue()<=mob.tickCount);
        targetWeapon = findNearestWeapon();
		return targetWeapon != null;
	}

    @Override
    public boolean canContinueToUse() {
        if(targetWeapon==null || !eligible(targetWeapon)) return false;
        if(mob.tickCount-pursuitStart>160) { rejectTarget(); return false; }
        return true; // allow tick() to actually pick up an item already within reach
    }

    @Override
    public void start() {
        pursuitStart=mob.tickCount; ticksSinceLastRepath=0;
        if(selectedPath!=null) navigation.moveTo(selectedPath,speed);
    }

	@Override
	public void tick() {
		if (targetWeapon == null || !eligible(targetWeapon)) {
			return;
		}

		mob.getLookControl().setLookAt(targetWeapon.position());

		double dist = mob.distanceToSqr(targetWeapon);
		if (dist <= PICKUP_RANGE * PICKUP_RANGE && mob.getSensing().hasLineOfSight(targetWeapon)) {
			if (mob.isAlive() && !mob.isRemoved()) {
				ItemStack stack = targetWeapon.getItem().copyWithCount(1);

				if (mob instanceof AnbulaEntity anbula) {
					if (!tryAddOrUpgrade(anbula, stack)) {
						// 无法加入背包，不拾取
						targetWeapon = null;
						return;
					}
				} else {
					// 非安布拉实体，直接装备主手
					mob.setItemSlot(EquipmentSlot.MAINHAND, stack);
				}

                mob.onItemPickup(targetWeapon);
                mob.take(targetWeapon, 1);
                ItemStack remaining=targetWeapon.getItem().copy(); remaining.shrink(1);
                if(remaining.isEmpty()) targetWeapon.discard(); else targetWeapon.setItem(remaining);
			}
			targetWeapon = null;
			return;
		}

		ticksSinceLastRepath++;
		if (ticksSinceLastRepath >= REPATH_INTERVAL) {
			ticksSinceLastRepath = 0;
			moveToWeapon();
		}
	}

	/**
	 * 尝试将武器加入安布拉的武器背包。
	 * 如果背包未满，直接加入。如果已满，尝试升级替换。
	 * @return true 如果成功加入/替换
	 */
	private boolean tryAddOrUpgrade(AnbulaEntity anbula, ItemStack newWeapon) {
		var inventory = anbula.getWeaponInventory();

		// 背包未满，直接加入
		if (inventory.size() < 4) {
			return anbula.addWeapon(newWeapon);
		}

		// 背包已满，尝试升级替换
		return tryUpgradeReplace(anbula, newWeapon);
	}

	/**
	 * 寻找背包中同类型但属性更低的武器，用新武器替换。
	 */
	private boolean tryUpgradeReplace(AnbulaEntity anbula, ItemStack newWeapon) {
		var inventory = anbula.getWeaponInventory();
        int worstIndex = upgradeSlot(anbula,newWeapon);
		if (worstIndex >= 0) {
			// 丢弃旧武器，放入新武器
			ItemStack oldWeapon = inventory.get(worstIndex);
			if (anbula.level() instanceof ServerLevel) {
			anbula.spawnAtLocation(oldWeapon.copy());
		}
			inventory.set(worstIndex, newWeapon.copy());
			// 如果当前激活的槽位被替换，保持不变；否则切换到新武器
			if (anbula.getActiveWeaponSlot() == worstIndex) {
				anbula.setActiveWeaponSlot(worstIndex); // 触发 sync
			}
			return true;
		}

		return false; // 没有可替换的
	}

    private int upgradeSlot(AnbulaEntity anbula,ItemStack newWeapon) {
        var inventory=anbula.getWeaponInventory();
        boolean[] types=new boolean[inventory.size()];
        double[] scores=new double[inventory.size()];
        for(int i=0;i<inventory.size();i++) { types[i]=isSameType(newWeapon,inventory.get(i)); scores[i]=getWeaponScore(inventory.get(i)); }
        return WeaponPickupRules.upgradeSlot(types,scores,getWeaponScore(newWeapon));
    }
    private boolean eligible(ItemEntity item) {
        if(!item.isAlive() || item.hasPickUpDelay() || !weaponSelector.test(item) || unreachable.containsKey(item.getUUID())) return false;
        if(mob instanceof AnbulaEntity a) {
            if(a.isFaint() || a.isCombatActive()) return false;
            if(a.getMobState()==AnbulaEntity.STATE_STAY && a.distanceToSqr(item)>PICKUP_RANGE*PICKUP_RANGE) return false;
            return a.getWeaponInventory().size()<4 || upgradeSlot(a,item.getItem())>=0;
        }
        return true;
    }
    private void rejectTarget() {
        if(targetWeapon!=null) unreachable.put(targetWeapon.getUUID(),mob.tickCount+200);
        targetWeapon=null; navigation.stop();
    }

	private boolean isSameType(ItemStack a, ItemStack b) {
		// TACZ 枪械之间可以替换
		if (TaczCompat.isGun(a) && TaczCompat.isGun(b)) return true;
		if (AnbulaEntity.isMeleeWeapon(a) && AnbulaEntity.isMeleeWeapon(b)) {
			// 进一步细分：剑 vs 斧等，同子标签才可替换
			boolean aSword = a.is(ItemTags.SWORDS);
			boolean bSword = b.is(ItemTags.SWORDS);
			if (aSword && bSword) return true;

			boolean aAxe = a.is(ItemTags.AXES);
			boolean bAxe = b.is(ItemTags.AXES);
			if (aAxe && bAxe) return true;

			boolean aPickaxe = a.is(ItemTags.PICKAXES);
			boolean bPickaxe = b.is(ItemTags.PICKAXES);
			if (aPickaxe && bPickaxe) return true;

			boolean aHoe = a.is(ItemTags.HOES);
			boolean bHoe = b.is(ItemTags.HOES);
			if (aHoe && bHoe) return true;

			return false;
		}
		if (AnbulaEntity.isBow(a) && AnbulaEntity.isBow(b)) return true;
		if (AnbulaEntity.isCrossbow(a) && AnbulaEntity.isCrossbow(b)) return true;
		if (AnbulaEntity.isShield(a) && AnbulaEntity.isShield(b)) return true;
		return false;
	}

	private double getWeaponScore(ItemStack stack) {
		if (AnbulaEntity.isMeleeWeapon(stack)) {
			return AnbulaEntity.getAttackDamage(stack);
		}
		// TACZ 枪械：弹药越多分数越高（满弹>残弹）
		if (TaczCompat.isGun(stack)) {
			return 10.0 + TaczCompat.getAmmoCount(stack);
		}
		// 弓、弩、盾牌 — 同类型之间无属性差异，分数相同（仅比较存在性）
		return 1.0;
	}

	@Override
	public void stop() {
		targetWeapon = null;
		selectedPath=null;
		navigation.stop();
	}

    private ItemEntity findNearestWeapon() {
        var items=level.getEntitiesOfClass(ItemEntity.class,mob.getBoundingBox().inflate(SEARCH_RANGE,8,SEARCH_RANGE),this::eligible);
        items.sort(java.util.Comparator.comparingDouble(mob::distanceToSqr));
        for(ItemEntity item:items) {
            if(mob.distanceToSqr(item)<=PICKUP_RANGE*PICKUP_RANGE && mob.getSensing().hasLineOfSight(item)) { selectedPath=null; return item; }
            Path path=navigation.createPath(item,0);
            if(path!=null && path.canReach()) { selectedPath=path; return item; }
            unreachable.put(item.getUUID(),mob.tickCount+200);
        }
        return null;
    }
    private void moveToWeapon() {
        if(targetWeapon==null) return;
        Path path=navigation.createPath(targetWeapon,0);
        if(path!=null && path.canReach()) navigation.moveTo(path,speed);
        else rejectTarget();
    }
}
