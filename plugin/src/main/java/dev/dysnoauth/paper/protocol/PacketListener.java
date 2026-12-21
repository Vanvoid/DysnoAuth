/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package dev.dysnoauth.paper.protocol;

import com.github.retrooper.packetevents.event.PacketListenerAbstract;
import com.github.retrooper.packetevents.event.PacketListenerPriority;
import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import dev.dysnoauth.paper.PaperListeners;

public class PacketListener extends PacketListenerAbstract {
    private final PaperListeners delegate;

    public PacketListener(PaperListeners delegate) {
        super(PacketListenerPriority.HIGHEST);
        this.delegate = delegate;
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (event.isCancelled()) return;
        var type = event.getPacketType();
        if (type != PacketType.Login.Client.LOGIN_START
                && type != PacketType.Login.Client.ENCRYPTION_RESPONSE
                && type != PacketType.Login.Client.OPTIONS_APPLIED) {
            return;
        }

        delegate.onPacketReceive(event);
    }
}
