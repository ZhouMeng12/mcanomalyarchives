package net.mcreator.mcanomalyarchives.anomaly.sunshy;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.mcreator.mcanomalyarchives.init.FieldAnomalies;

public final class SunshyBlock extends DoublePlantBlock implements EntityBlock {
    public static final BooleanProperty DORMANT=BooleanProperty.create("dormant");
    public static final DirectionProperty FACING=HorizontalDirectionalBlock.FACING;
    public static final MapCodec<SunshyBlock> CODEC=simpleCodec(SunshyBlock::new);
    public SunshyBlock(Properties props){super(props);registerDefaultState(stateDefinition.any().setValue(HALF,DoubleBlockHalf.LOWER).setValue(DORMANT,false).setValue(FACING,Direction.WEST));}
    @Override public MapCodec<? extends DoublePlantBlock> codec(){return CODEC;}
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder){super.createBlockStateDefinition(builder);builder.add(DORMANT,FACING);}
    @Override public BlockEntity newBlockEntity(BlockPos pos,BlockState state){return state.getValue(HALF)==DoubleBlockHalf.LOWER?new SunshyBlockEntity(pos,state):null;}
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level,BlockState state,BlockEntityType<T> type){return !level.isClientSide&&type==FieldAnomalies.SUNSHY_TILE.get()?(l,p,s,t)->SunshyBlockEntity.tick(l,p,s,(SunshyBlockEntity)t):null;}
    @Override protected boolean canSurvive(BlockState state,LevelReader level,BlockPos pos){return state.getValue(HALF)==DoubleBlockHalf.UPPER?level.getBlockState(pos.below()).is(this):!level.getBlockState(pos.below()).isAir();}
    @Override public net.minecraft.world.level.material.PushReaction getPistonPushReaction(BlockState state){return net.minecraft.world.level.material.PushReaction.BLOCK;}
    @Override public int getFlammability(BlockState state,BlockGetter level,BlockPos pos,Direction face){return 0;}
}
