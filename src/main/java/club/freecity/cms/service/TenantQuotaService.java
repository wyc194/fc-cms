package club.freecity.cms.service;

import club.freecity.cms.common.TenantContext;
import club.freecity.cms.entity.Tenant;
import club.freecity.cms.exception.BusinessException;
import club.freecity.cms.repository.ArticleRepository;
import club.freecity.cms.repository.MediaAssetRepository;
import club.freecity.cms.repository.TenantRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 租户套餐限额校验。
 * 套餐字段（maxArticles / maxStorage）此前只存在于实体与 DTO，从未被业务执行；
 * 这里提供唯一的校验入口，供文章创建与文件上传调用。
 * 未分配套餐的租户按默认额度（100 篇 / 1024 MB）处理，避免无限额。
 */
@Service
@RequiredArgsConstructor
public class TenantQuotaService {

    static final int DEFAULT_MAX_ARTICLES = 100;
    static final long DEFAULT_MAX_STORAGE_MB = 1024L;
    private static final long BYTES_PER_MB = 1024L * 1024L;

    private final TenantRepository tenantRepository;
    private final ArticleRepository articleRepository;
    private final MediaAssetRepository mediaAssetRepository;

    /**
     * 新建文章前校验：当前租户文章数是否已达套餐上限（草稿同样计入）。
     */
    public void assertCanCreateArticle() {
        Long tenantId = TenantContext.getCurrentTenantId();
        if (tenantId == null) {
            return;
        }
        Limits limits = resolveLimits(tenantId);
        long current = articleRepository.countByTenantId(tenantId);
        if (current >= limits.maxArticles()) {
            throw new BusinessException("文章数量已达套餐上限（" + limits.maxArticles() + " 篇），请升级套餐");
        }
    }

    /**
     * 上传文件前校验：当前租户已用存储 + 本次文件大小是否超过套餐上限。
     *
     * @param additionalBytes 本次待上传文件大小（字节）
     */
    public void assertCanUpload(long additionalBytes) {
        Long tenantId = TenantContext.getCurrentTenantId();
        if (tenantId == null) {
            return;
        }
        Limits limits = resolveLimits(tenantId);
        long usedBytes = mediaAssetRepository.sumSizeByTenantId(tenantId);
        long maxBytes = limits.maxStorageMb() * BYTES_PER_MB;
        if (usedBytes + additionalBytes > maxBytes) {
            throw new BusinessException("存储空间不足（已用 " + toMb(usedBytes) + " MB / 上限 "
                    + limits.maxStorageMb() + " MB），请清理资源或升级套餐");
        }
    }

    /**
     * 指定租户的存储上限（MB）。未分配套餐时返回默认额度。
     */
    public long getMaxStorageMb(Long tenantId) {
        return resolveLimits(tenantId).maxStorageMb();
    }

    private Limits resolveLimits(Long tenantId) {
        return tenantRepository.findById(tenantId)
                .map(Tenant::getPackageInfo)
                .map(pkg -> new Limits(
                        pkg.getMaxArticles() == null ? DEFAULT_MAX_ARTICLES : pkg.getMaxArticles(),
                        pkg.getMaxStorage() == null ? DEFAULT_MAX_STORAGE_MB : pkg.getMaxStorage()))
                .orElse(new Limits(DEFAULT_MAX_ARTICLES, DEFAULT_MAX_STORAGE_MB));
    }

    private long toMb(long bytes) {
        return bytes / BYTES_PER_MB;
    }

    record Limits(int maxArticles, long maxStorageMb) {
    }
}
