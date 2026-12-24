package fr.guetteur;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Décoration de Noël sculptée, posée au sol ou accrochée à un mur. */
public class DecorBlock extends Block {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;

    private final VoxelShape[] formes = new VoxelShape[4];
    private final boolean mural;
    /** Blocs d'air nécessaires, en comptant celui de la décoration. */
    private final int hauteur;

    /** @param b boîte (x1, y1, z1, x2, y2, z2) en seizièmes, façade au nord */
    public DecorBlock(Properties p, boolean mural, int hauteur, double... b) {
        super(p);
        this.mural = mural;
        this.hauteur = hauteur;
        this.formes[Direction.NORTH.get2DDataValue()] = box(b[0], b[1], b[2], b[3], b[4], b[5]);
        this.formes[Direction.SOUTH.get2DDataValue()] = box(16 - b[3], b[1], 16 - b[5], 16 - b[0], b[4], 16 - b[2]);
        this.formes[Direction.EAST.get2DDataValue()] = box(16 - b[5], b[1], b[0], 16 - b[2], b[4], b[3]);
        this.formes[Direction.WEST.get2DDataValue()] = box(b[2], b[1], 16 - b[3], b[5], b[4], 16 - b[0]);
        registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(FACING);
    }

    @Override
    protected VoxelShape getShape(BlockState etat, BlockGetter monde, BlockPos pos, CollisionContext contexte) {
        return this.formes[etat.getValue(FACING).get2DDataValue()];
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext c) {
        if (!this.mural) {
            for (int y = 1; y < this.hauteur; y++) {
                if (!c.getLevel().getBlockState(c.getClickedPos().above(y)).canBeReplaced()) {
                    return null;
                }
            }
            BlockState etat = defaultBlockState().setValue(FACING, c.getHorizontalDirection().getOpposite());
            return etat.canSurvive(c.getLevel(), c.getClickedPos()) ? etat : null;
        }
        // Le mur visé d'abord ; sinon celui que le joueur regarde, puis n'importe quel autre.
        for (Direction d : c.getNearestLookingDirections()) {
            if (d.getAxis().isHorizontal()) {
                BlockState etat = defaultBlockState().setValue(FACING, d.getOpposite());
                if (etat.canSurvive(c.getLevel(), c.getClickedPos())) {
                    return etat;
                }
            }
        }
        return null;
    }

    @Override
    protected boolean canSurvive(BlockState etat, LevelReader monde, BlockPos pos) {
        if (this.mural) {
            Direction mur = etat.getValue(FACING).getOpposite();
            return monde.getBlockState(pos.relative(mur)).isFaceSturdy(monde, pos.relative(mur), mur.getOpposite());
        }
        return canSupportCenter(monde, pos.below(), Direction.UP);
    }

    @Override
    protected BlockState updateShape(BlockState etat, Direction cote, BlockState voisin, LevelAccessor monde, BlockPos pos, BlockPos posVoisin) {
        return etat.canSurvive(monde, pos) ? etat : Blocks.AIR.defaultBlockState();
    }

    @Override
    protected BlockState rotate(BlockState etat, Rotation rotation) {
        return etat.setValue(FACING, rotation.rotate(etat.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState etat, Mirror miroir) {
        return etat.rotate(miroir.getRotation(etat.getValue(FACING)));
    }
}
