/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package dev.dysnoauth.paper.protocol;

import io.netty.buffer.ByteBuf;
import io.netty.channel.Channel;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelPipeline;
import io.netty.handler.codec.MessageToByteEncoder;
import io.netty.handler.codec.MessageToMessageDecoder;

import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.IvParameterSpec;
import java.security.GeneralSecurityException;
import java.util.List;

/**
 * Installs AES/CFB8/NoPadding Netty cipher handlers directly on the channel pipeline without NMS reflection.
 */
public final class CipherHandlers {

    private static final String DECRYPT_NAME = "decrypt";
    private static final String ENCRYPT_NAME = "encrypt";

    private CipherHandlers() {
    }

    public static void enableEncryption(
            Channel channel,
            SecretKey decryptKey,
            byte[] decryptIv,
            SecretKey encryptKey,
            byte[] encryptIv
    ) throws GeneralSecurityException {
        Cipher decryptCipher = Cipher.getInstance("AES/CFB8/NoPadding");
        decryptCipher.init(Cipher.DECRYPT_MODE, decryptKey, new IvParameterSpec(decryptIv));

        Cipher encryptCipher = Cipher.getInstance("AES/CFB8/NoPadding");
        encryptCipher.init(Cipher.ENCRYPT_MODE, encryptKey, new IvParameterSpec(encryptIv));

        ChannelPipeline pipeline = channel.pipeline();
        if (pipeline.get(DECRYPT_NAME) == null) {
            String decryptTarget = findFirstHandler(pipeline, "splitter", "decompress", "decoder");
            if (decryptTarget != null) {
                pipeline.addBefore(decryptTarget, DECRYPT_NAME, new CipherDecoder(decryptCipher));
            } else {
                pipeline.addFirst(DECRYPT_NAME, new CipherDecoder(decryptCipher));
            }
        }
        if (pipeline.get(ENCRYPT_NAME) == null) {
            String encryptTarget = findFirstHandler(pipeline, "prepender", "compress", "encoder");
            if (encryptTarget != null) {
                pipeline.addBefore(encryptTarget, ENCRYPT_NAME, new CipherEncoder(encryptCipher));
            } else {
                pipeline.addFirst(ENCRYPT_NAME, new CipherEncoder(encryptCipher));
            }
        }
    }

    private static String findFirstHandler(ChannelPipeline pipeline, String... candidates) {
        for (String name : candidates) {
            if (pipeline.get(name) != null) {
                return name;
            }
        }
        return null;
    }

    public static final class CipherDecoder extends MessageToMessageDecoder<ByteBuf> {
        private final Cipher cipher;
        private byte[] heapBuf = new byte[0];

        public CipherDecoder(Cipher cipher) {
            this.cipher = cipher;
        }

        @Override
        protected void decode(ChannelHandlerContext ctx, ByteBuf in, List<Object> out) throws Exception {
            int readable = in.readableBytes();
            if (heapBuf.length < readable) {
                heapBuf = new byte[readable];
            }
            in.readBytes(heapBuf, 0, readable);
            ByteBuf decrypted = ctx.alloc().heapBuffer(cipher.getOutputSize(readable));
            int written = cipher.update(heapBuf, 0, readable, decrypted.array(), decrypted.arrayOffset());
            decrypted.writerIndex(written);
            out.add(decrypted);
        }
    }

    public static final class CipherEncoder extends MessageToByteEncoder<ByteBuf> {
        private final Cipher cipher;
        private byte[] inBuf = new byte[0];
        private byte[] outBuf = new byte[0];

        public CipherEncoder(Cipher cipher) {
            this.cipher = cipher;
        }

        @Override
        protected void encode(ChannelHandlerContext ctx, ByteBuf in, ByteBuf out) throws Exception {
            int readable = in.readableBytes();
            if (inBuf.length < readable) {
                inBuf = new byte[readable];
            }
            in.readBytes(inBuf, 0, readable);
            int outputSize = cipher.getOutputSize(readable);
            if (outBuf.length < outputSize) {
                outBuf = new byte[outputSize];
            }
            int written = cipher.update(inBuf, 0, readable, outBuf, 0);
            out.writeBytes(outBuf, 0, written);
        }
    }
}
