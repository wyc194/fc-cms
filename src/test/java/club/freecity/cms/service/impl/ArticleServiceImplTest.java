package club.freecity.cms.service.impl;

import club.freecity.cms.common.TenantContext;
import club.freecity.cms.dto.ArticleDto;
import club.freecity.cms.entity.Article;
import club.freecity.cms.entity.Category;
import club.freecity.cms.exception.BusinessException;
import club.freecity.cms.repository.ArticleRepository;
import club.freecity.cms.repository.CategoryRepository;
import club.freecity.cms.repository.TagRepository;
import club.freecity.cms.service.CategoryService;
import club.freecity.cms.service.TagService;
import club.freecity.cms.service.TenantQuotaService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentMatchers;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.domain.Specification;

import java.util.Collections;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ArticleServiceImplTest {

    @Mock
    private ArticleRepository articleRepository;
    @Mock
    private CategoryService categoryService;
    @Mock
    private CategoryRepository categoryRepository;
    @Mock
    private TagRepository tagRepository;
    @Mock
    private TagService tagService;
    @Mock
    private TenantQuotaService tenantQuotaService;

    @InjectMocks
    private ArticleServiceImpl articleService;

    private Article testArticle;
    private ArticleDto testArticleDto;

    @BeforeEach
    void setUp() {
        testArticle = new Article();
        testArticle.setId(1L);
        testArticle.setTitle("Test Title");
        testArticle.setContent("Test Content");
        testArticle.setPublished(true);

        testArticleDto = new ArticleDto();
        testArticleDto.setId(1L);
        testArticleDto.setTitle("Test Title");
        testArticleDto.setContent("Test Content");
    }

    @Test
    @DisplayName("根据ID获取文章 - 成功")
    void getArticleById_Success() {
        // Arrange
        when(articleRepository.findById(1L)).thenReturn(Optional.of(testArticle));

        // Act
        ArticleDto result = articleService.getArticleById(1L);

        // Assert
        assertThat(result).isNotNull();
        assertThat(result.getTitle()).isEqualTo("Test Title");
        verify(articleRepository).findById(1L);
    }

    @Test
    @DisplayName("分页查询所有文章")
    void listAllArticles_Success() {
        // Arrange
        PageRequest pageable = PageRequest.of(0, 10);
        Page<Article> page = new PageImpl<>(Collections.singletonList(testArticle));
        when(articleRepository.findAll(ArgumentMatchers.<Specification<Article>>any(), any(PageRequest.class))).thenReturn(page);

        // Act
        Page<ArticleDto> result = articleService.listAllArticles(null, null, pageable);

        // Assert
        assertThat(result).isNotNull();
        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).getTitle()).isEqualTo("Test Title");
    }

    @Test
    @DisplayName("删除文章 - 同时减少分类和标签计数")
    void deleteArticle_Success() {
        // Arrange
        Category category = new Category();
        category.setId(1L);
        testArticle.setCategory(category);
        when(articleRepository.findById(1L)).thenReturn(Optional.of(testArticle));

        // Act
        articleService.deleteArticle(1L);

        // Assert
        verify(categoryService).decreaseArticleCount(1L);
        verify(articleRepository).delete(testArticle);
    }

    @Test
    @DisplayName("增加阅读量 - 成功")
    void incrementViewCount_Success() {
        // Arrange
        testArticle.setViewCount(5);
        when(articleRepository.findById(1L)).thenReturn(Optional.of(testArticle));

        // Act
        articleService.incrementViewCount(1L);

        // Assert
        assertThat(testArticle.getViewCount()).isEqualTo(6);
        verify(articleRepository).save(testArticle);
    }

    @Test
    @DisplayName("新建文章 - 未超套餐限额时正常保存")
    void saveArticle_NewArticle_WithinQuota_Success() {
        // Arrange
        ArticleDto dto = new ArticleDto();
        dto.setTitle("New Article");
        dto.setContent("Content");
        when(articleRepository.save(any(Article.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // Act
        ArticleDto result = articleService.saveArticle(dto);

        // Assert
        assertThat(result).isNotNull();
        assertThat(result.getTitle()).isEqualTo("New Article");
        verify(tenantQuotaService).assertCanCreateArticle();
        verify(articleRepository).save(any(Article.class));
    }

    @Test
    @DisplayName("新建文章 - 超出套餐限额时抛出异常且不落库")
    void saveArticle_NewArticle_QuotaExceeded_ThrowsException() {
        // Arrange
        ArticleDto dto = new ArticleDto();
        dto.setTitle("Over Limit");
        dto.setContent("Content");
        doThrow(new BusinessException("文章数量已达套餐上限（5 篇），请升级套餐"))
                .when(tenantQuotaService).assertCanCreateArticle();

        // Act & Assert
        assertThatThrownBy(() -> articleService.saveArticle(dto))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("套餐上限");
        verify(articleRepository, never()).save(any(Article.class));
    }

    @Test
    @DisplayName("更新已有文章 - 不触发套餐限额校验")
    void saveArticle_ExistingArticle_SkipsQuotaCheck() {
        // Arrange
        ArticleDto dto = new ArticleDto();
        dto.setId(9L);
        dto.setTitle("Updated");
        dto.setContent("Content");
        when(articleRepository.save(any(Article.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // Act
        articleService.saveArticle(dto);

        // Assert
        verify(tenantQuotaService, never()).assertCanCreateArticle();
    }

    @Test
    @DisplayName("增加阅读量 - 处理null值")
    void incrementViewCount_HandleNull() {
        // Arrange
        testArticle.setViewCount(null);
        when(articleRepository.findById(1L)).thenReturn(Optional.of(testArticle));

        // Act
        articleService.incrementViewCount(1L);

        // Assert
        assertThat(testArticle.getViewCount()).isEqualTo(1);
        verify(articleRepository).save(testArticle);
    }

    @Test
    @DisplayName("新建文章 - 未填 slug 时按标题自动生成（中文保留+随机后缀）")
    void saveArticle_AutoGeneratesSlugFromTitle() {
        // Arrange
        ArticleDto dto = new ArticleDto();
        dto.setTitle("Java 21 虚拟线程");
        dto.setContent("Content");
        when(articleRepository.save(any(Article.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // Act
        ArticleDto result = articleService.saveArticle(dto);

        // Assert
        assertThat(result.getSlug()).matches("^java-21-虚拟线程-[A-Za-z0-9]{6}$");
    }

    @Test
    @DisplayName("新建文章 - 手填 slug 与同租户冲突时改写为语义段-随机后缀")
    void saveArticle_HandFilledSlug_ConflictRewritesWithRandomSuffix() {
        // Arrange
        TenantContext.setCurrentTenant(7L, "test");
        try {
            ArticleDto dto = new ArticleDto();
            dto.setTitle("Whatever");
            dto.setSlug("my-post");
            // 第一次判重（原值）冲突，改写后的随机候选不再冲突
            when(articleRepository.existsBySlugAndTenantId(anyString(), ArgumentMatchers.eq(7L)))
                    .thenReturn(true, false);
            when(articleRepository.save(any(Article.class))).thenAnswer(invocation -> invocation.getArgument(0));

            // Act
            ArticleDto result = articleService.saveArticle(dto);

            // Assert
            assertThat(result.getSlug()).startsWith("my-post-").isNotEqualTo("my-post");
            verify(articleRepository).existsBySlugAndTenantId("my-post", 7L);
        } finally {
            TenantContext.clear();
        }
    }

    @Test
    @DisplayName("新建文章 - 重试耗尽仍冲突时抛业务异常而非唯一键 500")
    void saveArticle_SlugRetriesExhausted_ThrowsBusinessException() {
        // Arrange
        TenantContext.setCurrentTenant(7L, "test");
        try {
            ArticleDto dto = new ArticleDto();
            dto.setTitle("Whatever");
            dto.setSlug("my-post");
            // 所有候选（含重试改写）均判重冲突
            when(articleRepository.existsBySlugAndTenantId(anyString(), ArgumentMatchers.eq(7L)))
                    .thenReturn(true);

            // Act & Assert
            assertThatThrownBy(() -> articleService.saveArticle(dto))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("无法生成唯一的文章链接别名");
        } finally {
            TenantContext.clear();
        }
    }

    @Test
    @DisplayName("更新文章 - 未传 slug 时保持原值，链接稳定")
    void updateArticle_SlugStable_WhenNotProvided() {
        // Arrange
        testArticle.setSlug("old-slug");
        testArticle.setTenantId(7L);
        ArticleDto dto = new ArticleDto();
        dto.setId(1L);
        dto.setTitle("Renamed Title");
        dto.setContent("New Content");
        when(articleRepository.findById(1L)).thenReturn(Optional.of(testArticle));
        when(articleRepository.save(any(Article.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // Act
        ArticleDto result = articleService.updateArticle(dto);

        // Assert
        assertThat(result.getSlug()).isEqualTo("old-slug");
        verify(articleRepository, never()).existsBySlugAndTenantIdAndIdNot(anyString(), any(), any());
    }

    @Test
    @DisplayName("更新文章 - 显式传 slug 且不冲突时生效；SEO 字段仅显式传值才覆盖")
    void updateArticle_SlugChanges_WhenProvided_AndSeoNullGuard() {
        // Arrange
        testArticle.setSlug("old-slug");
        testArticle.setSeoDescription("keep-me");
        testArticle.setTenantId(7L);
        ArticleDto dto = new ArticleDto();
        dto.setId(1L);
        dto.setTitle("T");
        dto.setContent("C");
        dto.setSlug("new-slug");
        dto.setSeoKeywords("java");
        when(articleRepository.findById(1L)).thenReturn(Optional.of(testArticle));
        when(articleRepository.existsBySlugAndTenantIdAndIdNot("new-slug", 7L, 1L)).thenReturn(false);
        when(articleRepository.save(any(Article.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // Act
        ArticleDto result = articleService.updateArticle(dto);

        // Assert
        assertThat(result.getSlug()).isEqualTo("new-slug");
        // seoKeywords 显式传入被覆盖；seoDescription 未传保留原值
        assertThat(result.getSeoKeywords()).isEqualTo("java");
        assertThat(result.getSeoDescription()).isEqualTo("keep-me");
    }

    @Test
    @DisplayName("按 slug 与当前租户查找文章并渲染 Markdown")
    void getArticleBySlug_Found() {
        // Arrange
        TenantContext.setCurrentTenant(7L, "test");
        try {
            when(articleRepository.findBySlugAndTenantId("some-slug", 7L)).thenReturn(Optional.of(testArticle));

            // Act
            ArticleDto result = articleService.getArticleBySlug("some-slug");

            // Assert
            assertThat(result).isNotNull();
            assertThat(result.getTitle()).isEqualTo("Test Title");
            assertThat(result.getRenderedContent()).isNotNull();
        } finally {
            TenantContext.clear();
        }
    }

    @Test
    @DisplayName("无租户上下文时 getArticleBySlug 返回 null，避免串租户")
    void getArticleBySlug_NoTenantContext_ReturnsNull() {
        assertThat(articleService.getArticleBySlug("anything")).isNull();
    }
}
