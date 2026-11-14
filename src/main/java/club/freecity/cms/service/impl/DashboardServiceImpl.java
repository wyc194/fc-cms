package club.freecity.cms.service.impl;

import club.freecity.cms.common.RoleConstants;
import club.freecity.cms.security.CustomUserDetails;
import club.freecity.cms.dto.DashboardStatsDto;
import club.freecity.cms.enums.CommentStatus;
import club.freecity.cms.enums.TenantStatus;
import club.freecity.cms.repository.ArticleRepository;
import club.freecity.cms.repository.CommentRepository;
import club.freecity.cms.repository.PackageRepository;
import club.freecity.cms.repository.TenantRepository;
import club.freecity.cms.service.DashboardService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class DashboardServiceImpl implements DashboardService {

    private final ArticleRepository articleRepository;
    private final TenantRepository tenantRepository;
    private final PackageRepository packageRepository;
    private final CommentRepository commentRepository;

    @Override
    @Transactional(readOnly = true)
    public DashboardStatsDto getStatistics() {
        DashboardStatsDto.DashboardStatsDtoBuilder builder = DashboardStatsDto.builder();

        // 待审核评论数：供顶栏通知与待办事项使用
        builder.pendingCommentCount(commentRepository.countByStatus(CommentStatus.PENDING.getValue()));

        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof CustomUserDetails userDetails) {
            if (RoleConstants.SUPER_ADMIN.equals(userDetails.getRole())) {
                // Super Admin stats
                builder.tenantCount(tenantRepository.count());
                builder.activeTenantCount(tenantRepository.countByStatus(TenantStatus.ACTIVE.getValue()));
                builder.packageCount(packageRepository.count());
                builder.totalPlatformArticleCount(articleRepository.count());
                builder.expiredTenantCount(tenantRepository.countByStatusAndExpireTimeBefore(
                        TenantStatus.ACTIVE.getValue(), LocalDateTime.now()));
            } else {
                // Regular Admin/Editor stats (filtered by tenant automatically by TenantAspect)
                builder.articleCount(articleRepository.count());
                builder.publishedCount(articleRepository.countByPublishedTrue());
                builder.draftCount(articleRepository.count() - articleRepository.countByPublishedTrue());
                
                Long totalViews = articleRepository.sumViewCount();
                builder.totalViewCount(totalViews != null ? totalViews : 0L);
            }
        }

        return builder.build();
    }
}
