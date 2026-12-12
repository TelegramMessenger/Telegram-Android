package org.telegram.tgnet;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class BotInlineMessageTest {

    @Test
    public void mediaAutoPreservesCaptionPosition() {
        TLRPC.TL_botInlineMessageMediaAuto media = new TLRPC.TL_botInlineMessageMediaAuto();
        media.message = "Caption";
        for (boolean above : new boolean[]{true, false}) {
            media.invert_media = above;
            SerializedData out = new SerializedData();
            media.serializeToStream(out);

            SerializedData in = new SerializedData(out.toByteArray());
            TLRPC.BotInlineMessage copy = TLRPC.BotInlineMessage.TLdeserialize(in, in.readInt32(true), true);
            assertEquals(above ? TLObject.FLAG_3 : 0, copy.flags);
            assertEquals(above, copy.invert_media);
        }
    }
}
