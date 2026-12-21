/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package dev.dysnoauth.paper.features;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.protocol.component.ComponentTypes;
import com.github.retrooper.packetevents.protocol.item.ItemStack;
import com.github.retrooper.packetevents.protocol.item.type.ItemTypes;
import com.github.retrooper.packetevents.protocol.nbt.NBTCompound;
import com.github.retrooper.packetevents.protocol.nbt.NBTInt;
import com.github.retrooper.packetevents.protocol.player.ClientVersion;
import com.github.retrooper.packetevents.protocol.player.User;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerHeldItemChange;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerMapData;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSetSlot;
import org.bukkit.World;
import org.bukkit.entity.Player;
import dev.dysnoauth.common.AuthenticDysnoAuth;
import dev.dysnoauth.common.image.AuthenticImageProjector;

import java.awt.image.BufferedImage;
import java.util.Collections;

/**
 * Native PacketEvents-based QR map projector for TOTP 2FA on Paper 26.x without Protocolize.
 */
public class PaperImageProjector extends AuthenticImageProjector<Player, World> {

    public PaperImageProjector(AuthenticDysnoAuth<Player, World> plugin) {
        super(plugin);
    }

    @Override
    public void enable() {
        // No external module registration needed; uses PacketEvents directly.
    }

    @Override
    public void project(BufferedImage image, Player player) {
        User peUser = PacketEvents.getAPI().getPlayerManager().getUser(player);
        if (peUser == null) return;

        ItemStack.Builder builder = ItemStack.builder()
                .type(ItemTypes.FILLED_MAP)
                .amount(1)
                .user(peUser);

        if (peUser.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_20_5)) {
            builder.component(ComponentTypes.MAP_ID, 0);
        } else {
            NBTCompound tag = new NBTCompound();
            tag.setTag("map", new NBTInt(0));
            builder.nbt(tag);
        }

        ItemStack mapItem = builder.build();

        if (image.getWidth() != 128 || image.getHeight() != 128) {
            BufferedImage resized = new BufferedImage(128, 128, BufferedImage.TYPE_INT_ARGB);
            var graphics = resized.createGraphics();
            graphics.drawImage(image, 0, 0, 128, 128, 0, 0, image.getWidth(), image.getHeight(), null);
            graphics.dispose();
            image = resized;
        }

        int[] pixels = image.getRGB(0, 0, 128, 128, null, 0, 128);
        byte[] data = new byte[pixels.length];
        for (int i = 0; i < pixels.length; i++) {
            // Map palette color indices: 116 = dark black, 34/56 = light background
            data[i] = (byte) ((pixels[i] & 0x00FFFFFF) == 0 ? 116 : 34);
        }

        var pm = PacketEvents.getAPI().getPlayerManager();
        pm.sendPacket(player, new WrapperPlayServerSetSlot(0, 0, 36, mapItem));
        pm.sendPacket(player, new WrapperPlayServerHeldItemChange(0));
        pm.sendPacket(player, new WrapperPlayServerMapData(
                0,
                (byte) 0,
                false,
                true,
                Collections.emptyList(),
                128,
                128,
                0,
                0,
                data
        ));
    }

    @Override
    public boolean canProject(Player player) {
        User peUser = PacketEvents.getAPI().getPlayerManager().getUser(player);
        return peUser != null && peUser.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_13);
    }
}
