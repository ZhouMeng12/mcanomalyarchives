package net.mcreator.mcanomalyarchives.anomaly.cloud;

import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import net.mcreator.mcanomalyarchives.entity.SmallStangeCloudEntity;
import net.mcreator.mcanomalyarchives.init.McanomalyarchivesModEntities;
import net.mcreator.mcanomalyarchives.init.McanomalyarchivesModBlocks;

/**
 * 「云室传送门往外吐小伪云」这件事的全部逻辑。
 *
 * <p>作者 2026-09-16 定的触发方式是「**只要门存在就吐**」，所以这里不去扫描方块、也不维护门户位置表，
 * 而是挂在**门自己的随机刻**上（调用方是 {@code mixin/CloudPortalEmitMixin}）：
 * <ul>
 *   <li>随机刻只在有玩家的已加载区块里跑（原版规则），所以远方的门不会白刷 —— 这是免费拿到的"有人看才演"；</li>
 *   <li>原版的随机刻是**每个 16³ 区块段每 tick 抽 3 个位置**
 *       （{@code ServerLevel.tickChunk}：段里有随机刻方块就抽 {@code randomTickSpeed=3} 次），
 *       所以单个门方块每 tick 被选中的概率是 3/4096；一扇 2×3 的门有 6 格 → ≈1/228 每 tick。
 *       再除以 {@link #EMIT_ONE_IN}，就是**平均每扇门约 23 秒吐一只**。</li>
 * </ul>
 *
 * <p><b>为什么用 mixin 而不是"注册一个门户子类"</b>：子类方案必须改生成区的注册行
 * （{@code init/McanomalyarchivesModBlocks.java}）。作者 2026-09-18 在 MCreator 里跑了一次客户端，
 * 那一行就被重写回 {@code CloudDemPortalBlock::new} —— **不报错、不崩溃，只是门从此不再吐云**。
 * mixin 类与 mixin 配置都在手写区，MCreator 不碰。
 *
 * <p>顺带说清楚为什么不用另外两种做法：扫描附近方块找门要对玩家周围做上万次 {@code getBlockState}；
 * 维护门户位置表则会让**老存档里已有的门在被人用之前一只都不吐**。
 */
public final class SmallCloudEmitter {

	/**
	 * 每次随机刻只有 1/EMIT_ONE_IN 的概率真的吐。
	 *
	 * <p>换算（一个 2×3 的门）：6 格 × 3/4096 = 1/228 每 tick，除以 4 → 平均 912 tick ≈ **46 秒一只**。
	 *
	 * <p>这个数是"平均间隔"而不是固定周期（掷骰子，几何分布），所以偶尔会连着安静两三分钟 ——
	 * 2026-09-18 就因为调到 1/10（平均 114 秒）被当成"门不吐云了"。
	 * 想更频繁就调小，想更安静就调大；一次试玩等 1 分钟能看到比较合适。
	 */
	public static final int EMIT_ONE_IN = 4;
	/** 同一扇门附近最多同时存在几只云（大伪云以外的云族合计，防止刷屏）。 */
	public static final int MAX_PER_PORTAL = 2;
	/** 统计"这扇门附近"的半径。 */
	public static final double PORTAL_NEIGHBOURHOOD = 8.0D;
	/** 出生点相对门方块的抬升：模型视觉悬在实体原点下方 0.667 格，抬 0.8 格云体就落在门内空里。 */
	public static final double SPAWN_Y_OFFSET = 0.8D;
	/**
	 * 吐出来的是黑吸伪云的概率（作者 2026-09-18：传送门偶尔吐黑的）——
	 * 1/6，其余 5/6 仍是普通小伪云。见闻录 UO-001 里"黑色个体"就是从这儿来的。
	 */
	public static final int BLACK_ONE_IN = 6;

	private SmallCloudEmitter() {
	}

