package dev.litmus.airship.fabric.sync;

import java.util.UUID;
import net.minecraft.core.Direction;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

public record EditRequest(UUID ship, long revision, int index, Direction face, boolean place) {
    public static final ResourceLocation CHANNEL = new ResourceLocation("litmus_airship","edit_v1");

    public void write(FriendlyByteBuf buf) {
        buf.writeUUID(ship).writeLong(revision).writeShort(index).writeByte(face.ordinal()).writeBoolean(place);
    }

    public static EditRequest read(FriendlyByteBuf buf) {
        if (buf.readableBytes()!=28) return null;
        var id = buf.readUUID();
        long revision = buf.readLong();
        int i = buf.readUnsignedShort(), face = buf.readUnsignedByte(), action = buf.readUnsignedByte();
        if (revision<0 || i>=ShipImage.SIZE || face>=6 || action>1) return null;
        return new EditRequest(id,revision,i,Direction.values()[face],action==1);
    }
}
