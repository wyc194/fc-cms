package club.freecity.cms.controller.view;
import club.freecity.cms.common.ResultCode;
import club.freecity.cms.dto.ArticleDto;
import club.freecity.cms.exception.BusinessException;
import club.freecity.cms.service.ArticleService;
import jakarta.servlet.http.HttpServletRequest;
import club.freecity.cms.service.CategoryService;
import club.freecity.cms.service.TagService;
import club.freecity.cms.service.TenantService;
import club.freecity.cms.dto.TenantDto;
import club.freecity.cms.dto.WebInfo;
import club.freecity.cms.util.MarkdownUtils;
import club.freecity.cms.util.RssFeedBuilder;
import club.freecity.cms.dto.CategoryDto;
import club.freecity.cms.dto.TagDto;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import org.springframework.web.util.UriUtils;
import club.freecity.cms.dto.ToolPage;

import java.nio.charset.StandardCharsets;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 读者端视图控制器 (Thymeleaf)
 */
@Slf4j
@Controller
@RequiredArgsConstructor
public class IndexController {

    private final ArticleService articleService;
    private final CategoryService categoryService;
    private final TagService tagService;
    private final TenantService tenantService;

    @GetMapping("/")
    public String index(Model model, 
                        @PageableDefault(size = 10, sort = "createTime", direction = Sort.Direction.DESC) Pageable pageable) {
        model.addAttribute("articles", articleService.listPublishedArticles(pageable));
        addAsideModelAttributes(model);
        return "index";
    }

    @GetMapping("/search")
    public String search(@RequestParam("keyword") String keyword, Model model,
                         @PageableDefault(size = 10, sort = "createTime", direction = Sort.Direction.DESC) Pageable pageable) {
        model.addAttribute("articles", articleService.searchArticles(keyword, pageable));
        model.addAttribute("keyword", keyword);
        TenantDto tenant = tenantService.getCurrentTenantConfig();
        model.addAttribute("pageTitle", "搜索 " + keyword + " | " + (tenant.getName() != null ? tenant.getName() : ""));
        model.addAttribute("pageDescription", "关于 \"" + keyword + "\" 的搜索结果");
        model.addAttribute("pageKeywords", keyword);
        addAsideModelAttributes(model);
        return "index";
    }

    /** 文章详情页：仅 slug 访问，公开 ID 路由已关闭（防枚举）。 */
    @GetMapping("/article/{slug}")
    public String articleDetailBySlug(@PathVariable String slug, Model model) {
        ArticleDto article = articleService.getArticleBySlug(slug);
        if (article == null || !Boolean.TRUE.equals(article.getPublished())) {
            throw new BusinessException(ResultCode.NOT_FOUND.getCode(), "文章不存在或未发布");
        }

        // 增加阅读量
        articleService.incrementViewCount(article.getId());
        // 更新当前对象的阅读量，以便前端显示
        article.setViewCount(article.getViewCount() + 1);

        populateArticleDetail(model, article);
        return "article";
    }

    /** 详情页公共模型：上下篇、SEO meta、相关文章与侧栏。 */
    private void populateArticleDetail(Model model, ArticleDto article) {
        model.addAttribute("article", article);
        model.addAttribute("prevArticle", articleService.getPreviousArticle(article.getCreateTime()));
        model.addAttribute("nextArticle", articleService.getNextArticle(article.getCreateTime()));

        // canonical/og:url/JSON-LD 统一归一到 slug 地址
        String baseUrl = ServletUriComponentsBuilder.fromCurrentContextPath().build().toUriString();
        model.addAttribute("currentUrl", buildEncodedUrl(baseUrl, article.getPublicUrl()));

        model.addAttribute("pageDescription",
                StringUtils.hasText(article.getSeoDescription()) ? article.getSeoDescription() : article.getSummary());

        if (StringUtils.hasText(article.getSeoKeywords())) {
            model.addAttribute("pageKeywords", article.getSeoKeywords());
        } else if (article.getTags() != null && !article.getTags().isEmpty()) {
            String tagsJoined = article.getTags().stream().map(TagDto::getName).collect(Collectors.joining(", "));
            String keywords = (article.getTitle() != null ? article.getTitle() : "") + ", " + tagsJoined;
            model.addAttribute("pageKeywords", keywords);
        }

        Long categoryId = article.getCategory() != null ? article.getCategory().getId() : null;
        model.addAttribute("relatedArticles", articleService.listRelatedArticles(article.getId(), categoryId));
        addAsideModelAttributes(model);
    }

