package club.freecity.cms.repository;

import club.freecity.cms.entity.MediaAsset;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface MediaAssetRepository extends JpaRepository<MediaAsset, Long>, JpaSpecificationExecutor<MediaAsset> {
    Page<MediaAsset> findAll(Pageable pageable);
    Optional<MediaAsset> findByUrl(String url);

    /**
     * 统计指定租户已占用的媒体空间（字节）。租户维度由参数显式指定，结果不随会话状态变化。
     * 普通租户会重复设tenantId查询条件，无额外影响
     */
    @Query("select coalesce(sum(m.size), 0) from MediaAsset m where m.tenantId = :tenantId")
    long sumSizeByTenantId(@Param("tenantId") Long tenantId);
}
