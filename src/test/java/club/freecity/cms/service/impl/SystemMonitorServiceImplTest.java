package club.freecity.cms.service.impl;

import club.freecity.cms.dto.SystemMetricsDto;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class SystemMonitorServiceImplTest {

    private SystemMonitorServiceImpl serviceWithUploadPath(String uploadPath) {
        SystemMonitorServiceImpl service = new SystemMonitorServiceImpl();
        ReflectionTestUtils.setField(service, "uploadPath", uploadPath);
        return service;
    }

    @Test
    @DisplayName("采集指标：数值处于合理区间")
    void getMetrics_ReturnsSaneValues(@TempDir Path tempDir) {
        SystemMetricsDto metrics = serviceWithUploadPath(tempDir.toString()).getMetrics();

        assertThat(metrics.getProcessors()).isPositive();
        assertThat(metrics.getUptimeSeconds()).isGreaterThanOrEqualTo(0L);
        assertThat(metrics.getHeapUsedMb()).isGreaterThan(0L);
        assertThat(metrics.getDiskTotalMb()).isGreaterThan(0L);
        assertThat(metrics.getDiskUsagePercent()).isBetween(0.0, 100.0);
        assertThat(metrics.getJavaVersion()).isNotBlank();
        // CPU 在部分平台不可用（返回 -1），其余情况必须在 0~100
        assertThat(metrics.getCpuUsage()).isGreaterThanOrEqualTo(-1.0).isLessThanOrEqualTo(100.0);
    }

    @Test
    @DisplayName("上传目录不存在时回退到父级磁盘，不抛异常")
    void getMetrics_UploadPathMissing_FallsBackToParent() {
        SystemMetricsDto metrics = serviceWithUploadPath("not-exists/" + "upload-" + System.nanoTime()).getMetrics();

        assertThat(metrics.getDiskTotalMb()).isGreaterThan(0L);
        assertThat(metrics.getDiskUsableMb()).isGreaterThanOrEqualTo(0L);
    }

    @Test
    @DisplayName("磁盘已用 + 可用不超过总量（同盘采样）")
    void getMetrics_DiskUsedAndUsableWithinTotal(@TempDir Path tempDir) {
        SystemMetricsDto metrics = serviceWithUploadPath(tempDir.toString()).getMetrics();

        assertThat(metrics.getDiskUsedMb() + metrics.getDiskUsableMb())
                .isLessThanOrEqualTo(metrics.getDiskTotalMb() + 1L); // 允许 1MB 采样误差
    }
}
