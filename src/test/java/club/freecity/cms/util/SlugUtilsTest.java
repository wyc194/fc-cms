package club.freecity.cms.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class SlugUtilsTest {

    @Test
    @DisplayName("fromTitle：中文标题原样保留并追加随机后缀")
    void fromTitle_keepsChineseAndAddsSuffix() {
        String slug = SlugUtils.fromTitle("Java 21 虚拟线程");
        assertThat(slug).matches("^java-21-虚拟线程-[A-Za-z0-9]{6}$");
    }

    @Test
    @DisplayName("fromTitle：纯符号标题回退为日期-后缀")
    void fromTitle_pureSymbolTitleFallsBackToDate() {
        String slug = SlugUtils.fromTitle("!!!###___");
        assertThat(slug).matches("^\\d{8}-[A-Za-z0-9]{6}$");
    }

    @Test
    @DisplayName("fromTitle：超长标题截断到 60 字符后仍带后缀")
    void fromTitle_truncatesLongTitle() {
        String slug = SlugUtils.fromTitle("长".repeat(80));
        // 标题段 60 + 连字符 + 后缀 6 = 67
        assertThat(slug).hasSize(67);
        assertThat(slug).matches("^长{60}-[A-Za-z0-9]{6}$");
    }

    @Test
    @DisplayName("normalize：手填值保留中文，清洗非法字符，不加后缀")
    void normalize_keepsChinese() {
        assertThat(SlugUtils.normalize("  Hello 世界!  ")).isEqualTo("hello-世界");
        assertThat(SlugUtils.normalize("我的文章/第一篇")).isEqualTo("我的文章-第一篇");
        assertThat(SlugUtils.normalize("")).isEmpty();
        assertThat(SlugUtils.normalize(null)).isEmpty();
    }

    @Test
    @DisplayName("normalize：超长截断到上限并修整首尾连字符")
    void normalize_truncates() {
        assertThat(SlugUtils.normalize("a".repeat(150))).hasSize(120);
        assertThat(SlugUtils.normalize("--abc--")).isEqualTo("abc");
    }

    @Test
    @DisplayName("withRandomSuffix：冲突改写时保留语义段并追加字母开头的后缀，总长不超上限")
    void withRandomSuffix_appendsSuffixWithinLimit() {
        String result = SlugUtils.withRandomSuffix("x".repeat(130));
        assertThat(result.length()).isLessThanOrEqualTo(120);
        assertThat(result).matches("^x+-[A-Za-z][A-Za-z0-9]{5}$");

        assertThat(SlugUtils.withRandomSuffix("my-post")).matches("^my-post-[A-Za-z][A-Za-z0-9]{5}$");
    }

    @Test
    @DisplayName("fromTitle：两次生成后缀不同（随机性）")
    void fromTitle_randomSuffixDiffers() {
        assertThat(SlugUtils.fromTitle("测试")).isNotEqualTo(SlugUtils.fromTitle("测试"));
    }
}
