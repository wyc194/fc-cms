package club.freecity.cms.service;

import club.freecity.cms.common.TenantContext;
import club.freecity.cms.entity.Package;
import club.freecity.cms.entity.Tenant;
import club.freecity.cms.exception.BusinessException;
import club.freecity.cms.repository.ArticleRepository;
import club.freecity.cms.repository.MediaAssetRepository;
import club.freecity.cms.repository.TenantRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TenantQuotaServiceTest {

    private static final long MB = 1024L * 1024L;

    @Mock
    private TenantRepository tenantRepository;
    @Mock
    private ArticleRepository articleRepository;
    @Mock
    private MediaAssetRepository mediaAssetRepository;

    @InjectMocks
    private TenantQuotaService tenantQuotaService;

    @AfterEach
    void tearDown() {
        TenantContext.clear();
    }

    private Tenant tenantWithPackage(int maxArticles, long maxStorageMb) {
        return tenantWithPackage(1L, maxArticles, maxStorageMb);
    }

    private Tenant tenantWithPackage(long id, int maxArticles, long maxStorageMb) {
        Package pkg = new Package();
        pkg.setMaxArticles(maxArticles);
        pkg.setMaxStorage(maxStorageMb);
        Tenant tenant = new Tenant();
        tenant.setId(id);
        tenant.setPackageInfo(pkg);
        return tenant;
    }

    @Test
    @DisplayName("无租户上下文时跳过限额校验")
    void assertCanCreateArticle_NoTenantContext_Passes() {
        assertThatCode(() -> tenantQuotaService.assertCanCreateArticle()).doesNotThrowAnyException();
        verifyNoInteractions(articleRepository);
    }

    @Test
    @DisplayName("文章数达到套餐上限时抛出异常")
    void assertCanCreateArticle_AtLimit_ThrowsException() {
        TenantContext.setCurrentTenant(1L, "blog");
        when(tenantRepository.findById(1L)).thenReturn(Optional.of(tenantWithPackage(5, 100L)));
        when(articleRepository.countByTenantId(1L)).thenReturn(5L);

        assertThatThrownBy(() -> tenantQuotaService.assertCanCreateArticle())
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("文章数量已达套餐上限（5 篇）");
    }

    @Test
    @DisplayName("文章数未达上限时通过校验")
    void assertCanCreateArticle_BelowLimit_Passes() {
        TenantContext.setCurrentTenant(1L, "blog");
        when(tenantRepository.findById(1L)).thenReturn(Optional.of(tenantWithPackage(5, 100L)));
        when(articleRepository.countByTenantId(1L)).thenReturn(4L);

        assertThatCode(() -> tenantQuotaService.assertCanCreateArticle()).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("未分配套餐时按默认 100 篇上限校验")
    void assertCanCreateArticle_NoPackage_UsesDefaultLimit() {
        TenantContext.setCurrentTenant(1L, "blog");
        Tenant tenant = new Tenant();
        tenant.setId(1L);
        when(tenantRepository.findById(1L)).thenReturn(Optional.of(tenant));
        when(articleRepository.countByTenantId(1L)).thenReturn(100L);

        assertThatThrownBy(() -> tenantQuotaService.assertCanCreateArticle())
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("文章数量已达套餐上限（100 篇）");
    }

    @Test
    @DisplayName("已用存储加上本次文件超过上限时抛出异常")
    void assertCanUpload_ExceedsLimit_ThrowsException() {
        TenantContext.setCurrentTenant(1L, "blog");
        when(tenantRepository.findById(1L)).thenReturn(Optional.of(tenantWithPackage(10, 10L)));

        when(mediaAssetRepository.sumSizeByTenantId(1L)).thenReturn(9 * MB);

        assertThatThrownBy(() -> tenantQuotaService.assertCanUpload(2 * MB))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("存储空间不足");
    }

    @Test
    @DisplayName("存储空间充足时通过校验")
    void assertCanUpload_WithinLimit_Passes() {
        TenantContext.setCurrentTenant(1L, "blog");
        when(tenantRepository.findById(1L)).thenReturn(Optional.of(tenantWithPackage(10, 10L)));

        when(mediaAssetRepository.sumSizeByTenantId(1L)).thenReturn(5 * MB);

        assertThatCode(() -> tenantQuotaService.assertCanUpload(MB)).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("无媒体记录时已用空间按 0 计")
    void assertCanUpload_NoMediaRecords_Passes() {
        TenantContext.setCurrentTenant(1L, "blog");
        when(tenantRepository.findById(1L)).thenReturn(Optional.of(tenantWithPackage(10, 10L)));
        when(mediaAssetRepository.sumSizeByTenantId(1L)).thenReturn(0L);

        assertThatCode(() -> tenantQuotaService.assertCanUpload(MB)).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("无租户上下文时上传不做限额校验")
    void assertCanUpload_NoTenantContext_Passes() {
        assertThatCode(() -> tenantQuotaService.assertCanUpload(MB)).doesNotThrowAnyException();
        verify(mediaAssetRepository, never()).sumSizeByTenantId(anyLong());
    }

    @Test
    @DisplayName("文章计数按当前租户 ID 查询，不写死租户")
    void assertCanCreateArticle_UsesCurrentTenantId() {
        TenantContext.setCurrentTenant(2L, "second");
        when(tenantRepository.findById(2L)).thenReturn(Optional.of(tenantWithPackage(2L, 100, 100L)));
        when(articleRepository.countByTenantId(2L)).thenReturn(0L);

        assertThatCode(() -> tenantQuotaService.assertCanCreateArticle()).doesNotThrowAnyException();
        verify(articleRepository).countByTenantId(2L);
    }

    @Test
    @DisplayName("租户不存在时按默认额度校验并通过")
    void assertCanCreateArticle_TenantMissing_UsesDefaultAndPasses() {
        TenantContext.setCurrentTenant(99L, "ghost");
        when(tenantRepository.findById(99L)).thenReturn(Optional.empty());
        when(articleRepository.countByTenantId(99L)).thenReturn(0L);

        assertThatCode(() -> tenantQuotaService.assertCanCreateArticle()).doesNotThrowAnyException();
    }
}
