package dev.litmus.airship.fabric.sync;

import java.util.UUID;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

public record SpawnerView(UUID ship,int index,String type,boolean active) {
    public static final ResourceLocation CHANNEL = new ResourceLocation("litmus_airship","spawner_v1");

    public void write(FriendlyByteBuf buf) {
        buf.writeUUID(ship).writeShort(index).writeBoolean(active);
        buf.writeUtf(type,96);
    }

    public static SpawnerView read(FriendlyByteBuf buf) {
        if (buf.readableBytes()<20 || buf.readableBytes()>116) return null;
        try {
            var id = buf.readUUID();
            int i = buf.readUnsignedShort(), flag = buf.readUnsignedByte();
            String type = buf.readUtf(96);
            if (i>=ShipImage.SIZE || flag>1 || buf.isReadable()
                    || !type.isEmpty() && ResourceLocation.tryParse(type)==null) return null;
            return new SpawnerView(id,i,type,flag==1);
        } catch (RuntimeException invalid) { return null; }
    }
}
