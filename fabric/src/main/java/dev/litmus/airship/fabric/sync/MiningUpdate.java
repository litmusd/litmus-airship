package dev.litmus.airship.fabric.sync;

import java.util.UUID;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

/** One local fracture per miner. Stage -1 removes that miner's overlay. */
public record MiningUpdate(UUID ship, long revision, int miner, int index, int stage) {
    public static final ResourceLocation CHANNEL = new ResourceLocation("litmus_airship","mining_v1");

    public void write(FriendlyByteBuf buf) {
        buf.writeUUID(ship).writeLong(revision).writeInt(miner).writeShort(index).writeByte(stage);
    }

    public static MiningUpdate read(FriendlyByteBuf buf) {
        if (buf.readableBytes()!=31) return null;
        var ship = buf.readUUID();
        long revision = buf.readLong();
        int miner = buf.readInt(), index = buf.readUnsignedShort(), stage = buf.readByte();
        if (revision<0 || index>=ShipImage.SIZE || stage < -1 || stage>9) return null;
        return new MiningUpdate(ship,revision,miner,index,stage);
    }
}
