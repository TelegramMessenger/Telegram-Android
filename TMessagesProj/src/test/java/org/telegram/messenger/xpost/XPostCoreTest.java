package org.telegram.messenger.xpost;

import static org.junit.Assert.*;

import org.junit.Test;
import org.telegram.ui.Components.WebPlayerView;

import java.io.OutputStream;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

public class XPostCoreTest {
    @Test
    public void urlParserTokenParserAndSelector() {
        XPostModels.XPostReference r = XPostUrlParser.parse("https://x.com/__space_cat__/status/2125828929290408246/video/1?s=20");
        assertNotNull(r);
        assertEquals("2125828929290408246", r.tweetId);
        assertEquals(Integer.valueOf(1), r.mediaIndex);
        assertNull(XPostUrlParser.parse("https://notx.com/alice/status/123"));
        assertEquals("6dq1a2xwd93", XPostSyndicationClient.computeToken("20"));
        assertEquals("55ihl5nfr3a", XPostSyndicationClient.computeToken("2125828929290408246"));

        String json = "{\"id_str\":\"2125828929290408246\",\"lang\":\"ar\",\"text\":\"🚀 A &amp; B @bob https://t.co/s\",\"display_text_range\":[0,16],"
                + "\"user\":{\"name\":\"Space Cat\",\"screen_name\":\"__space_cat__\",\"is_blue_verified\":true},"
                + "\"entities\":{\"user_mentions\":[{\"screen_name\":\"bob\",\"indices\":[12,16]}]},"
                + "\"mediaDetails\":[{\"type\":\"video\",\"media_url_https\":\"https://pbs.twimg.com/p.jpg\",\"url\":\"https://t.co/s\","
                + "\"original_info\":{\"width\":1280,\"height\":720},\"video_info\":{\"duration_millis\":9000,\"variants\":["
                + "{\"content_type\":\"application/x-mpegURL\",\"url\":\"https://video.twimg.com/pl.m3u8?tag=12\"},"
                + "{\"content_type\":\"video/mp4\",\"bitrate\":2176000,\"url\":\"https://video.twimg.com/vid/avc1/1280x720/v.mp4?tag=12\"},"
                + "{\"content_type\":\"video/mp4\",\"bitrate\":9000000,\"url\":\"https://video.twimg.com/vid/avc1/3840x2160/4k.mp4?tag=12\"}]}}]}";
        XPostModels.XPost post = XPostSyndicationParser.parse(json);
        assertNotNull(post);
        assertTrue(post.isRtl && post.isVerified);
        assertEquals("🚀 A & B @bob", post.plainText);
        assertEquals("@bob", post.plainText.substring(post.entities.get(0).utf16Start, post.entities.get(0).utf16End));
        XPostModels.XSelectedVideo sel = XVideoVariantSelector.selectPrimaryVideo(post, 1, true);
        assertEquals("https://video.twimg.com/vid/avc1/1280x720/v.mp4?tag=12", sel.streamUrl);
        assertEquals("https://video.twimg.com/pl.m3u8?tag=12", sel.fallbackHlsUrl);

        boolean[] tomb = new boolean[1];
        assertNull(XPostSyndicationParser.parse("{\"__typename\":\"TweetTombstone\"}", tomb));
        assertTrue(tomb[0]);
        assertTrue(WebPlayerView.isDirectMp4Url("https://video.twimg.com/vid/720x720/x.mp4?tag=12"));
        assertTrue(WebPlayerView.isDirectHlsUrl("https://video.twimg.com/pl/m.m3u8?v=1"));
        assertTrue(WebPlayerView.isTweetGifUrl("https://video.twimg.com/tweet_video/a.mp4"));
    }

    @Test
    public void clientCachesAndDeduplicates() throws Exception {
        AtomicInteger hits = new AtomicInteger(0);
        CountDownLatch entered = new CountDownLatch(1), release = new CountDownLatch(1);
        ServerSocket srv = new ServerSocket(0, 8, InetAddress.getByName("127.0.0.1"));
        Thread server = new Thread(() -> {
            while (!srv.isClosed()) {
                try (Socket s = srv.accept()) {
                    hits.incrementAndGet(); entered.countDown(); release.await();
                    byte[] b = "{\"id_str\":\"12345\",\"text\":\"hi\",\"user\":{\"name\":\"A\",\"screen_name\":\"a\"}}".getBytes(StandardCharsets.UTF_8);
                    OutputStream os = s.getOutputStream();
                    os.write(("HTTP/1.1 200 OK\r\nContent-Type: application/json\r\nContent-Length: " + b.length + "\r\nConnection: close\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
                    os.write(b); os.flush();
                } catch (Exception ignore) {}
            }
        });
        server.setDaemon(true); server.start();
        try {
            XPostSyndicationClient c = new XPostSyndicationClient("http://127.0.0.1:" + srv.getLocalPort(), 16, 60_000, 10_000, 5_000);
            ExecutorService pool = Executors.newFixedThreadPool(2);
            Future<XPostModels.XPost> f1 = pool.submit(() -> c.fetchSync("12345", "en"));
            entered.await();
            Future<XPostModels.XPost> f2 = pool.submit(() -> c.fetchSync("12345", "en"));
            Thread.sleep(40); release.countDown();
            assertNotNull(f1.get()); assertNotNull(f2.get()); assertNotNull(c.getCached("12345"));
            assertEquals(1, hits.get());
            pool.shutdownNow();
        } finally { srv.close(); }
    }
}
