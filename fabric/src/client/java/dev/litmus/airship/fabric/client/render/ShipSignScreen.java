package dev.litmus.airship.fabric.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.litmus.airship.fabric.sync.ShipText;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import java.util.Arrays;

final class ShipSignScreen extends Screen {
    private final ShipText text;
    private final EditBox[] fields = new EditBox[4];

    ShipSignScreen(ShipText text) {
        super(Component.translatable("sign.edit"));
        this.text = text;
    }

    @Override protected void init() {
        int x = width/2-95, y = height/2-66;
        for (int i=0;i<4;i++) {
            var previous = fields[i]==null ? text.lines().get(i) : fields[i].getValue();
            fields[i] = addRenderableWidget(new EditBox(font,x,y+i*24,190,20,title));
            fields[i].setMaxLength(96);
            fields[i].setValue(previous);
        }
        setInitialFocus(fields[0]);
        addRenderableWidget(Button.builder(Component.translatable("gui.done"),b -> {
            var buf = PacketByteBufs.create();
            new ShipText(text.ship(),text.index(),false,Arrays.stream(fields).map(EditBox::getValue).toList()).write(buf);
            ClientPlayNetworking.send(ShipText.CHANNEL,buf);
            onClose();
        }).bounds(x,y+105,190,20).build());
    }

    @Override public void render(PoseStack stack,int x,int y,float partial) {
        renderBackground(stack);
        drawCenteredString(stack,font,title,width/2,height/2-82,0xffffff);
        super.render(stack,x,y,partial);
    }

    @Override public boolean isPauseScreen() { return false; }
}
