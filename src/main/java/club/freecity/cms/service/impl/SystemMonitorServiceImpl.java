package club.freecity.cms.service.impl;

import club.freecity.cms.dto.SystemMetricsDto;
import club.freecity.cms.service.SystemMonitorService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.File;
import java.lang.management.ManagementFactory;
import java.lang.management.MemoryMXBean;
import java.lang.management.MemoryUsage;
import java.lang.management.RuntimeMXBean;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * 服务器实时指标采集。
 * CPU / 物理内存来自 com.sun.management.OperatingSystemMXBean；
 * 存储取自上传目录所在磁盘的实际可用空间。
 */
@Slf4j
@Service
public class SystemMonitorServiceImpl implements SystemMonitorService {

    private static final long BYTES_PER_MB = 1024L * 1024L;
    private static final double UNKNOWN_CPU = -1.0;

    @Value("${app.upload.path}")
    private String uploadPath;

    @Override
    public SystemMetricsDto getMetrics() {
        RuntimeMXBean runtimeBean = ManagementFactory.getRuntimeMXBean();
        MemoryMXBean memoryBean = ManagementFactory.getMemoryMXBean();
        MemoryUsage heap = memoryBean.getHeapMemoryUsage();

        double cpuUsage = readCpuUsage();
        long[] physical = readPhysicalMemory();
        long[] disk = readDiskUsage();

        long diskUsed = disk[0] - disk[1];
        double diskPercent = disk[0] > 0 ? round(diskUsed * 100.0 / disk[0]) : 0.0;

        return SystemMetricsDto.builder()
                .cpuUsage(cpuUsage)
                .heapUsedMb(toMb(heap.getUsed()))
                .heapMaxMb(toMb(heap.getMax()))
                .physicalUsedMb(toMb(physical[0] - physical[1]))
                .physicalTotalMb(toMb(physical[0]))
                .diskUsedMb(toMb(diskUsed))
                .diskTotalMb(toMb(disk[0]))
                .diskUsableMb(toMb(disk[1]))
                .diskUsagePercent(diskPercent)
                .uptimeSeconds(runtimeBean.getUptime() / 1000)
                .processors(Runtime.getRuntime().availableProcessors())
                .javaVersion(System.getProperty("java.version"))
                .build();
    }

    private double readCpuUsage() {
        try {
            com.sun.management.OperatingSystemMXBean osBean =
                    (com.sun.management.OperatingSystemMXBean) ManagementFactory.getOperatingSystemMXBean();
            double load = osBean.getCpuLoad();
            if (load >= 0) {
                return round(load * 100);
            }
        } catch (Throwable e) {
            log.debug("获取 CPU 使用率失败，回退到系统负载均值", e);
        }
        // 回退：系统负载均值 / 核数
        double average = ManagementFactory.getOperatingSystemMXBean().getSystemLoadAverage();
        int processors = Runtime.getRuntime().availableProcessors();
        if (average >= 0 && processors > 0) {
            return round(Math.min(100, average / processors * 100));
        }
        return UNKNOWN_CPU;
    }

    /** 返回 [总量, 空闲]（字节）；无法获取时返回 0 */
    private long[] readPhysicalMemory() {
        try {
            com.sun.management.OperatingSystemMXBean osBean =
                    (com.sun.management.OperatingSystemMXBean) ManagementFactory.getOperatingSystemMXBean();
            long total = osBean.getTotalMemorySize();
            long free = osBean.getFreeMemorySize();
            if (total > 0) {
                return new long[]{total, Math.max(0, free)};
            }
        } catch (Throwable e) {
            log.debug("获取物理内存信息失败", e);
        }
        return new long[]{0, 0};
    }

    /** 返回 [总量, 可用]（字节）；上传目录不可用时回退到当前工作目录磁盘 */
    private long[] readDiskUsage() {
        File dir = resolveUploadDir();
        long total = dir.getTotalSpace();
        long usable = dir.getUsableSpace();
        return new long[]{Math.max(0, total), Math.max(0, usable)};
    }

    private File resolveUploadDir() {
        try {
            Path path = Paths.get(uploadPath).toAbsolutePath().normalize();
            File dir = path.toFile();
            // 上传目录可能尚未创建（首次启动前），此时用其父目录的磁盘信息
            if (dir.exists()) {
                return dir;
            }
            File parent = dir.getParentFile();
            return parent != null && parent.exists() ? parent : new File(".");
        } catch (Exception e) {
            log.debug("解析上传目录失败，使用当前目录", e);
            return new File(".");
        }
    }

    private long toMb(long bytes) {
        return bytes <= 0 ? 0 : bytes / BYTES_PER_MB;
    }

    private double round(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}