    /** 绝对地址 + 路径段 URL 编码（中文 slug），canonical/RSS/sitemap 共用。 */
    private String buildEncodedUrl(String baseUrl, String path) {
        return baseUrl + UriUtils.encodePath(path, StandardCharsets.UTF_8);
    }

    /** RSS：最近 20 篇已发布文章。 */
    @GetMapping(value = "/rss.xml", produces = MediaType.APPLICATION_XML_VALUE)
    public ResponseEntity<String> rss() {
        TenantDto tenant = tenantService.getCurrentTenantConfig();
        WebInfo webInfo = tenant.getWebInfo();
        String baseUrl = ServletUriComponentsBuilder.fromCurrentContextPath().build().toUriString();

        List<ArticleDto> latest = articleService
                .listPublishedArticles(PageRequest.of(0, 20, Sort.by(Sort.Direction.DESC, "createTime")))
                .getContent();

        List<RssFeedBuilder.Item> items = latest.stream()
                .map(a -> new RssFeedBuilder.Item(
                        a.getTitle(),
                        buildEncodedUrl(baseUrl, a.getPublicUrl()),
                        StringUtils.hasText(a.getSeoDescription()) ? a.getSeoDescription() : a.getSummary(),
                        ZonedDateTime.of(a.getCreateTime(), ZoneId.systemDefault())
                                .format(DateTimeFormatter.RFC_1123_DATE_TIME)))
                .toList();

        String feedTitle = (webInfo != null && StringUtils.hasText(webInfo.getTitle()))
                ? webInfo.getTitle() : StringUtils.hasText(tenant.getName()) ? tenant.getName() : "FreeCity";
        String feedDescription = (webInfo != null && StringUtils.hasText(webInfo.getDescription()))
                ? webInfo.getDescription() : "";

        String xml = RssFeedBuilder.build(feedTitle, baseUrl + "/", feedDescription, "zh-cn", items);
        return ResponseEntity.ok().body(xml);
    }

    @GetMapping({"/categories", "/categories.html", "/category/{id}"})
    public String categories(@PathVariable(required = false) Long id, Model model,
                             @PageableDefault(size = 10, sort = "createTime", direction = Sort.Direction.DESC) Pageable pageable) {
        if (id != null) {
            model.addAttribute("articles", articleService.listPublishedArticlesByCategory(id, pageable));
            CategoryDto category = categoryService.getCategoryById(id);
            model.addAttribute("category", category);
            TenantDto tenant = tenantService.getCurrentTenantConfig();
            model.addAttribute("pageTitle", category.getName() + " | " + (tenant.getName() != null ? tenant.getName() : ""));
            model.addAttribute("pageDescription", "分类 " + category.getName() + " 的文章列表");
            model.addAttribute("pageKeywords", category.getName());
            addAsideModelAttributes(model);
            return "index";
        }
        model.addAttribute("allCategories", categoryService.listCategoryTree());
        addAsideModelAttributes(model);
        return "categories";
    }

    @GetMapping({"/tags", "/tags.html", "/tag/{id}"})
    public String tags(@PathVariable(required = false) Long id, Model model,
                       @PageableDefault(size = 10, sort = "createTime", direction = Sort.Direction.DESC) Pageable pageable) {
        if (id != null) {
            model.addAttribute("articles", articleService.listPublishedArticlesByTag(id, pageable));
            TagDto tag = tagService.getTagById(id);
            model.addAttribute("tag", tag);
            TenantDto tenant = tenantService.getCurrentTenantConfig();
            model.addAttribute("pageTitle", tag.getName() + " | " + (tenant.getName() != null ? tenant.getName() : ""));
            model.addAttribute("pageDescription", "标签 " + tag.getName() + " 的文章列表");
            model.addAttribute("pageKeywords", tag.getName());
            addAsideModelAttributes(model);
            return "index";
        }
        model.addAttribute("allTags", tagService.listAllTags());
        addAsideModelAttributes(model);
        return "tags";
    }

    @GetMapping({"/archives", "/archives.html", "/archives/{year}"})
    public String archives(@PathVariable(required = false) String year,
                           Model model,
                           @PageableDefault(size = 10, sort = "createTime", direction = Sort.Direction.DESC) Pageable pageable) {
        Page<ArticleDto> articlesPage;
        if (StringUtils.hasText(year)) {
            articlesPage = articleService.listPublishedArticlesByYear(year, pageable);
            model.addAttribute("currentYear", year);
        } else {
            articlesPage = articleService.listPublishedArticles(pageable);
        }
        return processArchives(model, articlesPage);
    }

    @ModelAttribute
    public void addCurrentUrl(Model model, HttpServletRequest request) {
        if (request != null) {
            String url = request.getRequestURL() != null ? request.getRequestURL().toString() : "";
            model.addAttribute("currentUrl", url);
        }
    }

