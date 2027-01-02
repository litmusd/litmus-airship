package dev.litmus.airship.fabric.sync;

import java.util.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

public record ShipText(UUID ship, int index, boolean edit, List<String> lines) {
    public static final ResourceLocation CHANNEL = new ResourceLocation("litmus_airship","text_v1");

    public ShipText {
        lines = List.copyOf(lines);
        if (lines.size()!=4 || lines.stream().anyMatch(s -> s.length()>96) || index<0 || index>=ShipImage.SIZE)
            throw new IllegalArgumentException("Invalid ship sign");
    }

    public void write(FriendlyByteBuf buf) {
        buf.writeUUID(ship).writeShort(index).writeBoolean(edit);
        for (var line : lines) buf.writeUtf(line,96);
    }

    public static ShipText read(FriendlyByteBuf buf) {
        if (buf.readableBytes()<23 || buf.readableBytes()>1200) return null;
        try {
            var ship = buf.readUUID();
            int index = buf.readUnsignedShort(), edit = buf.readUnsignedByte();
            if (index>=ShipImage.SIZE || edit>1) return null;
            var lines = new ArrayList<String>();
            for (int i=0;i<4;i++) lines.add(buf.readUtf(96));
            return buf.isReadable() ? null : new ShipText(ship,index,edit==1,lines);
        } catch (IndexOutOfBoundsException | io.netty.handler.codec.DecoderException malformed) {
            return null;
        }
    }
}
