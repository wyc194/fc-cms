package club.freecity.cms.util;

import org.springframework.util.StringUtils;
import org.springframework.web.util.HtmlUtils;

import java.util.List;

/**
 * 极简 RSS 2.0 构建器，用户文本统一 HTML 转义。
 */
public final class RssFeedBuilder {

    private RssFeedBuilder() {
    }

    /** 单条订阅项；link 为编码后的绝对地址，pubDate 为 RFC 1123 格式。 */
    public record Item(String title, String link, String description, String pubDate) {
    }

    /** 构建完整 RSS 2.0 文档 */
    public static String build(String title, String link, String description,
                               String language, List<Item> items) {
        StringBuilder sb = new StringBuilder(1024);
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
          .append("<rss version=\"2.0\">\n")
          .append("  <channel>\n")
          .append("    <title>").append(esc(title)).append("</title>\n")
          .append("    <link>").append(esc(link)).append("</link>\n")
          .append("    <description>").append(esc(description)).append("</description>\n");
        if (StringUtils.hasText(language)) {
            sb.append("    <language>").append(esc(language)).append("</language>\n");
        }
        if (items != null) {
            for (Item item : items) {
                sb.append("    <item>\n")
                  .append("      <title>").append(esc(item.title())).append("</title>\n")
                  .append("      <link>").append(esc(item.link())).append("</link>\n")
                  .append("      <guid isPermaLink=\"true\">").append(esc(item.link())).append("</guid>\n");
                if (StringUtils.hasText(item.description())) {
                    sb.append("      <description>").append(esc(item.description())).append("</description>\n");
                }
                if (StringUtils.hasText(item.pubDate())) {
                    sb.append("      <pubDate>").append(esc(item.pubDate())).append("</pubDate>\n");
                }
                sb.append("    </item>\n");
            }
        }
        sb.append("  </channel>\n")
          .append("</rss>");
        return sb.toString();
    }

    private static String esc(String s) {
        return HtmlUtils.htmlEscape(s == null ? "" : s, "UTF-8");
    }
}
