package club.freecity.cms.util;

import org.springframework.util.StringUtils;

import java.security.SecureRandom;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/**
 * slug 生成与规范化：标题原文（中文保留）+ 随机后缀，语义化且防枚举。
 */
public final class SlugUtils {

    /** slug 总长度上限，与 article.slug 列定义一致 */
    public static final int MAX_SLUG_LENGTH = 120;
    /** 自动生成时标题段最大长度 */
    public static final int TITLE_PART_MAX_LENGTH = 60;

    private static final int SUFFIX_LENGTH = 6;
    private static final String BASE62 = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";
    private static final SecureRandom RANDOM = new SecureRandom();

    private SlugUtils() {
    }

    /** 由标题生成：语义段截 60 字符 + 随机后缀；纯符号标题回退日期。 */
    public static String fromTitle(String title) {
        String base = clean(title);
        if (!StringUtils.hasText(base)) {
            base = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE);
        }
        if (base.length() > TITLE_PART_MAX_LENGTH) {
            base = base.substring(0, TITLE_PART_MAX_LENGTH).replaceAll("-+$", "");
        }
        return withRandomSuffix(base);
    }

    /** 基础串追加随机后缀（冲突改写用），超长先截断。 */
    public static String withRandomSuffix(String base) {
        String cleaned = clean(base);
        if (!StringUtils.hasText(cleaned)) {
            cleaned = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE);
        }
        int maxBase = MAX_SLUG_LENGTH - SUFFIX_LENGTH - 1;
        if (cleaned.length() > maxBase) {
            cleaned = cleaned.substring(0, maxBase).replaceAll("-+$", "");
        }
        return cleaned + "-" + randomSuffix();
    }

    /** 规范化手填 slug：保留中文/字母/数字，其余折叠为连字符并截断；不加后缀。 */
    public static String normalize(String input) {
        String base = clean(input);
        if (base.length() > MAX_SLUG_LENGTH) {
            base = base.substring(0, MAX_SLUG_LENGTH).replaceAll("-+$", "");
        }
        return base;
    }

    /** 小写化，保留字母（含中文）与数字，其余折叠为单连字符。 */
    private static String clean(String input) {
        if (input == null) {
            return "";
        }
        return input.toLowerCase()
                .replaceAll("[^\\p{L}\\p{N}]+", "-")
                .replaceAll("-{2,}", "-")
                .replaceAll("^-|-$", "");
    }

    /** base62 随机串，首字符固定为字母，确保后缀不会是纯数字。 */
    private static String randomSuffix() {
        StringBuilder sb = new StringBuilder(SUFFIX_LENGTH);
        sb.append(BASE62.charAt(RANDOM.nextInt(52)));
        for (int i = 1; i < SUFFIX_LENGTH; i++) {
            sb.append(BASE62.charAt(RANDOM.nextInt(BASE62.length())));
        }
        return sb.toString();
    }
}
