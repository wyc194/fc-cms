package club.freecity.cms.dto;

import lombok.Builder;
import lombok.Data;

/**
 * 服务器实时指标（管理端系统监控使用）
 */
@Data
@Builder
public class SystemMetricsDto {
    /** CPU 使用率（0-100） */
    private Double cpuUsage;
    /** JVM 堆已用 / 最大（MB） */
    private Long heapUsedMb;
    private Long heapMaxMb;
    /** 物理内存已用 / 总量（MB） */
    private Long physicalUsedMb;
    private Long physicalTotalMb;
    /** 上传目录所在磁盘已用 / 总量 / 可用（MB） */
    private Long diskUsedMb;
    private Long diskTotalMb;
    private Long diskUsableMb;
    /** 磁盘使用百分比（0-100） */
    private Double diskUsagePercent;
    /** 应用已运行时长（秒） */
    private Long uptimeSeconds;
    private Integer processors;
    private String javaVersion;
}
