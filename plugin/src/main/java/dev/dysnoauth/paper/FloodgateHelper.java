/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package dev.dysnoauth.paper;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.wrapper.login.client.WrapperLoginClientLoginStart;
import io.netty.channel.Channel;
import io.netty.channel.ChannelHandler;
import io.netty.util.AttributeKey;
import org.geysermc.floodgate.api.player.FloodgatePlayer;

public class FloodgateHelper {

    protected boolean processFloodgateTasks(PacketReceiveEvent event, WrapperLoginClientLoginStart packet) {
        FloodgatePlayer floodgatePlayer = getFloodgatePlayer(event.getChannel());
        if (floodgatePlayer == null) {
            return true;
        }

        Channel channel = (Channel) event.getChannel();
        AttributeKey<String> kickMessageAttribute = AttributeKey.valueOf("floodgate-kick-message");
        String kickMessage = channel.attr(kickMessageAttribute).get();
        if (kickMessage != null) {
            event.getUser().closeConnection();
            return false;
        }

        String username = floodgatePlayer.getCorrectUsername();
        packet.setUsername(username);

        ChannelHandler floodgateHandler = channel.pipeline().get("floodgate_data_handler");
        if (floodgateHandler != null) {
            channel.pipeline().remove(floodgateHandler);
        }

        return true;
    }

    private FloodgatePlayer getFloodgatePlayer(Object channel) {
        AttributeKey<FloodgatePlayer> floodgateAttribute = AttributeKey.valueOf("floodgate-player");
        return ((Channel) channel).attr(floodgateAttribute).get();
    }
}
