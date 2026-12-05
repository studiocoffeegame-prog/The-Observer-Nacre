package net.mcreator.theobserver.mirror;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;
import net.mcreator.theobserver.horror.TerminalSignal;

/** A local optical instrument. No frame is stored in the block or its NBT. */
public final class SilverMirrorBlock extends Block implements EntityBlock {
    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
    private static final VoxelShape NORTH = box(0,0,11,16,16,14);
    private static final VoxelShape EAST = box(2,0,0,5,16,16);
    private static final VoxelShape SOUTH = box(0,0,2,16,16,5);
    private static final VoxelShape WEST = box(11,0,0,14,16,16);

    public SilverMirrorBlock(BlockBehaviour.Properties properties) {
        super(properties.sound(SoundType.GLASS).strength(.8f).noOcclusion());
        registerDefaultState(stateDefinition.any().setValue(FACING,Direction.NORTH));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b) { b.add(FACING); }
    @Override public BlockState getStateForPlacement(BlockPlaceContext c) {
        return defaultBlockState().setValue(FACING,c.getHorizontalDirection().getOpposite());
    }
    @Override public BlockState rotate(BlockState state,Rotation r){return state.setValue(FACING,r.rotate(state.getValue(FACING)));}
    @Override public BlockState mirror(BlockState state,Mirror m){return rotate(state,m.getRotation(state.getValue(FACING)));}
    @Override public VoxelShape getShape(BlockState state,BlockGetter level,BlockPos pos,CollisionContext context){
        return switch(state.getValue(FACING)){case EAST->EAST;case SOUTH->SOUTH;case WEST->WEST;default->NORTH;};
    }
    @Override public BlockEntity newBlockEntity(BlockPos pos,BlockState state){return new SilverMirrorEntity(pos,state);}
    @Override protected InteractionResult useItemOn(ItemStack stack,BlockState state,Level l,BlockPos pos,Player p,InteractionHand hand,BlockHitResult hit){
        return enter(pos,p);
    }
    @Override protected InteractionResult useWithoutItem(BlockState state,Level l,BlockPos pos,Player p,BlockHitResult hit){
        return enter(pos,p);
    }
    private InteractionResult enter(BlockPos pos,Player player){
        if(player instanceof ServerPlayer p){
            TerminalSignal.send(p,"mirror",Long.toString(pos.asLong()));
            TerminalSignal.send(p,"audio","GLASS_TAP "+(pos.getX()+.5)+" "+(pos.getY()+.5)+" "+(pos.getZ()+.5));
        }
        return InteractionResult.SUCCESS;
    }
}
