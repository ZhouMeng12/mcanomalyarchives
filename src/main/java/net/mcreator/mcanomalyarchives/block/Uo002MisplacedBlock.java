package net.mcreator.mcanomalyarchives.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

/** Slowly converts nearby ordinary blocks into the overlapping UO-002 material. */
public final class Uo002MisplacedBlock extends Block {
	public Uo002MisplacedBlock() {
		super(BlockBehaviour.Properties.of().sound(SoundType.STONE).strength(1.5f, 6.0f).randomTicks());
	}

    @Override public void onPlace(BlockState state,net.minecraft.world.level.Level level,BlockPos pos,BlockState previous,boolean moving){
        super.onPlace(state,level,pos,previous,moving);
        if(!level.isClientSide && !previous.is(this))level.scheduleTick(pos,this,200+level.random.nextInt(101));
    }
    @Override public void randomTick(BlockState state,ServerLevel level,BlockPos pos,RandomSource random){
        if(!level.getBlockTicks().hasScheduledTick(pos,this))level.scheduleTick(pos,this,200+random.nextInt(101));
    }
    @Override public void tick(BlockState state,ServerLevel level,BlockPos pos,RandomSource random){
        if(net.mcreator.mcanomalyarchives.anomaly.rewind.RewindService.frozen(level,pos)){level.scheduleTick(pos,this,20);return;}
        spread(state,level,pos,random);
        if(level.getBlockState(pos).is(this))level.scheduleTick(pos,this,200+random.nextInt(101));
    }

	private void spread(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		// One face every 10–15 seconds, never an air gap or unloaded neighbour.
		BlockPos target = pos.relative(Direction.values()[random.nextInt(Direction.values().length)]);
		if (!level.hasChunkAt(target)) return;
		BlockState neighbor = level.getBlockState(target);
		if (neighbor.isAir() || neighbor.hasBlockEntity() || neighbor.getDestroySpeed(level, target) < 0.0F
				|| !neighbor.getFluidState().isEmpty() || neighbor.getBlock() instanceof FallingBlock
				|| neighbor.is(this)) return;
		if (level.setBlock(target, defaultBlockState(), Block.UPDATE_ALL)) {
            net.mcreator.mcanomalyarchives.codex.ArchiveAdvancements.blockInfected(level, target);
            net.mcreator.mcanomalyarchives.audio.AnomalyAudio.play(level,target,"infection",net.minecraft.sounds.SoundSource.BLOCKS,.35f,.8f);
        }
	}
}
