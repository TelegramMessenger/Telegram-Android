package org.telegram.ui.web;

import static org.junit.Assert.*;

import org.junit.Test;
import org.telegram.messenger.xpost.XPostModels;
import org.telegram.messenger.xpost.XPostSyndicationParser;
import org.telegram.tgnet.TLRPC;
import org.telegram.tgnet.tl.TL_iv;

public class XInstantViewBuilderTest {
    @Test
    public void buildsInstantViewWithCollageEmbedAndWebPhoto() {
        String json = "{\"id_str\":\"2125828929290408246\",\"lang\":\"ar\",\"text\":\"Watch @alice\","
                + "\"user\":{\"name\":\"Space Cat\",\"screen_name\":\"__space_cat__\",\"is_blue_verified\":true},"
                + "\"entities\":{\"user_mentions\":[{\"screen_name\":\"alice\",\"indices\":[6,12]}]},"
                + "\"mediaDetails\":[{\"type\":\"photo\",\"media_url_https\":\"https://pbs.twimg.com/1.jpg\",\"original_info\":{\"width\":800,\"height\":600}},"
                + "{\"type\":\"photo\",\"media_url_https\":\"https://pbs.twimg.com/2.jpg\",\"original_info\":{\"width\":800,\"height\":600}},"
                + "{\"type\":\"video\",\"media_url_https\":\"https://pbs.twimg.com/p.jpg\",\"original_info\":{\"width\":1280,\"height\":720},"
                + "\"video_info\":{\"duration_millis\":9000,\"variants\":[{\"content_type\":\"video/mp4\",\"bitrate\":2176000,\"url\":\"https://video.twimg.com/vid/1280x720/v.mp4?tag=12\"}]}}],"
                + "\"favorite_count\":1500,\"conversation_count\":42}";
        XPostModels.XPost post = XPostSyndicationParser.parse(json);
        assertNotNull(post);
        TLRPC.TL_webPage wp = XInstantViewBuilder.build(post, "https://x.com/__space_cat__/status/2125828929290408246");
        assertEquals("X", wp.site_name);
        assertTrue(wp.cached_page.web && wp.cached_page.rtl && WebInstantView.instants.containsKey(wp));
        assertEquals(3, wp.cached_page.photos.size());
        boolean collage = false, embed = false;
        for (TL_iv.PageBlock b : wp.cached_page.blocks) {
            if (b instanceof TL_iv.pageBlockCollage) collage = true;
            if (b instanceof TL_iv.pageBlockEmbed) embed = ((TL_iv.pageBlockEmbed) b).poster_photo_id < 0;
        }
        assertTrue(collage && embed);
    }
}
