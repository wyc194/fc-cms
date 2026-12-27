package club.freecity.cms.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class RssFeedBuilderTest {

    @Test
    @DisplayName("构建包含频道信息与条目的合法 RSS 结构")
    void build_containsChannelAndItems() {
        String xml = RssFeedBuilder.build(
                "我的博客", "https://example.com/", "站点描述", "zh-cn",
                List.of(new RssFeedBuilder.Item("文章标题", "https://example.com/article/a-1", "摘要", "Mon, 05 Jan 2026 10:00:00 +0800")));

        assertThat(xml).startsWith("<?xml version=\"1.0\" encoding=\"UTF-8\"?>");
        assertThat(xml).contains("<rss version=\"2.0\">");
        assertThat(xml).contains("<title>我的博客</title>");
        assertThat(xml).contains("<language>zh-cn</language>");
        assertThat(xml).contains("<title>文章标题</title>");
        assertThat(xml).contains("<link>https://example.com/article/a-1</link>");
        assertThat(xml).contains("<pubDate>Mon, 05 Jan 2026 10:00:00 +0800</pubDate>");
        assertThat(xml).endsWith("</rss>");
    }

    @Test
    @DisplayName("用户文本中的 XML 特殊字符被转义，防止破坏结构")
    void build_escapesUserText() {
        String xml = RssFeedBuilder.build(
                "T<itle> & \"Co\"", "https://example.com/", "站点描述", "zh-cn",
                List.of(new RssFeedBuilder.Item("<script>alert(1)</script>", "https://e.com/a", "a<b", "")));

        assertThat(xml).contains("T&lt;itle&gt; &amp; &quot;Co&quot;");
        assertThat(xml).contains("&lt;script&gt;alert(1)&lt;/script&gt;");
        assertThat(xml).doesNotContain("<script>");
        // 条目级空描述与空 pubDate 不输出对应节点
        assertThat(xml).doesNotContain("<description></description>");
        assertThat(xml).doesNotContain("<pubDate></pubDate>");
    }
}
