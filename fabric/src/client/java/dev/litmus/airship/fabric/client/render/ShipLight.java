package dev.litmus.airship.fabric.client.render;

import java.util.ArrayDeque;
import java.util.Arrays;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.LightLayer;

/** Local mesh samples for the 16 × 4 × 16 deck plus one cell around every face. */
final class ShipLight {
    private static final int SIZE = 18 * 18 * 6;
    private final byte[] sky = new byte[SIZE], block = new byte[SIZE];

    private static int index(BlockPos p) {
        int x = p.getX()+9, y = p.getY()+1, z = p.getZ()+9;
        return x<0 || x>=18 || y<0 || y>=6 || z<0 || z>=18 ? -1 : (y*18+z)*18+x;
    }

    ShipLight(ShipLocalBlockView view) {
        var sources = new ArrayDeque<BlockPos>();
        var opaque = new boolean[SIZE];
        for (int x=-9;x<=8;x++) for (int z=-9;z<=8;z++) {
            byte daylight = 15;
            for (int y=4;y>=-1;y--) {
                var pos = new BlockPos(x,y,z);
                var state = view.getBlockState(pos);
                int i = index(pos);
                opaque[i] = state.getLightBlock(view,pos)>=15;
                if (opaque[i]) daylight = 0;
                sky[i] = daylight;
                block[i] = (byte)state.getLightEmission();
                if (block[i]>0) sources.add(pos);
            }
        }
        while (!sources.isEmpty()) {
            var pos = sources.remove();
            int level = block[index(pos)]-1;
            if (level<=0) continue;
            for (var direction : Direction.values()) {
                var next = pos.relative(direction);
                int i = index(next);
                if (i<0 || opaque[i] || block[i]>=level) continue;
                block[i] = (byte)level;
                sources.add(next);
            }
        }
    }

    int sample(LightLayer layer, BlockPos pos) {
        int i = index(pos);
        if (layer==LightLayer.SKY) return i<0 ? 15 : sky[i];
        return i<0 ? 0 : block[i];
    }

    boolean matches(ShipLight other) {
        return other!=null && Arrays.equals(block,other.block) && Arrays.equals(sky,other.sky);
    }
}