	/**
	 * 由门方块在随机刻里调用：掷骰、挑出口侧、判并发上限，然后丢一只小伪云出来。
	 *
	 * @return 真的生成了一只就返回 true（自检脚本会用到）
	 */
	public static boolean tryEmit(ServerLevel level, BlockPos pos, BlockState state, RandomSource random) {
		if (random.nextInt(EMIT_ONE_IN) != 0) {
			return false;
		}

		// 门是竖着的一块平面：AXIS=X 表示门面横跨 X 轴、法线沿 Z；反之亦然
		Direction.Axis axis = state.hasProperty(BlockStateProperties.HORIZONTAL_AXIS)
				? state.getValue(BlockStateProperties.HORIZONTAL_AXIS)
				: Direction.Axis.X;
		Direction normal = axis == Direction.Axis.X ? Direction.NORTH : Direction.WEST;

		Direction exit = pickExitSide(level, pos, normal);
		if (exit == null) {
			return false; // 两侧都被堵住：这次算了
		}
		// 出生点尽量往外挪一格：云的碰撞箱是 4×4（元素里 modelWidth=4），
		// 紧贴门方块生成时箱子会压在门上，原版传送逻辑会把刚出生的云当场吸走。
		// 外面那格不通（门贴着墙）就退回紧贴生成，靠 mixin 里的"出场期不过门"兜底。
		BlockPos spawnPos = isPassable(level, pos.relative(exit, 2)) ? pos.relative(exit, 2) : pos.relative(exit);

		AABB neighbourhood = new AABB(pos).inflate(PORTAL_NEIGHBOURHOOD);
		List<SmallStangeCloudEntity> existing = level.getEntitiesOfClass(SmallStangeCloudEntity.class, neighbourhood);
		if (existing.size() >= MAX_PER_PORTAL) {
			return false;
		}

		// 偶尔吐黑的（作者 2026-09-18）。黑吸伪云继承自小伪云，所以上面那条并发上限把两种云一起算了。
		boolean black = random.nextInt(BLACK_ONE_IN) == 0;
		EntityType<? extends SmallStangeCloudEntity> type = black
				? McanomalyarchivesModEntities.BLACK_STANGE_CLOUD.get()
				: McanomalyarchivesModEntities.SMALL_STANGE_CLOUD.get();
		SmallStangeCloudEntity cloud = type.create(level);
		if (cloud == null) {
			return false;
		}

		cloud.moveTo(spawnPos.getX() + 0.5D, pos.getY() + SPAWN_Y_OFFSET, spawnPos.getZ() + 0.5D, 0.0F, 0.0F);
		// 出场方向 = 门面法线。**只通过朝向传递**：实体朝向会随生成包同步到客户端，
		// 于是客户端也能算出同一个方向，不需要额外的网络包（见 SmallStangeCloudEntity.headingFromYaw）。
		cloud.setYRot(SmallStangeCloudEntity.yawFor(exit.getStepX(), exit.getStepZ()));
		cloud.setYHeadRot(cloud.getYRot());
		if (!level.addFreshEntity(cloud)) return false;

		// 门口冒一下云气，像被咳出来
		level.sendParticles(ParticleTypes.CLOUD,
				pos.relative(exit).getX() + 0.5D, pos.getY() + 0.6D, pos.relative(exit).getZ() + 0.5D,
				8, 0.4D, 0.5D, 0.4D, 0.01D);
		return true;
	}

	/** 出口侧：优先取空气那一侧；两侧都通就随机挑一侧；都不通返回 null。 */
	private static Direction pickExitSide(ServerLevel level, BlockPos pos, Direction normal) {
		boolean firstPassable = isPassable(level, pos.relative(normal));
		boolean secondPassable = isPassable(level, pos.relative(normal.getOpposite()));
		if (firstPassable && secondPassable) {
			return level.random.nextBoolean() ? normal : normal.getOpposite();
		}
		if (firstPassable) {
			return normal;
		}
		if (secondPassable) {
			return normal.getOpposite();
		}
		return null;
	}

	private static boolean isPassable(ServerLevel level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		return state.getCollisionShape(level, pos).isEmpty() && state.getFluidState().isEmpty();
	}
}