    private String processArchives(Model model, Page<ArticleDto> articlesPage) {
        // 按年份分组
        Map<String, List<ArticleDto>> archiveArticles = articlesPage.getContent().stream()
                .collect(Collectors.groupingBy(
                        article -> String.valueOf(article.getCreateTime().getYear()),
                        TreeMap::new,
                        Collectors.toList()
                ));
        
        // 倒序排列年份
        Map<String, List<ArticleDto>> sortedArchives = new LinkedHashMap<>();
        archiveArticles.entrySet().stream()
                .sorted(Map.Entry.<String, List<ArticleDto>>comparingByKey().reversed())
                .forEachOrdered(x -> sortedArchives.put(x.getKey(), x.getValue()));

        model.addAttribute("archiveArticles", sortedArchives);
        model.addAttribute("currentPage", articlesPage.getNumber() + 1);
        model.addAttribute("totalPages", articlesPage.getTotalPages());
        
        addAsideModelAttributes(model);
        return "archives";
    }

    @GetMapping({"/about", "/about.html"})
    public String about(Model model) {
        addAsideModelAttributes(model);
        return "about";
    }

    @GetMapping({"/links", "/links.html"})
    public String links(Model model) {
        addAsideModelAttributes(model);
        TenantDto tenantConfig = (TenantDto) model.getAttribute("tenantConfig");
        if (tenantConfig != null && tenantConfig.getLinks() != null) {
            model.addAttribute("linksMap", tenantConfig.getLinks());
        }
        return "links";
    }

    @GetMapping({"/sitemap", "/sitemap.html"})
    public String sitemap(Model model) {
        model.addAttribute("allTags", tagService.listAllTags());
        model.addAttribute("allCategories", categoryService.listCategoryTree());
        // 获取所有已发布的文章（不分页，用于站点地图展示）
        model.addAttribute("allArticles", articleService.listPublishedArticles(Pageable.unpaged()).getContent());
        return "sitemap";
    }

    @GetMapping(value = "/sitemap.xml", produces = MediaType.APPLICATION_XML_VALUE)
    public String sitemapXml(Model model) {
        String baseUrl = ServletUriComponentsBuilder
                .fromCurrentContextPath()
                .build()
                .toUriString();
        
        model.addAttribute("baseUrl", baseUrl);
        List<ArticleDto> publishedArticles = articleService.listPublishedArticles(Pageable.unpaged()).getContent();
        model.addAttribute("articles", publishedArticles);
        // 文章 loc：编码后的 slug 绝对地址，按 id 索引
        Map<Long, String> articleUrls = publishedArticles.stream()
                .collect(Collectors.toMap(ArticleDto::getId,
                        a -> buildEncodedUrl(baseUrl, a.getPublicUrl())));
        model.addAttribute("articleUrls", articleUrls);
        model.addAttribute("categories", categoryService.listCategoryTree());
        model.addAttribute("tags", tagService.listAllTags());
        model.addAttribute("toolPages", ToolPage.loadFromClasspath());
        
        return "sitemap_xml";
    }

    /**
     * 添加侧边栏通用模型属性
     */
    private void addAsideModelAttributes(Model model) {
        TenantDto tenantConfig = tenantService.getCurrentTenantConfig();
        // 前台展示时对租户可编辑的富文本字段做 HTML 白名单过滤，防止租户侧存储 XSS 打访客；
        // 管理端 /config 编辑接口走原始数据，不受影响
        WebInfo webInfo = tenantConfig.getWebInfo();
        if (webInfo != null) {
            if (webInfo.getAboutMe() != null) {
                webInfo.setAboutMe(MarkdownUtils.sanitize(webInfo.getAboutMe()));
            }
            if (webInfo.getCopyright() != null) {
                webInfo.setCopyright(MarkdownUtils.sanitize(webInfo.getCopyright()));
            }
        }
        model.addAttribute("tenantConfig", tenantConfig);
        model.addAttribute("articleCount", articleService.countPublishedArticles());
        model.addAttribute("categoryCount", categoryService.countCategories());
        model.addAttribute("tagCount", tagService.countTags());
        
        // 侧边栏小组件数据
        model.addAttribute("recentArticles", articleService.listPublishedArticles(PageRequest.of(0, 5, Sort.by(Sort.Direction.DESC, "createTime"))).getContent());
        model.addAttribute("asideCategories", categoryService.listCategoryTree());
        model.addAttribute("archives", articleService.listArchives());
        model.addAttribute("lastUpdateTime", articleService.getLastUpdateTime());
    }
}
