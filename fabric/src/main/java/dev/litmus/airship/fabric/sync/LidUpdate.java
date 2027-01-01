package dev.litmus.airship.fabric.sync;

import java.util.UUID;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

/** A visible chest lid, independent of the private vanilla inventory menu. */
public record LidUpdate(UUID ship, int index, boolean open) {
    public static final ResourceLocation CHANNEL = new ResourceLocation("litmus_airship","lid_v1");

    public void write(FriendlyByteBuf buf) {
        buf.writeUUID(ship).writeShort(index).writeBoolean(open);
    }

    public static LidUpdate read(FriendlyByteBuf buf) {
        if (buf.readableBytes()!=19) return null;
        var id = buf.readUUID();
        int index = buf.readUnsignedShort(), action = buf.readUnsignedByte();
        if (index>=ShipImage.SIZE || action>1) return null;
        return new LidUpdate(id,index,action==1);
    }
}
